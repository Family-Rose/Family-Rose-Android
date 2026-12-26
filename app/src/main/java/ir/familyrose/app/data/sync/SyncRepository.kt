package ir.familyrose.app.data.sync

import android.content.Context
import ir.familyrose.app.data.local.*
import ir.familyrose.app.data.remote.SupabaseApi
import ir.familyrose.app.data.remote.SupabaseHttpException
import ir.familyrose.app.data.remote.WeatherApi
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.widget.FamilyRoseWidget
import ir.familyrose.app.util.CityInfo
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.util.UUID

class SyncRepository(
    private val context: Context,
    private val db: AppDatabase,
    val sessionPrefs: SessionPrefs,
    private val api: SupabaseApi,
    val weatherApi: WeatherApi
) {
    private val taskDao = db.taskDao()
    private val prayerDao = db.prayerDao()
    private val chellehDao = db.chellehDao()
    private val discDao = db.disciplineDao()
    private val eventDao = db.personalEventDao()
    private val queueDao = db.syncQueueDao()

    fun observeTasks(): Flow<List<TaskEntity>> = taskDao.observeAll()
    fun observePrayers(dateIso: String): Flow<List<PrayerLogEntity>> = prayerDao.observeForDate(dateIso)
    fun observeTotalLoggedPrayers(): Flow<Int> = prayerDao.observeTotalLoggedPrayers()
    fun observeOnTimePrayers(): Flow<Int> = prayerDao.observeOnTimePrayers()
    fun observePrayersSince(startDateIso: String): Flow<List<PrayerLogEntity>> = prayerDao.observePrayersSince(startDateIso)
    fun observeDayMode(dateIso: String): Flow<WorshipDayModeEntity?> = prayerDao.observeDayMode(dateIso)
    fun observeQadaBank(): Flow<List<QadaBankEntity>> = prayerDao.observeQadaBank()
    fun observeFasting(dateIso: String): Flow<FastingLogEntity?> = prayerDao.observeFasting(dateIso)
    fun observeChellehs(): Flow<List<ChellehEntity>> = chellehDao.observeChellehs()
    fun observeChellehItems(): Flow<List<ChellehItemEntity>> = chellehDao.observeItems()
    fun observeChellehLogs(dateIso: String): Flow<List<ChellehLogEntity>> = chellehDao.observeLogsForDate(dateIso)
    fun observeAllChellehLogs(): Flow<List<ChellehLogEntity>> = chellehDao.observeAllLogs()
    fun observeDisciplineRows(): Flow<List<DisciplineRowEntity>> = discDao.observeRows()
    fun observeDisciplineLogs(): Flow<List<DisciplineLogEntity>> = discDao.observeLogs()
    fun observePersonalEvents(): Flow<List<PersonalEventEntity>> = eventDao.observeAll()
    fun observePendingSyncCount(): Flow<Int> = queueDao.observeCount()

    private fun famId(): String = sessionPrefs.current().familyId ?: "offline-local"
    private fun memId(): String = sessionPrefs.current().memberId ?: "offline-member"

    suspend fun signIn(email: String, password: String): Result<Unit> = runCatching {
        val auth = api.signIn(email, password)
        val member = api.claimAndFetchMembership(auth.accessToken, auth.user.id)
        sessionPrefs.saveAuth(
            accessToken = auth.accessToken,
            refreshToken = auth.refreshToken,
            userId = auth.user.id,
            email = auth.user.email ?: email,
            familyId = member?.familyId,
            memberId = member?.id,
            displayName = member?.displayName,
            gender = member?.gender,
            memberType = member?.memberType,
            birthDate = member?.birthDate,
            accentHex = member?.accentColor
        )
        if (member != null) syncNow()
    }

    suspend fun signUp(email: String, password: String): Result<Unit> = runCatching {
        val auth = api.signUp(email, password)
        val member = api.claimAndFetchMembership(auth.accessToken, auth.user.id)
        sessionPrefs.saveAuth(
            accessToken = auth.accessToken,
            refreshToken = auth.refreshToken,
            userId = auth.user.id,
            email = auth.user.email ?: email,
            familyId = member?.familyId,
            memberId = member?.id,
            displayName = member?.displayName,
            gender = member?.gender,
            memberType = member?.memberType,
            birthDate = member?.birthDate,
            accentHex = member?.accentColor
        )
        if (member != null) syncNow()
    }

    suspend fun createFamily(familyName: String, displayName: String): Result<Unit> = runCatching {
        val s = sessionPrefs.current()
        val token = s.accessToken ?: error("ابتدا وارد حساب شوید")
        val uid = s.userId ?: error("شناسه کاربر نامعتبر است")
        api.createFamilyWithOwner(token, familyName, displayName, s.cityNameFa)
        val member = api.claimAndFetchMembership(token, uid) ?: error("خانواده ساخته شد اما دریافت نشد")
        sessionPrefs.saveAuth(
            accessToken = token,
            refreshToken = s.refreshToken.orEmpty(),
            userId = uid,
            email = s.email.orEmpty(),
            familyId = member.familyId,
            memberId = member.id,
            displayName = member.displayName,
            gender = member.gender,
            memberType = member.memberType,
            birthDate = member.birthDate,
            accentHex = member.accentColor
        )
        syncNow()
    }

    suspend fun joinFamily(inviteCode: String, displayName: String): Result<Unit> = runCatching {
        val s = sessionPrefs.current()
        val token = s.accessToken ?: error("ابتدا وارد حساب شوید")
        val uid = s.userId ?: error("شناسه کاربر نامعتبر است")
        api.joinFamilyByInviteCode(token, inviteCode, displayName)
        val member = api.claimAndFetchMembership(token, uid) ?: error("عضویت یافت نشد")
        sessionPrefs.saveAuth(
            accessToken = token,
            refreshToken = s.refreshToken.orEmpty(),
            userId = uid,
            email = s.email.orEmpty(),
            familyId = member.familyId,
            memberId = member.id,
            displayName = member.displayName,
            gender = member.gender,
            memberType = member.memberType,
            birthDate = member.birthDate,
            accentHex = member.accentColor
        )
        syncNow()
    }

    suspend fun addFamilyMember(email: String, displayName: String, memberType: String): Result<Unit> = runCatching {
        val s = sessionPrefs.current()
        val token = s.accessToken ?: error("وارد حساب نیستید")
        api.addFamilyMemberByEmail(token, email, displayName, memberType)
    }

    suspend fun loadFamilyInfo(): Result<Pair<ir.familyrose.app.data.remote.RemoteFamilyDto?, List<ir.familyrose.app.data.remote.RemoteMemberDto>>> = runCatching {
        val s = sessionPrefs.current()
        val token = s.accessToken ?: error("وارد حساب نیستید")
        val fid = s.familyId ?: return@runCatching (null to emptyList())
        val fam = api.fetchFamily(token, fid)
        val members = api.fetchFamilyMembers(token, fid)
        fam to members
    }

    suspend fun updateProfile(displayName: String, gender: String, birthDate: String?, accentHex: String): Result<Unit> = runCatching {
        val s = sessionPrefs.current()
        sessionPrefs.updateProfileLocal(displayName, gender, birthDate, accentHex)
        val token = s.accessToken
        val mid = s.memberId
        if (!token.isNullOrBlank() && !mid.isNullOrBlank()) {
            api.updateMyProfile(token, mid, displayName, gender, birthDate, accentHex)
        }
    }

    suspend fun signOut() {
        sessionPrefs.clearAuthKeepDeviceSettings()
        taskDao.clearSynced()
        prayerDao.clearSynced()
        prayerDao.clearSyncedModes()
        prayerDao.clearSyncedQada()
        prayerDao.clearSyncedFasting()
        chellehDao.clearSyncedChellehs()
        chellehDao.clearSyncedItems()
        chellehDao.clearSyncedLogs()
        discDao.clearSyncedRows()
        discDao.clearSyncedLogs()
        eventDao.clearSynced()
        CalendarStatusService.refreshIfEnabled(context)
    }

    suspend fun selectCity(city: CityInfo) {
        sessionPrefs.setCity(city)
        refreshWeatherIfNeeded(force = true)
        CalendarStatusService.refreshIfEnabled(context)
        val s = sessionPrefs.current()
        if (s.hasFamily && s.accessToken != null && s.familyId != null) {
            runCatching { api.updateFamilyCity(s.accessToken, s.familyId, city.nameFa) }
        }
    }

    suspend fun refreshWeatherIfNeeded(force: Boolean): Boolean {
        val s = sessionPrefs.current()
        val age = System.currentTimeMillis() - s.weatherUpdatedMs
        if (!force && s.weatherTemp.isNotBlank() && age < 90 * 60 * 1000L) return true
        val res = weatherApi.fetchForCity(s.cityLat, s.cityLon)
        res.onSuccess { snap ->
            sessionPrefs.setWeather(snap.tempLabel, snap.conditionLabel, snap.forecastLine, snap.fetchedAtMs)
            CalendarStatusService.refreshIfEnabled(context)
        }
        return res.isSuccess
    }

    // --- Tasks ---
    suspend fun addTaskOfflineFirst(title: String, isDaily: Boolean = true) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val id = UUID.randomUUID().toString()
        val familyId = famId()
        val memberId = memId()
        taskDao.upsert(
            TaskEntity(
                id = id,
                familyId = familyId,
                assignedTo = sessionPrefs.current().memberId,
                title = clean,
                scope = "personal_solo",
                isDaily = isDaily,
                isDirty = true
            )
        )
        val payload = buildJsonObject {
            put("id", id)
            put("family_id", familyId)
            put("title", clean)
            put("category", "household")
            put("scope", "personal_solo")
            put("is_daily", isDaily)
            put("rotation_enabled", false)
            put("reward_points", 10)
            if (memberId != "offline-member") {
                put("created_by", memberId)
                put("assigned_to", memberId)
            }
        }
        enqueueAndSync("tasks", "UPSERT", id, payload)
    }

    suspend fun toggleTaskDoneToday(task: TaskEntity) {
        val today = PersianDateUtil.todayIso()
        val nowDone = task.completedOnDate != today
        taskDao.upsert(task.copy(completedOnDate = if (nowDone) today else null, updatedAt = System.currentTimeMillis(), isDirty = true))
        val payload = buildJsonObject {
            put("task_id", task.id)
            put("member_id", memId())
            put("log_date", today)
        }
        enqueueAndSync(
            "task_logs",
            if (nowDone) "TASK_LOG_INSERT" else "TASK_LOG_DELETE",
            task.id,
            payload
        )
    }

    // --- Prayers, DayMode, Qada, Fasting ---
    suspend fun setPrayerStatus(dateIso: String, slot: PrayerSlot, status: String) {
        val familyId = famId()
        val memberId = memId()
        val pts = when (status) {
            "on_time" -> 15
            "completed" -> 10
            "qada" -> 5
            else -> 0
        }
        val existing = prayerDao.getForDateAndPrayer(dateIso, slot.key)
        val id = existing?.id ?: UUID.randomUUID().toString()
        prayerDao.upsert(
            PrayerLogEntity(
                id = id,
                familyId = familyId,
                memberId = memberId,
                prayerDate = dateIso,
                prayerName = slot.key,
                status = status,
                pointsAwarded = pts,
                isDirty = true
            )
        )
        val payload = buildJsonObject {
            put("id", id)
            put("family_id", familyId)
            put("member_id", memberId)
            put("prayer_date", dateIso)
            put("prayer_name", slot.key)
            put("status", status)
            put("points_awarded", pts)
        }
        enqueueAndSync("prayer_logs", "PRAYER_UPSERT", id, payload)
        FamilyRoseWidget.refreshAll(context)
    }

    suspend fun setDayMode(dateIso: String, mode: String) {
        val familyId = famId()
        val memberId = memId()
        val id = UUID.randomUUID().toString()
        prayerDao.upsertDayMode(WorshipDayModeEntity(id, familyId, memberId, dateIso, mode, isDirty = true))
        val payload = buildJsonObject {
            put("family_id", familyId)
            put("member_id", memberId)
            put("log_date", dateIso)
            put("day_mode", mode)
        }
        enqueueAndSync("worship_day_modes", "DAY_MODE_UPSERT", id, payload)
    }

    suspend fun adjustQada(slot: PrayerSlot, delta: Int) {
        val memberId = memId()
        val cur = prayerDao.getQadaByPrayer(slot.key)
        val next = ((cur?.remainingCount ?: 0) + delta).coerceAtLeast(0)
        val id = cur?.id ?: UUID.randomUUID().toString()
        prayerDao.upsertQada(QadaBankEntity(id, memberId, slot.key, next, isDirty = true))
        val payload = buildJsonObject {
            put("member_id", memberId)
            put("prayer_name", slot.key)
            put("remaining_count", next)
        }
        enqueueAndSync("qada_bank", "QADA_UPSERT", id, payload)
    }

    suspend fun completeFullQadaDay() {
        for (slot in PrayerSlot.entries) {
            val cur = prayerDao.getQadaByPrayer(slot.key)?.remainingCount ?: 0
            if (cur > 0) adjustQada(slot, -1)
        }
    }

    suspend fun setFasting(dateIso: String, fastType: String) {
        val familyId = famId()
        val memberId = memId()
        val id = UUID.randomUUID().toString()
        prayerDao.upsertFasting(FastingLogEntity(id, familyId, memberId, dateIso, fastType, isDirty = true))
        val payload = buildJsonObject {
            put("family_id", familyId)
            put("member_id", memberId)
            put("fast_date", dateIso)
            put("fast_type", fastType)
        }
        enqueueAndSync("fasting_logs", "FASTING_UPSERT", id, payload)
    }

    // --- Chellehs ---
    suspend fun addChelleh(title: String, chellehType: String, itemTitles: List<String>, startDate: String): Boolean {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return false
        val parsedItems = itemTitles.map { it.trim() }.filter { it.isNotEmpty() }
        // If user leaves the optional per-line items blank, use the chelleh title itself as the daily item
        // so adding a single-goal chelleh (e.g. "ترک غیبت") works on the first tap.
        val cleanItems = if (parsedItems.isEmpty()) listOf(cleanTitle) else parsedItems

        val familyId = famId()
        val memberId = memId()
        val chellehId = UUID.randomUUID().toString()
        chellehDao.upsertChelleh(
            ChellehEntity(chellehId, familyId, memberId, cleanTitle, chellehType, startDate, 40, isDirty = true)
        )
        val chellehPayload = buildJsonObject {
            put("id", chellehId)
            put("family_id", familyId)
            put("owner_id", memberId)
            put("title", cleanTitle)
            put("chelleh_type", chellehType)
            put("start_date", startDate)
            put("duration_days", 40)
        }
        queueDao.enqueue(
            SyncQueueEntity(
                tableName = "chellehs",
                operation = "CHELLEH_UPSERT",
                recordId = chellehId,
                payloadJson = chellehPayload.toString()
            )
        )

        val items = cleanItems.mapIndexed { idx, line ->
            val itemId = UUID.randomUUID().toString()
            val itemPayload = buildJsonObject {
                put("id", itemId)
                put("chelleh_id", chellehId)
                put("title", line)
                put("sort_order", idx)
            }
            queueDao.enqueue(
                SyncQueueEntity(
                    tableName = "chelleh_items",
                    operation = "CHELLEH_ITEM_UPSERT",
                    recordId = itemId,
                    payloadJson = itemPayload.toString()
                )
            )
            ChellehItemEntity(itemId, chellehId, line, idx, isDirty = true)
        }
        chellehDao.upsertItems(items)
        CalendarStatusService.refreshIfEnabled(context)
        SyncWorker.enqueueImmediate(context)
        return true
    }

    suspend fun deleteChelleh(chellehId: String) {
        chellehDao.deleteLogsForChelleh(chellehId)
        chellehDao.deleteItemsForChelleh(chellehId)
        chellehDao.deleteChellehById(chellehId)
        val payload = buildJsonObject { put("id", chellehId) }
        enqueueAndSync("chellehs", "CHELLEH_DELETE", chellehId, payload)
    }

    suspend fun toggleChellehItem(chellehId: String, itemId: String, dateIso: String) {
        val memberId = memId()
        val existing = chellehDao.getLog(itemId, dateIso)
        if (existing != null) {
            chellehDao.deleteLogById(existing.id)
            val payload = buildJsonObject {
                put("item_id", itemId)
                put("log_date", dateIso)
            }
            enqueueAndSync("chelleh_logs", "CHELLEH_LOG_DELETE", existing.id, payload)
        } else {
            val id = UUID.randomUUID().toString()
            chellehDao.upsertLog(ChellehLogEntity(id, chellehId, itemId, memberId, dateIso, isDirty = true))
            val payload = buildJsonObject {
                put("id", id)
                put("chelleh_id", chellehId)
                put("item_id", itemId)
                put("member_id", memberId)
                put("log_date", dateIso)
            }
            enqueueAndSync("chelleh_logs", "CHELLEH_LOG_INSERT", id, payload)
        }
    }

    // --- 40-Day Discipline Matrix ---
    suspend fun addDisciplineRow(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val familyId = famId()
        val memberId = memId()
        val order = discDao.getRowsOnce().size
        val id = UUID.randomUUID().toString()
        discDao.upsertRow(DisciplineRowEntity(id, familyId, memberId, clean, order, isDirty = true))
        val payload = buildJsonObject {
            put("id", id)
            put("family_id", familyId)
            put("member_id", memberId)
            put("title", clean)
            put("sort_order", order)
        }
        enqueueAndSync("discipline_rows", "DISC_ROW_UPSERT", id, payload)
    }

    suspend fun deleteDisciplineRow(rowId: String) {
        discDao.deleteLogsForRow(rowId)
        discDao.deleteRowById(rowId)
        val payload = buildJsonObject { put("id", rowId) }
        enqueueAndSync("discipline_rows", "DISC_ROW_DELETE", rowId, payload)
    }

    suspend fun toggleDisciplineCell(rowId: String, dayIndex: Int) {
        val memberId = memId()
        val existing = discDao.getLog(rowId, dayIndex)
        if (existing != null) {
            discDao.deleteLogById(existing.id)
            val payload = buildJsonObject {
                put("row_id", rowId)
                put("member_id", memberId)
                put("day_index", dayIndex)
            }
            enqueueAndSync("discipline_logs", "DISC_LOG_DELETE", existing.id, payload)
        } else {
            val id = UUID.randomUUID().toString()
            discDao.upsertLog(DisciplineLogEntity(id, rowId, memberId, dayIndex, isDirty = true))
            val payload = buildJsonObject {
                put("id", id)
                put("row_id", rowId)
                put("member_id", memberId)
                put("day_index", dayIndex)
            }
            enqueueAndSync("discipline_logs", "DISC_LOG_INSERT", id, payload)
        }
    }

    // --- Personal Calendar Events ---
    suspend fun addPersonalEvent(
        title: String,
        category: String,
        calendarType: String,
        month: Int,
        day: Int,
        year: Int?,
        colorHex: String,
        isRecurring: Boolean,
        notifyEnabled: Boolean
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val familyId = famId()
        val memberId = memId()
        val id = UUID.randomUUID().toString()
        val entity = PersonalEventEntity(
            id = id,
            familyId = familyId,
            memberId = memberId,
            title = clean,
            category = category,
            calendarType = calendarType,
            eventMonth = month,
            eventDay = day,
            eventYear = year,
            colorHex = colorHex,
            isRecurring = isRecurring,
            notifyEnabled = notifyEnabled,
            isDirty = true
        )
        eventDao.upsert(entity)
        val payload = buildJsonObject {
            put("id", id)
            put("family_id", familyId)
            put("member_id", memberId)
            put("title", clean)
            put("category", category)
            put("calendar_type", calendarType)
            put("event_month", month)
            put("event_day", day)
            if (year != null) put("event_year", year)
            put("color_hex", colorHex)
            put("is_recurring", isRecurring)
            put("notify_enabled", notifyEnabled)
        }
        enqueueAndSync("personal_events", "EVENT_UPSERT", id, payload)
    }

    suspend fun deletePersonalEvent(eventId: String) {
        eventDao.deleteById(eventId)
        val payload = buildJsonObject { put("id", eventId) }
        enqueueAndSync("personal_events", "EVENT_DELETE", eventId, payload)
    }

    private suspend fun enqueueAndSync(table: String, op: String, recordId: String, payload: JsonObject) {
        queueDao.enqueue(
            SyncQueueEntity(
                tableName = table,
                operation = op,
                recordId = recordId,
                payloadJson = payload.toString()
            )
        )
        CalendarStatusService.refreshIfEnabled(context)
        SyncWorker.enqueueImmediate(context)
    }

    suspend fun syncNow(): Boolean {
        val session = sessionPrefs.current()
        if (!session.hasFamily) return true

        var token = session.accessToken ?: return false
        val familyId = session.familyId ?: return false
        val memberId = session.memberId ?: return false

        return try {
            flushQueue(token, familyId, memberId)
            pullAll(token, familyId, memberId)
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
                        flushQueue(token, familyId, memberId)
                        pullAll(token, familyId, memberId)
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

    private suspend fun flushQueue(token: String, familyId: String, memberId: String) {
        val pending = queueDao.getAllPending()
        for (item in pending) {
            try {
                val rawObj = Json.parseToJsonElement(item.payloadJson).jsonObject
                val fixed = fixOfflineIds(rawObj, familyId, memberId)
                when (item.operation) {
                    "UPSERT" -> api.upsert(token, "tasks?on_conflict=id", fixed)
                    "TASK_LOG_INSERT" -> api.upsert(token, "task_logs?on_conflict=task_id,member_id,log_date", fixed)
                    "TASK_LOG_DELETE" -> {
                        val tid = fixed["task_id"].toString().trim('"')
                        val d = fixed["log_date"].toString().trim('"')
                        api.deleteByQuery(token, "task_logs?task_id=eq.$tid&member_id=eq.$memberId&log_date=eq.$d")
                    }
                    "PRAYER_UPSERT" -> api.upsert(token, "prayer_logs?on_conflict=member_id,prayer_date,prayer_name", fixed)
                    "DAY_MODE_UPSERT" -> api.upsert(token, "worship_day_modes?on_conflict=member_id,log_date", fixed)
                    "QADA_UPSERT" -> api.upsert(token, "qada_bank?on_conflict=member_id,prayer_name", fixed)
                    "FASTING_UPSERT" -> api.upsert(token, "fasting_logs?on_conflict=member_id,fast_date", fixed)
                    "CHELLEH_UPSERT" -> api.upsert(token, "chellehs?on_conflict=id", fixed)
                    "CHELLEH_DELETE" -> {
                        val cid = fixed["id"].toString().trim('"')
                        api.deleteByQuery(token, "chellehs?id=eq.$cid")
                    }
                    "CHELLEH_ITEM_UPSERT" -> api.upsert(token, "chelleh_items?on_conflict=id", fixed)
                    "CHELLEH_LOG_INSERT" -> api.upsert(token, "chelleh_logs?on_conflict=item_id,log_date", fixed)
                    "CHELLEH_LOG_DELETE" -> {
                        val itemId = fixed["item_id"].toString().trim('"')
                        val d = fixed["log_date"].toString().trim('"')
                        api.deleteByQuery(token, "chelleh_logs?item_id=eq.$itemId&log_date=eq.$d")
                    }
                    "DISC_ROW_UPSERT" -> api.upsert(token, "discipline_rows?on_conflict=id", fixed)
                    "DISC_ROW_DELETE" -> {
                        val id = fixed["id"].toString().trim('"')
                        api.deleteByQuery(token, "discipline_rows?id=eq.$id")
                    }
                    "DISC_LOG_INSERT" -> api.upsert(token, "discipline_logs?on_conflict=row_id,member_id,day_index", fixed)
                    "DISC_LOG_DELETE" -> {
                        val rid = fixed["row_id"].toString().trim('"')
                        val idx = fixed["day_index"].toString().trim('"')
                        api.deleteByQuery(token, "discipline_logs?row_id=eq.$rid&member_id=eq.$memberId&day_index=eq.$idx")
                    }
                    "EVENT_UPSERT" -> api.upsert(token, "personal_events?on_conflict=id", fixed)
                    "EVENT_DELETE" -> {
                        val id = fixed["id"].toString().trim('"')
                        api.deleteByQuery(token, "personal_events?id=eq.$id")
                    }
                }
                queueDao.deleteById(item.id)
            } catch (ex: SupabaseHttpException) {
                if (ex.code == 401) throw ex
                val nextRetry = item.retryCount + 1
                val isPermanentClientError = ex.code in 400..499 && ex.code != 408 && ex.code != 429
                if (isPermanentClientError && nextRetry >= 5) {
                    // Drop poison-pill row after repeated permanent failures so other syncs are never blocked.
                    queueDao.deleteById(item.id)
                } else {
                    queueDao.markFailed(item.id, nextRetry, "HTTP ${ex.code}: ${ex.message?.take(120)}")
                }
            } catch (ex: Exception) {
                queueDao.markFailed(item.id, item.retryCount + 1, ex.message?.take(120))
            }
        }
    }

    private fun fixOfflineIds(raw: JsonObject, familyId: String, memberId: String): JsonObject {
        return buildJsonObject {
            for ((k, v) in raw) {
                val str = v.toString().trim('"')
                when {
                    str == "offline-local" -> put(k, familyId)
                    str == "offline-member" -> put(k, memberId)
                    else -> put(k, v)
                }
            }
        }
    }

    private suspend fun pullAll(token: String, familyId: String, memberId: String) {
        val today = PersianDateUtil.todayIso()

        val remoteTasks = api.fetchTasks(token, familyId)
        val remoteTaskLogs = runCatching { api.fetchTaskLogs(token, memberId, today) }.getOrDefault(emptyList())
        val doneTaskIds = remoteTaskLogs.map { it.taskId }.toSet()
        val localTasks = taskDao.getAllOnce().associateBy { it.id }
        val mergedTasks = remoteTasks.map { rt ->
            val loc = localTasks[rt.id]
            if (loc != null && loc.isDirty) loc
            else TaskEntity(
                id = rt.id,
                familyId = rt.familyId,
                assignedTo = rt.assignedTo,
                title = rt.title,
                category = rt.category ?: "household",
                scope = rt.scope ?: "personal_solo",
                isDaily = rt.isDaily ?: true,
                rotationEnabled = rt.rotationEnabled ?: false,
                rewardPoints = rt.rewardPoints ?: 10,
                completedOnDate = if (rt.id in doneTaskIds) today else null,
                isDirty = false
            )
        }
        taskDao.upsertAll(mergedTasks)
        if (remoteTasks.isEmpty()) taskDao.clearSynced() else taskDao.pruneSyncedNotIn(remoteTasks.map { it.id })

        val rPrayers = runCatching { api.fetchPrayerLogs(token, memberId, today) }.getOrNull()
        if (rPrayers != null) {
            val dirtyPrayerKeys = prayerDao.getForDateOnce(today).filter { it.isDirty }.map { it.prayerName }.toSet()
            prayerDao.upsertAll(rPrayers.filter { it.prayerName !in dirtyPrayerKeys }.map {
                PrayerLogEntity(it.id, it.familyId, it.memberId, it.prayerDate, it.prayerName, it.status, it.pointsAwarded, isDirty = false)
            })
        }

        val rMode = runCatching { api.fetchDayModes(token, memberId, today) }.getOrNull()?.firstOrNull()
        if (rMode != null) {
            prayerDao.upsertDayMode(WorshipDayModeEntity(rMode.id, rMode.familyId, rMode.memberId, rMode.logDate, rMode.dayMode, isDirty = false))
        }

        val rQada = runCatching { api.fetchQadaBank(token, memberId) }.getOrNull()
        if (rQada != null) {
            val dirtyQada = prayerDao.getQadaBankOnce().filter { it.isDirty }.map { it.prayerName }.toSet()
            prayerDao.upsertAllQada(rQada.filter { it.prayerName !in dirtyQada }.map {
                QadaBankEntity(it.id, it.memberId, it.prayerName, it.remainingCount, isDirty = false)
            })
        }

        val rFast = runCatching { api.fetchFastings(token, memberId, today) }.getOrNull()?.firstOrNull()
        if (rFast != null) {
            prayerDao.upsertFasting(FastingLogEntity(rFast.id, rFast.familyId, rFast.memberId, rFast.fastDate, rFast.fastType, isDirty = false))
        }

        val rChellehs = runCatching { api.fetchChellehs(token, familyId) }.getOrNull()
        val rItems = runCatching { api.fetchChellehItems(token) }.getOrNull()
        val rCLogs = runCatching { api.fetchChellehLogs(token, today) }.getOrNull()
        if (rChellehs != null) {
            val localChellehs = chellehDao.getChellehsOnce().associateBy { it.id }
            val mergedChellehs = rChellehs.map {
                val loc = localChellehs[it.id]
                if (loc != null && loc.isDirty) loc
                else ChellehEntity(it.id, it.familyId, it.ownerId, it.title, it.chellehType ?: "do", it.startDate, it.durationDays, isDirty = false)
            }
            chellehDao.upsertChellehs(mergedChellehs)
            if (rChellehs.isEmpty()) chellehDao.clearSyncedChellehs() else chellehDao.pruneSyncedChellehs(rChellehs.map { it.id })
        }
        if (rItems != null) {
            val localItems = chellehDao.getItemsOnce().associateBy { it.id }
            chellehDao.upsertItems(rItems.map {
                val loc = localItems[it.id]
                if (loc != null && loc.isDirty) loc
                else ChellehItemEntity(it.id, it.chellehId, it.title, it.sortOrder, isDirty = false)
            })
            if (rItems.isEmpty()) chellehDao.clearSyncedItems() else chellehDao.pruneSyncedItems(rItems.map { it.id })
        }
        if (rCLogs != null) {
            val dirtyItemDates = chellehDao.getLogsForDateOnce(today).filter { it.isDirty }.map { it.itemId to it.logDate }.toSet()
            chellehDao.upsertLogs(rCLogs.filter { (it.itemId to it.logDate) !in dirtyItemDates }.map {
                ChellehLogEntity(it.id, it.chellehId, it.itemId, it.memberId, it.logDate, isDirty = false)
            })
        }

        val rDiscRows = runCatching { api.fetchDisciplineRows(token, memberId) }.getOrNull()
        val rDiscLogs = runCatching { api.fetchDisciplineLogs(token, memberId) }.getOrNull()
        if (rDiscRows != null) {
            val localDiscRows = discDao.getRowsOnce().associateBy { it.id }
            discDao.upsertRows(rDiscRows.map {
                val loc = localDiscRows[it.id]
                if (loc != null && loc.isDirty) loc
                else DisciplineRowEntity(it.id, it.familyId, it.memberId, it.title, it.sortOrder, isDirty = false)
            })
            if (rDiscRows.isEmpty()) discDao.clearSyncedRows() else discDao.pruneSyncedRows(rDiscRows.map { it.id })
        }
        if (rDiscLogs != null) {
            val dirtyDiscKeys = discDao.getLogsOnce().filter { it.isDirty }.map { it.rowId to it.dayIndex }.toSet()
            discDao.upsertLogs(rDiscLogs.filter { (it.rowId to it.dayIndex) !in dirtyDiscKeys }.map {
                DisciplineLogEntity(it.id, it.rowId, it.memberId, it.dayIndex, isDirty = false)
            })
        }

        val rEvents = runCatching { api.fetchPersonalEvents(token, familyId) }.getOrNull()
        if (rEvents != null) {
            val localEvents = eventDao.getAllOnce().associateBy { it.id }
            eventDao.upsertAll(rEvents.map {
                val loc = localEvents[it.id]
                if (loc != null && loc.isDirty) loc
                else PersonalEventEntity(
                    id = it.id,
                    familyId = it.familyId,
                    memberId = it.memberId,
                    title = it.title,
                    category = it.category,
                    calendarType = it.calendarType,
                    eventMonth = it.eventMonth,
                    eventDay = it.eventDay,
                    eventYear = it.eventYear,
                    colorHex = it.colorHex,
                    isRecurring = it.isRecurring,
                    notifyEnabled = it.notifyEnabled,
                    notes = it.notes,
                    isDirty = false
                )
            })
            if (rEvents.isEmpty()) eventDao.clearSynced() else eventDao.pruneSyncedNotIn(rEvents.map { it.id })
        }
    }
}
