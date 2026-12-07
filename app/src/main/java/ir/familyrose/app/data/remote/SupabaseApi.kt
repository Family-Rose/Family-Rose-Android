package ir.familyrose.app.data.remote

import ir.familyrose.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable
data class AuthTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    val user: AuthUserDto
)

@Serializable
data class AuthUserDto(
    val id: String,
    val email: String? = null
)

@Serializable
data class RemoteMemberDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("display_name") val displayName: String? = null
)

@Serializable
data class RemoteTaskDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("assigned_to") val assignedTo: String? = null,
    val title: String,
    val scope: String? = "personal",
    @SerialName("is_daily") val isDaily: Boolean? = true,
    @SerialName("rotation_enabled") val rotationEnabled: Boolean? = false
)

@Serializable
data class RemoteTaskLogDto(
    @SerialName("task_id") val taskId: String,
    @SerialName("log_date") val logDate: String,
    val completed: Boolean = true
)

class SupabaseHttpException(val code: Int, message: String) : Exception(message)

class SupabaseApi {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anonKey = BuildConfig.SUPABASE_ANON_KEY

    suspend fun signIn(email: String, password: String): AuthTokenResponse = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("email", email.trim())
            put("password", password)
        }.toString()
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/token?grant_type=password")
            .header("apikey", anonKey)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()
        executeJson(req)
    }

    suspend fun refresh(refreshToken: String): AuthTokenResponse = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("refresh_token", refreshToken)
        }.toString()
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
            .header("apikey", anonKey)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()
        executeJson(req)
    }

    suspend fun claimAndFetchMembership(accessToken: String, userId: String): RemoteMemberDto? = withContext(Dispatchers.IO) {
        runCatching {
            val claimReq = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/claim_my_family_membership")
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMedia))
                .build()
            client.newCall(claimReq).execute().close()
        }
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/family_members?auth_user_id=eq.$userId&select=id,family_id,display_name&limit=1")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        val list: List<RemoteMemberDto> = executeJson(req)
        list.firstOrNull()
    }

    suspend fun fetchTasks(accessToken: String, familyId: String): List<RemoteTaskDto> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/tasks?family_id=eq.$familyId&select=id,family_id,assigned_to,title,scope,is_daily,rotation_enabled")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        executeJson(req)
    }

    suspend fun fetchTaskLogsForDate(accessToken: String, familyId: String, dateIso: String): List<RemoteTaskLogDto> =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/task_logs?family_id=eq.$familyId&log_date=eq.$dateIso&select=task_id,log_date,completed")
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            executeJson(req)
        }

    suspend fun upsertTask(accessToken: String, payload: JsonObject) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/tasks")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        executeNoBody(req)
    }

    suspend fun setTaskLog(accessToken: String, payload: JsonObject) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/task_logs?on_conflict=task_id,member_id,log_date")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        executeNoBody(req)
    }

    private inline fun <reified T> executeJson(req: Request): T {
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw SupabaseHttpException(resp.code, raw.ifBlank { "HTTP ${resp.code}" })
            }
            return json.decodeFromString(raw)
        }
    }

    private fun executeNoBody(req: Request) {
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val raw = resp.body?.string().orEmpty()
                throw SupabaseHttpException(resp.code, raw.ifBlank { "HTTP ${resp.code}" })
            }
        }
    }
}
