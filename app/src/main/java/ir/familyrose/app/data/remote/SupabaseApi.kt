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
data class AuthUserDto(val id: String, val email: String? = null)

@Serializable
data class RemoteFamilyDto(
    val id: String,
    val name: String,
    @SerialName("invite_code") val inviteCode: String = "",
    val city: String? = null
)

@Serializable
data class RemoteMemberDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("display_name") val displayName: String? = null,
    val gender: String? = "male",
    val role: String? = "member",
    @SerialName("member_type") val memberType: String? = "member",
    @SerialName("birth_date") val birthDate: String? = null,
    @SerialName("accent_color") val accentColor: String? = "#D88C9A",
    val email: String? = null
)

@Serializable
data class RemoteTaskDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("assigned_to") val assignedTo: String? = null,
    val title: String,
    val category: String? = "household",
    val scope: String? = "personal_solo",
    @SerialName("is_daily") val isDaily: Boolean? = true,
    @SerialName("rotation_enabled") val rotationEnabled: Boolean? = false,
    @SerialName("reward_points") val rewardPoints: Int? = 10
)

@Serializable
data class RemoteTaskLogDto(
    val id: String,
    @SerialName("task_id") val taskId: String,
    @SerialName("member_id") val memberId: String,
    @SerialName("log_date") val logDate: String
)

@Serializable
data class RemotePrayerLogDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("member_id") val memberId: String,
    @SerialName("prayer_date") val prayerDate: String,
    @SerialName("prayer_name") val prayerName: String,
    val status: String,
    @SerialName("points_awarded") val pointsAwarded: Int = 0
)

@Serializable
data class RemoteDayModeDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("member_id") val memberId: String,
    @SerialName("log_date") val logDate: String,
    @SerialName("day_mode") val dayMode: String
)

@Serializable
data class RemoteQadaDto(
    val id: String,
    @SerialName("member_id") val memberId: String,
    @SerialName("prayer_name") val prayerName: String,
    @SerialName("remaining_count") val remainingCount: Int = 0
)

@Serializable
data class RemoteFastingDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("member_id") val memberId: String,
    @SerialName("fast_date") val fastDate: String,
    @SerialName("fast_type") val fastType: String
)

@Serializable
data class RemoteChellehDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    @SerialName("chelleh_type") val chellehType: String? = "do",
    @SerialName("start_date") val startDate: String,
    @SerialName("duration_days") val durationDays: Int = 40
)

@Serializable
data class RemoteChellehItemDto(
    val id: String,
    @SerialName("chelleh_id") val chellehId: String,
    val title: String,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class RemoteChellehLogDto(
    val id: String,
    @SerialName("chelleh_id") val chellehId: String,
    @SerialName("item_id") val itemId: String,
    @SerialName("member_id") val memberId: String,
    @SerialName("log_date") val logDate: String
)

@Serializable
data class RemoteDisciplineRowDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("member_id") val memberId: String,
    val title: String,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class RemoteDisciplineLogDto(
    val id: String,
    @SerialName("row_id") val rowId: String,
    @SerialName("member_id") val memberId: String,
    @SerialName("day_index") val dayIndex: Int
)

@Serializable
data class RemotePersonalEventDto(
    val id: String,
    @SerialName("family_id") val familyId: String,
    @SerialName("member_id") val memberId: String,
    val title: String,
    val category: String = "custom",
    @SerialName("calendar_type") val calendarType: String = "jalali",
    @SerialName("event_month") val eventMonth: Int,
    @SerialName("event_day") val eventDay: Int,
    @SerialName("event_year") val eventYear: Int? = null,
    @SerialName("color_hex") val colorHex: String = "#D88C9A",
    @SerialName("is_recurring") val isRecurring: Boolean = true,
    @SerialName("notify_enabled") val notifyEnabled: Boolean = true,
    val notes: String? = null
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

    suspend fun signUp(email: String, password: String): AuthTokenResponse = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("email", email.trim())
            put("password", password)
        }.toString()
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/signup")
            .header("apikey", anonKey)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()
        executeJson(req)
    }

    suspend fun refresh(refreshToken: String): AuthTokenResponse = withContext(Dispatchers.IO) {
        val body = buildJsonObject { put("refresh_token", refreshToken) }.toString()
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
            .url("$baseUrl/rest/v1/family_members?auth_user_id=eq.$userId&is_active=eq.true&select=id,family_id,display_name,gender,role,member_type,birth_date,accent_color,email&limit=1")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        executeJson<List<RemoteMemberDto>>(req).firstOrNull()
    }

    suspend fun createFamilyWithOwner(
        token: String,
        familyName: String,
        displayName: String,
        cityName: String?
    ) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("p_family_name", familyName.trim())
            put("p_display_name", displayName.trim().ifBlank { "سرپرست خانواده" })
            if (cityName != null) put("p_city", cityName) else put("p_city", kotlinx.serialization.json.JsonNull)
            put("p_accent_color", "#D88C9A")
        }.toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/rpc/create_family_with_owner")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()
        executeNoBody(req)
    }

    suspend fun joinFamilyByInviteCode(
        token: String,
        inviteCode: String,
        displayName: String
    ) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("p_invite_code", inviteCode.trim().uppercase())
            put("p_display_name", displayName.trim().ifBlank { "عضو خانواده" })
            put("p_accent_color", "#98546D")
        }.toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/rpc/join_family_by_invite_code")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()
        executeNoBody(req)
    }

    suspend fun addFamilyMemberByEmail(
        token: String,
        email: String,
        displayName: String,
        memberType: String
    ) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("p_email", email.trim())
            put("p_display_name", displayName.trim())
            put("p_member_type", memberType)
        }.toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/rpc/add_family_member_by_email")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()
        executeNoBody(req)
    }

    suspend fun fetchFamily(token: String, familyId: String): RemoteFamilyDto? =
        getList<List<RemoteFamilyDto>>(token, "families?id=eq.$familyId&select=id,name,invite_code,city&limit=1").firstOrNull()

    suspend fun fetchFamilyMembers(token: String, familyId: String): List<RemoteMemberDto> =
        getList(token, "family_members?family_id=eq.$familyId&is_active=eq.true&select=id,family_id,display_name,gender,role,member_type,birth_date,accent_color,email")

    suspend fun updateMyProfile(
        token: String,
        memberId: String,
        displayName: String,
        gender: String,
        birthDate: String?,
        accentHex: String
    ) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("display_name", displayName.trim())
            put("gender", gender)
            if (birthDate.isNullOrBlank()) put("birth_date", kotlinx.serialization.json.JsonNull) else put("birth_date", birthDate)
            put("accent_color", accentHex)
        }.toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/family_members?id=eq.$memberId")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $token")
            .header("Prefer", "return=minimal")
            .patch(body.toRequestBody(jsonMedia))
            .build()
        executeNoBody(req)
    }

    suspend fun fetchTasks(token: String, familyId: String): List<RemoteTaskDto> =
        getList(token, "tasks?family_id=eq.$familyId&select=id,family_id,assigned_to,title,category,scope,is_daily,rotation_enabled,reward_points")

    suspend fun fetchTaskLogs(token: String, memberId: String, dateIso: String): List<RemoteTaskLogDto> =
        getList(token, "task_logs?member_id=eq.$memberId&log_date=eq.$dateIso&select=id,task_id,member_id,log_date")

    suspend fun fetchPrayerLogs(token: String, memberId: String, dateIso: String): List<RemotePrayerLogDto> =
        getList(token, "prayer_logs?member_id=eq.$memberId&prayer_date=eq.$dateIso&select=id,family_id,member_id,prayer_date,prayer_name,status,points_awarded")

    suspend fun fetchDayModes(token: String, memberId: String, dateIso: String): List<RemoteDayModeDto> =
        getList(token, "worship_day_modes?member_id=eq.$memberId&log_date=eq.$dateIso&select=id,family_id,member_id,log_date,day_mode")

    suspend fun fetchQadaBank(token: String, memberId: String): List<RemoteQadaDto> =
        getList(token, "qada_bank?member_id=eq.$memberId&select=id,member_id,prayer_name,remaining_count")

    suspend fun fetchFastings(token: String, memberId: String, dateIso: String): List<RemoteFastingDto> =
        getList(token, "fasting_logs?member_id=eq.$memberId&fast_date=eq.$dateIso&select=id,family_id,member_id,fast_date,fast_type")

    suspend fun fetchChellehs(token: String, familyId: String): List<RemoteChellehDto> =
        getList(token, "chellehs?family_id=eq.$familyId&select=id,family_id,owner_id,title,chelleh_type,start_date,duration_days")

    suspend fun fetchChellehItems(token: String): List<RemoteChellehItemDto> =
        getList(token, "chelleh_items?select=id,chelleh_id,title,sort_order")

    suspend fun fetchChellehLogs(token: String, dateIso: String): List<RemoteChellehLogDto> =
        getList(token, "chelleh_logs?log_date=eq.$dateIso&select=id,chelleh_id,item_id,member_id,log_date")

    suspend fun fetchDisciplineRows(token: String, memberId: String): List<RemoteDisciplineRowDto> =
        getList(token, "discipline_rows?member_id=eq.$memberId&select=id,family_id,member_id,title,sort_order&order=sort_order.asc")

    suspend fun fetchDisciplineLogs(token: String, memberId: String): List<RemoteDisciplineLogDto> =
        getList(token, "discipline_logs?member_id=eq.$memberId&select=id,row_id,member_id,day_index")

    suspend fun fetchPersonalEvents(token: String, familyId: String): List<RemotePersonalEventDto> =
        getList(token, "personal_events?family_id=eq.$familyId&select=id,family_id,member_id,title,category,calendar_type,event_month,event_day,event_year,color_hex,is_recurring,notify_enabled,notes")

    suspend fun upsert(token: String, pathAndConflict: String, payload: JsonObject) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/$pathAndConflict")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $token")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        executeNoBody(req)
    }

    suspend fun deleteByQuery(token: String, pathAndFilter: String) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/$pathAndFilter")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $token")
            .delete()
            .build()
        executeNoBody(req)
    }

    suspend fun updateFamilyCity(token: String, familyId: String, cityName: String) = withContext(Dispatchers.IO) {
        val body = buildJsonObject { put("city", cityName) }.toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/families?id=eq.$familyId")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $token")
            .header("Prefer", "return=minimal")
            .patch(body.toRequestBody(jsonMedia))
            .build()
        executeNoBody(req)
    }

    private suspend inline fun <reified T> getList(token: String, path: String): T = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/$path")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        executeJson(req)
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
