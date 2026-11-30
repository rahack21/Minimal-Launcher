package com.minima.launcher.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.minima.launcher.data.BatteryMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BatteryStatus(val level: Int = 100, val charging: Boolean = false, val powerSave: Boolean = false)

/**
 * Watches battery level and system power-saver. Only listens while the launcher is visible
 * (start/stop are tied to Activity onStart/onStop) so it costs nothing in the background.
 */
class BatteryMonitor(private val context: Context) {
    private val power = context.getSystemService(PowerManager::class.java)
    private val _status = MutableStateFlow(BatteryStatus())
    val status: StateFlow<BatteryStatus> = _status.asStateFlow()
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            refresh(if (intent.action == Intent.ACTION_BATTERY_CHANGED) intent else null)
        }
    }

    fun start() {
        if (registered) return
        registered = true
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        val sticky = ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh(sticky)
    }

    fun stop() {
        if (!registered) return
        registered = false
        runCatching { context.unregisterReceiver(receiver) }
    }

    private fun refresh(batteryIntent: Intent?) {
        val i = batteryIntent
            ?: ContextCompat.registerReceiver(
                context, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        val prev = _status.value
        val level = i?.let {
            val l = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val s = it.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (l >= 0 && s > 0) l * 100 / s else null
        } ?: prev.level
        val charging = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)?.let {
            it == BatteryManager.BATTERY_STATUS_CHARGING || it == BatteryManager.BATTERY_STATUS_FULL
        } ?: prev.charging
        _status.value = BatteryStatus(level, charging, power.isPowerSaveMode)
    }

    companion object {
        /** Low-power mode: animations off, widget updates paused, pure-black surfaces. */
        fun isLowPower(mode: BatteryMode, s: BatteryStatus): Boolean = when (mode) {
            BatteryMode.OFF -> false
            BatteryMode.ALWAYS -> true
            BatteryMode.AUTO -> s.powerSave || (s.level <= 20 && !s.charging)
        }
    }
}
