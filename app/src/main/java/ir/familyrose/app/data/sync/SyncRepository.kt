package ir.familyrose.app.data.sync

import android.content.Context
import ir.familyrose.app.data.local.AppDatabase
import ir.familyrose.app.data.local.SessionPrefs
import ir.familyrose.app.data.local.SyncQueueEntity
import ir.familyrose.app.data.local.TaskEntity
import ir.familyrose.app.data.remote.SupabaseApi
import ir.familyrose.app.data.remote.SupabaseHttpException
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.util.PersianDateUtil
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.util.UUID

class SyncRepository(
    private val context: Context,
    private val db: AppDatabase,
    val sessionPrefs: SessionPrefs,
    private val api: SupabaseApi
) {
    private val taskDao = db.taskDao()
    private val queueDao = db.syncQueueDao()

    fun observeTasks(): Flow<List<TaskEntity>> = taskDao.observeAll()
    fun observePendingSyncCount(): Flow<Int> = queueDao.observeCount()

    suspend fun signIn(email: String, password: String): Result<Unit> = runCatching {
        val auth = api.signIn(email, password)
        val member = api.claimAndFetchMembership(auth.accessToken, auth.user.id)
            ?: error("عضویت خانوادگی برای این ایمیل یافت نشد.")
        sessionPrefs.saveAuth(
            accessToken = auth.accessToken,
            refreshToken = auth.refreshToken,
            userId = auth.user.id,
            email = auth.user.email ?: email,
            familyId = member.familyId,
            memberId = member.id,
            displayName = member.displayName
        )
        syncNow()
    }

    suspend fun signOut() {
        sessionPrefs.clear()
        taskDao.clearSynced()
        CalendarStatusService.refreshIfEnabled(context)
    }

    suspend fun addTaskOfflineFirst(title: String, isDaily: Boolean = true) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val session = sessionPrefs.current()
        val id = UUID.randomUUID().toString()
        val familyId = session.familyId ?: "offline-local"
        val task = TaskEntity(
            id = id,
            familyId = familyId,
            assignedMemberId = session.memberId,
            title = clean,
            scope = "personal",
            isDaily = isDaily,
            rotationEnabled = false,
            completedOnDate = null,
            updatedAt = System.currentTimeMillis(),
            isDirty = true
        )
        taskDao.upsert(task)

        val payload = buildJsonObject {
            put("id", id)
            put("family_id", familyId)
            if (session.memberId != null) put("assigned_to", session.memberId)
            put("title", clean)
            put("scope", "personal")
            put("is_daily", isDaily)
            put("rotation_enabled", false)
        }
        queueDao.enqueue(
            SyncQueueEntity(
                tableName = "tasks",
                operation = "UPSERT",
                recordId = id,
                payloadJson = payload.toString()
            )
        )
        CalendarStatusService.refreshIfEnabled(context)
        SyncWorker.enqueueImmediate(context)
    }

    suspend fun toggleTaskDoneToday(task: TaskEntity) {
        val today = PersianDateUtil.todayIso()
        val nowDone = task.completedOnDate != today
        val updated = task.copy(
            completedOnDate = if (nowDone) today else null,
            updatedAt = System.currentTimeMillis(),
            isDirty = true
        )
        taskDao.upsert(updated)

        val session = sessionPrefs.current()
        val payload = buildJsonObject {
            put("task_id", task.id)
            put("family_id", session.familyId ?: task.familyId)
            if (session.memberId != null) put("member_id", session.memberId)
            put("log_date", today)
            put("completed", nowDone)
        }
        queueDao.enqueue(
            SyncQueueEntity(
                tableName = "task_logs",
                operation = "TOGGLE_LOG",
                recordId = task.id,
                payloadJson = payload.toString()
            )
        )
        CalendarStatusService.refreshIfEnabled(context)
        SyncWorker.enqueueImmediate(context)
    }

    suspend fun syncNow(): Boolean {
        val session = sessionPrefs.current()
        if (!session.isLoggedIn) return true

        var token = session.accessToken ?: return false
        val familyId = session.familyId ?: return false

        return try {
            flushQueue(token, familyId)
            pullFromRemote(token, familyId)
            sessionPrefs.setLastSync(System.currentTimeMillis())
            CalendarStatusService.refreshIfEnabled(context)
            true
        } catch (ex: SupabaseHttpException) {
            if (ex.code == 401 && !session.refreshToken.isNullOrBlank()) {
                val refreshed = runCatching { api.refresh(session.refreshToken) }.getOrNull()
                if (refreshed != null) {
                    sessionPrefs.updateTokens(refreshed.accessToken, refreshed.refreshToken)
                    token = refreshed.accessToken
                    return runCatching {
                        flushQueue(token, familyId)
                        pullFromRemote(token, familyId)
                        sessionPrefs.setLastSync(System.currentTimeMillis())
                        CalendarStatusService.refreshIfEnabled(context)
                    }.isSuccess
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun flushQueue(token: String, familyId: String) {
        val pending = queueDao.getAllPending()
        for (item in pending) {
            val rawObj = Json.parseToJsonElement(item.payloadJson).jsonObject
            val fixedObj = buildJsonObject {
                for ((k, v) in rawObj) {
                    if (k == "family_id" && v.toString().contains("offline-local")) {
                        put("family_id", familyId)
                    } else {
                        put(k, v)
                    }
                }
            }
            when (item.operation) {
                "UPSERT" -> api.upsertTask(token, fixedObj)
                "TOGGLE_LOG" -> api.setTaskLog(token, fixedObj)
            }
            queueDao.deleteById(item.id)
            taskDao.getById(item.recordId)?.let { existing ->
                taskDao.upsert(existing.copy(familyId = familyId, isDirty = false))
            }
        }
    }

    private suspend fun pullFromRemote(token: String, familyId: String) {
        val today = PersianDateUtil.todayIso()
        val remoteTasks = api.fetchTasks(token, familyId)
        val remoteLogs = runCatching { api.fetchTaskLogsForDate(token, familyId, today) }
            .getOrDefault(emptyList())
            .filter { it.completed }
            .map { it.taskId }
            .toSet()

        val localMap = taskDao.getAllOnce().associateBy { it.id }
        val merged = remoteTasks.map { rt ->
            val local = localMap[rt.id]
            if (local != null && local.isDirty) {
                local
            } else {
                TaskEntity(
                    id = rt.id,
                    familyId = rt.familyId,
                    assignedMemberId = rt.assignedTo,
                    title = rt.title,
                    scope = rt.scope ?: "personal",
                    isDaily = rt.isDaily ?: true,
                    rotationEnabled = rt.rotationEnabled ?: false,
                    completedOnDate = if (rt.id in remoteLogs) today else null,
                    updatedAt = System.currentTimeMillis(),
                    isDirty = false
                )
            }
        }
        if (merged.isNotEmpty()) {
            taskDao.upsertAll(merged)
            taskDao.pruneSyncedNotIn(remoteTasks.map { it.id })
        }
    }
}
