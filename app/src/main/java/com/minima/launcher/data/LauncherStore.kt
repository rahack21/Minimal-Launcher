package com.minima.launcher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** Single source of truth for launcher data, persisted locally as JSON. */
class LauncherStore(context: Context) {
    private val prefs = context.getSharedPreferences("launcher_state", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        prefs.getString(KEY, null)
            ?.let { runCatching { StateJson.decode(JSONObject(it)) }.getOrNull() }
            ?: LauncherState()
    )
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    @Synchronized
    fun update(transform: (LauncherState) -> LauncherState) {
        val prev = _state.value
        val next = transform(prev)
        if (next == prev) return
        _state.value = next
        prefs.edit().putString(KEY, StateJson.encode(next).toString()).apply()
    }

    private companion object {
        const val KEY = "state_v1"
    }
}
