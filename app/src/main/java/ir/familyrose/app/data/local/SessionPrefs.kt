package ir.familyrose.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserSession(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val userId: String? = null,
    val email: String? = null,
    val familyId: String? = null,
    val memberId: String? = null,
    val displayName: String? = null,
    val persistentNotificationEnabled: Boolean = true,
    val lastSyncAtMs: Long = 0L
) {
    val isLoggedIn: Boolean get() = !accessToken.isNullOrBlank() && !familyId.isNullOrBlank()
}

class SessionPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("family_rose_session", Context.MODE_PRIVATE)
    private val _sessionFlow = MutableStateFlow(readSession())
    val sessionFlow: StateFlow<UserSession> = _sessionFlow.asStateFlow()

    fun current(): UserSession = _sessionFlow.value

    private fun readSession(): UserSession = UserSession(
        accessToken = prefs.getString("access_token", null),
        refreshToken = prefs.getString("refresh_token", null),
        userId = prefs.getString("user_id", null),
        email = prefs.getString("email", null),
        familyId = prefs.getString("family_id", null),
        memberId = prefs.getString("member_id", null),
        displayName = prefs.getString("display_name", null),
        persistentNotificationEnabled = prefs.getBoolean("persistent_notif", true),
        lastSyncAtMs = prefs.getLong("last_sync_ms", 0L)
    )

    fun saveAuth(
        accessToken: String,
        refreshToken: String,
        userId: String,
        email: String,
        familyId: String?,
        memberId: String?,
        displayName: String?
    ) {
        prefs.edit()
            .putString("access_token", accessToken)
            .putString("refresh_token", refreshToken)
            .putString("user_id", userId)
            .putString("email", email)
            .putString("family_id", familyId)
            .putString("member_id", memberId)
            .putString("display_name", displayName)
            .apply()
        _sessionFlow.value = readSession()
    }

    fun updateTokens(accessToken: String, refreshToken: String) {
        prefs.edit()
            .putString("access_token", accessToken)
            .putString("refresh_token", refreshToken)
            .apply()
        _sessionFlow.value = readSession()
    }

    fun setPersistentNotification(enabled: Boolean) {
        prefs.edit().putBoolean("persistent_notif", enabled).apply()
        _sessionFlow.value = readSession()
    }

    fun setLastSync(ms: Long) {
        prefs.edit().putLong("last_sync_ms", ms).apply()
        _sessionFlow.value = readSession()
    }

    fun clear() {
        val keepNotif = current().persistentNotificationEnabled
        prefs.edit().clear().putBoolean("persistent_notif", keepNotif).apply()
        _sessionFlow.value = readSession()
    }
}
