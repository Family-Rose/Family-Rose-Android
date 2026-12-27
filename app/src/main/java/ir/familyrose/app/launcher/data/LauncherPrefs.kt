package ir.familyrose.app.launcher.data

import android.content.Context
import ir.familyrose.app.launcher.model.LauncherConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Lightweight persistent store for the 3D Custom Launcher settings and pinned dock apps.
 */
class LauncherPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("family_rose_launcher", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _configFlow = MutableStateFlow(readConfig())
    val configFlow: StateFlow<LauncherConfig> = _configFlow.asStateFlow()

    fun current(): LauncherConfig = _configFlow.value

    private fun readConfig(): LauncherConfig {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return LauncherConfig()
        return runCatching { json.decodeFromString<LauncherConfig>(raw) }
            .getOrDefault(LauncherConfig())
    }

    fun update(transform: (LauncherConfig) -> LauncherConfig) {
        val raw = transform(_configFlow.value)
        val clamped = raw.copy(
            parallaxIntensity = raw.parallaxIntensity.coerceIn(0f, 1f),
            depthBlurIntensity = raw.depthBlurIntensity.coerceIn(0f, 1f),
            pinnedComponents = raw.pinnedComponents.distinct().take(12)
        )
        prefs.edit().putString(KEY_CONFIG, json.encodeToString(clamped)).apply()
        _configFlow.value = clamped
    }

    fun togglePinned(componentKey: String) {
        update { cfg ->
            val next = if (componentKey in cfg.pinnedComponents) {
                cfg.pinnedComponents - componentKey
            } else {
                (cfg.pinnedComponents + componentKey).take(12)
            }
            cfg.copy(pinnedComponents = next)
        }
    }

    fun resetDefaults() {
        prefs.edit().remove(KEY_CONFIG).apply()
        _configFlow.value = LauncherConfig()
    }

    companion object {
        private const val KEY_CONFIG = "launcher_config_json"
    }
}
