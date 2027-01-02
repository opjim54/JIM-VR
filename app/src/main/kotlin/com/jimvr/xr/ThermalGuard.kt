package com.jimvr.xr

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

/** API 26-36 safe thermal and battery monitor with 1.5 C hysteresis. */
class ThermalGuard(private val context: Context, private val onChange: (Level) -> Unit) {
    enum class Level { COOL, WARM, HOT, CRITICAL }

    private val power = context.getSystemService(PowerManager::class.java)
    private var status = 0

    @Volatile var batteryTemp = 30f; private set
    @Volatile var batteryPercent = 100; private set
    var level = Level.COOL; private set

    private var thermalListener: Any? = null
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent) = readBattery(i)
    }

    fun start() {
        if (Build.VERSION.SDK_INT >= 29 && power != null) {
            runCatching {
                val l = PowerManager.OnThermalStatusChangedListener { st -> status = st; evaluate() }
                thermalListener = l
                power.addThermalStatusListener(Compat.mainExecutor(context), l)
            }
        }
        runCatching {
            context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let(::readBattery)
            registered = true
        }
    }

    fun stop() {
        if (Build.VERSION.SDK_INT >= 29 && power != null) {
            runCatching {
                (thermalListener as? PowerManager.OnThermalStatusChangedListener)?.let {
                    power.removeThermalStatusListener(it)
                }
            }
            thermalListener = null
        }
        if (registered) {
            runCatching { context.unregisterReceiver(receiver) }
            registered = false
        }
    }

    private fun readBattery(i: Intent) {
        val raw = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) / 10f
        if (raw in 5f..70f) batteryTemp = raw
        val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 100)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        batteryPercent = (lvl * 100 / scale).coerceIn(0, 100)
        evaluate()
    }

    private fun evaluate() {
        val next = classify(status, batteryTemp, level)
        if (next != level) {
            level = next
            onChange(next)
        }
    }

    companion object {
        fun classify(status: Int, temp: Float, current: Level): Level {
            fun over(limit: Float, l: Level) = temp >= if (current >= l) limit - 1.5f else limit
            return when {
                status >= 4 || over(48.5f, Level.CRITICAL) -> Level.CRITICAL
                status >= 3 || over(44.0f, Level.HOT) -> Level.HOT
                status >= 2 || over(39.5f, Level.WARM) -> Level.WARM
                else -> Level.COOL
            }
        }
    }
}
