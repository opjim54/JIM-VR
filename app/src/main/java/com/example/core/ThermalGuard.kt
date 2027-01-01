package com.example.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThermalLevel(val labelEn: String, val labelBn: String) {
    COOL("Cool", "স্বাভাবিক"),
    WARM("Warm", "হালকা গরম"),
    HOT("Hot", "গরম — অপ্টিমাইজড"),
    CRITICAL("Critical", "অতিরিক্ত গরম"),
}

@Immutable
data class ThermalStatus(
    val level: ThermalLevel = ThermalLevel.COOL,
    val batteryTempC: Float = 0f,
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
)

/**
 * Monitors Android thermal headroom & battery temperature with 1.5°C hysteresis
 * so adaptive quality scales smoothly without rapid oscillation.
 */
class ThermalGuard(context: Context) {
    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(PowerManager::class.java)

    private val _status = MutableStateFlow(ThermalStatus())
    val status: StateFlow<ThermalStatus> = _status.asStateFlow()

    private var androidThermalState = 0
    private var started = false

    private val thermalListener: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        PowerManager.OnThermalStatusChangedListener { next ->
            androidThermalState = next
            evaluate()
        }
    } else {
        null
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent != null) readBattery(intent)
        }
    }

    fun start() {
        if (started) return
        started = true
        val listener = thermalListener
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && listener is PowerManager.OnThermalStatusChangedListener) {
            runCatching {
                powerManager?.addThermalStatusListener(appContext.mainExecutor, listener)
            }
        }
        runCatching {
            val sticky = appContext.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (sticky != null) readBattery(sticky)
        }
    }

    fun stop() {
        if (!started) return
        started = false
        val listener = thermalListener
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && listener is PowerManager.OnThermalStatusChangedListener) {
            runCatching { powerManager?.removeThermalStatusListener(listener) }
        }
        runCatching { appContext.unregisterReceiver(batteryReceiver) }
    }

    private fun readBattery(intent: Intent) {
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val statusCode = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = statusCode == BatteryManager.BATTERY_STATUS_CHARGING ||
            statusCode == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0) (level * 100) / scale else -1
        _status.value = _status.value.copy(
            batteryTempC = tempTenths / 10f,
            batteryPercent = pct,
            isCharging = charging,
        )
        evaluate()
    }

    private fun evaluate() {
        val cur = _status.value
        val nextLevel = classifyThermalLevel(
            androidStatus = androidThermalState,
            batteryTempC = cur.batteryTempC,
            current = cur.level,
        )
        if (nextLevel != cur.level) {
            _status.value = cur.copy(level = nextLevel)
        }
    }

    companion object {
        const val API_MODERATE = 2 // PowerManager.THERMAL_STATUS_MODERATE
        const val API_SEVERE = 3   // PowerManager.THERMAL_STATUS_SEVERE
        const val API_CRITICAL = 4 // PowerManager.THERMAL_STATUS_CRITICAL

        /** Pure hysteresis classifier (unit-testable on JVM). */
        fun classifyThermalLevel(
            androidStatus: Int,
            batteryTempC: Float,
            current: ThermalLevel,
        ): ThermalLevel {
            fun exceeds(limit: Float, level: ThermalLevel): Boolean {
                val threshold = if (current.ordinal >= level.ordinal) limit - 1.5f else limit
                return batteryTempC >= threshold
            }
            return when {
                androidStatus >= API_CRITICAL || exceeds(47f, ThermalLevel.CRITICAL) -> ThermalLevel.CRITICAL
                androidStatus >= API_SEVERE || exceeds(43f, ThermalLevel.HOT) -> ThermalLevel.HOT
                androidStatus >= API_MODERATE || exceeds(39f, ThermalLevel.WARM) -> ThermalLevel.WARM
                else -> ThermalLevel.COOL
            }
        }
    }
}
