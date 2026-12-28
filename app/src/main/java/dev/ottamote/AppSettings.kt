package dev.ottamote

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class ThemeMode { SYSTEM, LIGHT, DARK }

internal data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val haptics: Boolean = true,
    val autoConnect: Boolean = true,
)

internal class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ottamote_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state = _state.asStateFlow()

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString(THEME, mode.name).apply()
        _state.value = _state.value.copy(theme = mode)
    }

    fun setHaptics(enabled: Boolean) {
        prefs.edit().putBoolean(HAPTICS, enabled).apply()
        _state.value = _state.value.copy(haptics = enabled)
    }

    fun setAutoConnect(enabled: Boolean) {
        prefs.edit().putBoolean(AUTO_CONNECT, enabled).apply()
        _state.value = _state.value.copy(autoConnect = enabled)
    }

    private fun load(): AppSettings = AppSettings(
        theme = runCatching { ThemeMode.valueOf(prefs.getString(THEME, ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM),
        haptics = prefs.getBoolean(HAPTICS, true),
        autoConnect = prefs.getBoolean(AUTO_CONNECT, true),
    )

    companion object {
        private const val THEME = "theme"
        private const val HAPTICS = "haptics"
        private const val AUTO_CONNECT = "auto_connect"
    }
}
