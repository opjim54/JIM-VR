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
    /** Live 360° phone gyro/sensor motion tracking enabled in BOTH Single Screen & Stereo VR! */
    var motionLook by bool("motionLook", true)
    var perfHud by bool("perfHud", true)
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
    var notesText by string("notesText", "Welcome to JIM-VR Spatial Notes!\nMove your phone 360° to look around 31 4K worlds, IMAX Cinema with live audience, VR Horror, Roller Coaster, Bowling 3D & Kopa Katana!")
    var kopaBest by int("kopaBest", 0, 0..999999)
    var bowlingBest by int("bowlingBest", 0, 0..999999)
    var coasterBest by int("coasterBest", 0, 0..999999)
    var blasterBest by int("blasterBest", 0, 0..999999)
    var flightBest by int("flightBest", 0, 0..999999)
    var archeryBest by int("archeryBest", 0, 0..999999)

    // --- v5.0.0 Display & Adaptive Performance Profiles ---
    /** 0=Low, 1=Medium, 2=High, 3=Ultra */
    var qualityTier by int("qualityTier", 1, 0..3)
    /** 0=Battery Saver, 1=Balanced, 2=Performance, 3=High Quality */
    var perfProfile by int("perfProfile", 1, 0..3)
    /** CAS-style adaptive sharpening strength (0..100%). */
    var sharpness by int("sharpness", 45, 0..100)
    /** Global display/video brightness multiplier (50..150%). */
    var brightness by int("brightness", 100, 50..150)

    // --- v5.0.0 360° / 180° Video & Stereo Settings ---
    /** 0=Mono, 1=Side-by-Side (SBS), 2=Top-Bottom (TB) */
    var videoStereoMode by int("videoStereoMode", 0, 0..2)
    /** 0=Flat Cinema Screen, 1=360° Equirectangular Sphere, 2=180° VR180 Dome */
    var videoProjMode by int("videoProjMode", 0, 0..2)
    /** Video sphere/screen zoom percentage (70..160%). */
    var videoZoom by int("videoZoom", 100, 70..160)
    /** Playback speed percentage (50..200 -> 0.5x..2.0x). */
    var videoSpeed by int("videoSpeed", 100, 50..200)

    // --- v5.0.0 Configurable Hand Tracking & Gesture Controls ---
    var handLeft by bool("handLeft", true)
    var handRight by bool("handRight", true)
    var handSize by int("handSize", 100, 70..140)
    var handSensitivity by int("handSensitivity", 100, 50..150)
    var handGestures by bool("handGestures", true)
    var handFrontCamera by bool("handFrontCamera", false)

    // --- v5.0.0 Roller Coaster VR (8 Worlds & Comfort) ---
    /** 0..7 index into CoasterWorld.entries */
    var coasterWorld by int("coasterWorld", 0, 0..7)
    var coasterComfortVignette by bool("coasterComfortVignette", true)
    var coasterSpeedScale by int("coasterSpeedScale", 100, 60..140)

    // --- v5.0.0 VR Browser & WebXR Settings ---
    var browserJsEnabled by bool("browserJsEnabled", true)
    var browserHomeUrl by string("browserHomeUrl", "https://immersive-web.github.io/webxr-samples/")
    var browserBookmarks by string("browserBookmarks", "")
    var browserHistory by string("browserHistory", "")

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
