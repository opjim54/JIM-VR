package com.jimvr.xr

import android.content.Context
import java.util.Locale
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** Persistent JIM-VR preferences; never mutates Android system settings. */
class Prefs(context: Context) {
    private val store = context.applicationContext.getSharedPreferences("jimvr_v3", Context.MODE_PRIVATE)

    var bangla by bool("bangla", Locale.getDefault().language.equals("bn", ignoreCase = true))
    var stereo by bool("stereo", true)
    var dwell by bool("dwell", true)
    var hands by bool("hands", true)
    /** ARCore 6DoF Room scanning: opt-in so non-ARCore phones open instantaneously with zero stalls. */
    var room by bool("room", false)
    var handPointer by bool("handPointer", true)
    var environment: Int
        get() = store.getInt("environment", Environment.DEFAULT).let { if (Environment.isValid(it)) it else Environment.DEFAULT }
        set(value) = store.edit().putInt("environment", if (Environment.isValid(value)) value else Environment.DEFAULT).apply()
    var wristMenu by bool("wristMenu", true)
    var demo by bool("demo", false)
    var keySound by bool("keySound", true)
    var ipdMm by int("ipd", 63, 54..74)
    var lensMm by int("lens", 42, 32..60)
    var distortion by int("distortion", 100, 0..160)
    var pcAddress by string("pcAddress", "")
    var pcAuto by bool("pcAuto", false)
    var notesText by string("notesText", "Welcome to JIM-VR Spatial Notes!\nPinch or look to explore 26 animated 360 worlds, Luxury Cinema, and 3D Katana VR.")
    var kopaBest by int("kopaBest", 0, 0..999999)
    var blasterBest by int("blasterBest", 0, 0..999999)
    var flightBest by int("flightBest", 0, 0..999999)
    var archeryBest by int("archeryBest", 0, 0..999999)

    private fun string(key: String, default: String) = object : ReadWriteProperty<Prefs, String> {
        override fun getValue(thisRef: Prefs, property: KProperty<*>) = store.getString(key, default) ?: default
        override fun setValue(thisRef: Prefs, property: KProperty<*>, value: String) = store.edit().putString(key, value).apply()
    }

    private fun bool(key: String, default: Boolean) = object : ReadWriteProperty<Prefs, Boolean> {
        override fun getValue(thisRef: Prefs, property: KProperty<*>) = store.getBoolean(key, default)
        override fun setValue(thisRef: Prefs, property: KProperty<*>, value: Boolean) = store.edit().putBoolean(key, value).apply()
    }

    private fun int(key: String, default: Int, range: IntRange) = object : ReadWriteProperty<Prefs, Int> {
        override fun getValue(thisRef: Prefs, property: KProperty<*>) = store.getInt(key, default).coerceIn(range)
        override fun setValue(thisRef: Prefs, property: KProperty<*>, value: Int) = store.edit().putInt(key, value.coerceIn(range)).apply()
    }
}
