package com.jimvr.core.optics

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.tan

@Serializable
enum class ViewerButtonType {
    NONE, MAGNET, TOUCH_CAPACITIVE, BLUETOOTH_REMOTE
}

@Serializable
data class ViewerProfile(
    val id: String,
    val brand: String,
    val name: String,
    val year: Int,
    val fovDeg: Float,
    val lensSeparationMm: Float,
    val k1: Float,
    val k2: Float,
    val screenToLensMm: Float,
    val buttonType: ViewerButtonType = ViewerButtonType.NONE,
    val adjustableIpd: Boolean = true,
    val officialSpec: Boolean = false
)

/**
 * Physical optical distortion and stereoscopic projection solver.
 * Uses full Brown-Conrady radial distortion (k1, k2) plus per-channel chromatic aberration
 * and DPI-calibrated physical lens center offsets.
 */
object OpticalSolver {
    data class EyeOpticalParams(
        val uvCenterX: Float,
        val uvCenterY: Float,
        val k1: Float,
        val k2: Float,
        val chromaShift: Float,
        val tanHalfFovX: Float,
        val tanHalfFovY: Float
    )

    fun distortRadius(r: Float, k1: Float, k2: Float): Float {
        val r2 = r * r
        return r * (1f + k1 * r2 + k2 * r2 * r2)
    }

    /**
     * Computes left (isRight = false) or right (isRight = true) eye parameters in half-viewport UV space.
     */
    fun computeEyeParams(
        profile: ViewerProfile,
        screenWidthPx: Int,
        screenHeightPx: Int,
        xdpi: Float,
        ipdOverrideMm: Float = profile.lensSeparationMm,
        fovScale: Float = 1.0f,
        distortionScale: Float = 1.0f,
        chromaticCorrection: Float = 0.006f,
        eyeAlignOffsetX: Float = 0f,
        eyeAlignOffsetY: Float = 0f
    ): EyeOpticalParams {
        val safeXdpi = xdpi.coerceIn(120f, 900f)
        val eyeWidthPx = (screenWidthPx / 2f).coerceAtLeast(1f)
        val eyeHeightPx = screenHeightPx.coerceAtLeast(1).toFloat()
        val eyeWidthMm = (eyeWidthPx / safeXdpi) * 25.4f

        // Physical center of screen sits at inner edge of each half-viewport; lens lies at ipd/2 from center
        val halfIpdMm = ipdOverrideMm.coerceIn(50f, 76f) * 0.5f
        val normalizedFromInnerEdge = (halfIpdMm / eyeWidthMm.coerceAtLeast(25f)).coerceIn(0.28f, 0.72f)
        // Left eye inner edge is x=1.0 -> lens at 1 - frac; Right eye inner edge is x=0.0 -> lens at frac
        val baseCenterX = if (eyeAlignOffsetX == 0f) normalizedFromInnerEdge else normalizedFromInnerEdge
        val halfFovRad = Math.toRadians(((profile.fovDeg * fovScale).coerceIn(55f, 120f) * 0.5).toDouble()).toFloat()
        val aspect = (eyeWidthPx / eyeHeightPx).coerceIn(0.5f, 2.0f)
        val tanY = tan(halfFovRad)
        val tanX = tanY * aspect

        return EyeOpticalParams(
            uvCenterX = (baseCenterX + eyeAlignOffsetX).coerceIn(0.32f, 0.68f),
            uvCenterY = (0.5f + eyeAlignOffsetY).coerceIn(0.35f, 0.65f),
            k1 = (profile.k1 * distortionScale).coerceIn(0f, 0.85f),
            k2 = (profile.k2 * distortionScale).coerceIn(0f, 0.65f),
            chromaShift = chromaticCorrection.coerceIn(0f, 0.025f),
            tanHalfFovX = tanX,
            tanHalfFovY = tanY
        )
    }

    fun leftCenterX(params: EyeOpticalParams): Float = (1f - params.uvCenterX).coerceIn(0.32f, 0.68f)
    fun rightCenterX(params: EyeOpticalParams): Float = params.uvCenterX.coerceIn(0.32f, 0.68f)

    /** Smoothly compresses distorted coordinates near corners to prevent harsh black corner artifacts. */
    fun softCornerCompress(coord: Float, knee: Float = 0.85f): Float {
        val a = abs(coord)
        if (a <= knee) return coord
        val excess = a - knee
        val compressed = knee + (1f - knee) * (1f - kotlin.math.exp(-excess / (1f - knee)))
        return if (coord >= 0f) compressed else -compressed
    }
}

/**
 * Curated JIM-VR Calibration Center catalog of 46 compatible smartphone VR headsets.
 * Covers Cardboard, VR Box, Shinecon, BOBOVR, Gear VR, Daydream, Zeiss, Xiaomi, Destek, and more.
 */
object ViewerCatalog {
    val all: List<ViewerProfile> = listOf(
        // Google Cardboard & Daydream
        ViewerProfile("cardboard_v2", "Google", "Cardboard v2", 2015, 80f, 64f, 0.34f, 0.55f, 39f, ViewerButtonType.TOUCH_CAPACITIVE, false, true),
        ViewerProfile("cardboard_v1", "Google", "Cardboard v1", 2014, 78f, 60f, 0.44f, 0.18f, 42f, ViewerButtonType.MAGNET, false, true),
        ViewerProfile("daydream_2016", "Google", "Daydream View (2016)", 2016, 90f, 63f, 0.25f, 0.24f, 42f, ViewerButtonType.BLUETOOTH_REMOTE, false, true),
        ViewerProfile("daydream_2017", "Google", "Daydream View (2017)", 2017, 100f, 63f, 0.22f, 0.20f, 40f, ViewerButtonType.BLUETOOTH_REMOTE, false, true),

        // VR Box
        ViewerProfile("vrbox_2", "VR Box", "VR Box 2.0", 2016, 85f, 64f, 0.28f, 0.22f, 52f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("vrbox_1", "VR Box", "VR Box 1.0", 2015, 80f, 63f, 0.32f, 0.24f, 54f, ViewerButtonType.NONE, true, false),
        ViewerProfile("vrbox_3", "VR Box", "VR Box 3.0 Pro", 2018, 92f, 64f, 0.24f, 0.18f, 48f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),

        // VR Shinecon (Comprehensive Series)
        ViewerProfile("shinecon_g10", "Shinecon", "VR Shinecon G10", 2021, 95f, 64f, 0.22f, 0.18f, 45f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_g07e", "Shinecon", "VR Shinecon G07E", 2019, 102f, 64f, 0.20f, 0.16f, 42f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_g04e", "Shinecon", "VR Shinecon G04E", 2018, 98f, 63f, 0.22f, 0.17f, 44f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_g06", "Shinecon", "VR Shinecon G06", 2019, 96f, 63f, 0.23f, 0.17f, 44f, ViewerButtonType.NONE, true, false),
        ViewerProfile("shinecon_g06e", "Shinecon", "VR Shinecon G06E", 2020, 100f, 64f, 0.21f, 0.16f, 43f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_g04bs", "Shinecon", "VR Shinecon G04BS", 2020, 100f, 64f, 0.21f, 0.16f, 43f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_g02ed", "Shinecon", "VR Shinecon G02ED", 2017, 94f, 63f, 0.25f, 0.19f, 46f, ViewerButtonType.NONE, true, false),
        ViewerProfile("shinecon_g05a", "Shinecon", "VR Shinecon G05A", 2018, 90f, 63f, 0.26f, 0.20f, 48f, ViewerButtonType.NONE, true, false),
        ViewerProfile("shinecon_g12", "Shinecon", "VR Shinecon G12", 2022, 100f, 64f, 0.20f, 0.15f, 42f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_g13", "Shinecon", "VR Shinecon G13", 2023, 105f, 64f, 0.19f, 0.15f, 41f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_g15", "Shinecon", "VR Shinecon G15", 2024, 108f, 64f, 0.18f, 0.14f, 40f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_sc_g01", "Shinecon", "VR Shinecon SC-G01", 2016, 88f, 63f, 0.27f, 0.21f, 49f, ViewerButtonType.NONE, true, false),
        ViewerProfile("shinecon_sc_g03", "Shinecon", "VR Shinecon SC-G03", 2017, 92f, 63f, 0.25f, 0.18f, 46f, ViewerButtonType.NONE, true, false),
        ViewerProfile("shinecon_sc_g08", "Shinecon", "VR Shinecon SC-G08", 2020, 96f, 64f, 0.22f, 0.17f, 45f, ViewerButtonType.NONE, true, false),
        ViewerProfile("shinecon_sc_g09", "Shinecon", "VR Shinecon SC-G09", 2021, 98f, 64f, 0.21f, 0.16f, 44f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_sc_g11", "Shinecon", "VR Shinecon SC-G11", 2022, 102f, 64f, 0.20f, 0.15f, 42f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_6", "Shinecon", "VR Shinecon 6.0", 2018, 100f, 64f, 0.22f, 0.17f, 43f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("shinecon_3", "Shinecon", "VR Shinecon 3.0", 2016, 88f, 63f, 0.27f, 0.21f, 49f, ViewerButtonType.NONE, true, false),

        // BOBOVR
        ViewerProfile("bobovr_z4", "BOBOVR", "BOBOVR Z4", 2016, 110f, 64f, 0.19f, 0.16f, 38f, ViewerButtonType.TOUCH_CAPACITIVE, true, true),
        ViewerProfile("bobovr_z4_mini", "BOBOVR", "BOBOVR Z4 Mini", 2016, 108f, 64f, 0.20f, 0.16f, 39f, ViewerButtonType.TOUCH_CAPACITIVE, true, true),
        ViewerProfile("bobovr_z5", "BOBOVR", "BOBOVR Z5", 2017, 112f, 64f, 0.18f, 0.15f, 38f, ViewerButtonType.BLUETOOTH_REMOTE, true, true),
        ViewerProfile("bobovr_z6", "BOBOVR", "BOBOVR Z6", 2019, 110f, 64f, 0.19f, 0.15f, 39f, ViewerButtonType.TOUCH_CAPACITIVE, true, true),

        // Samsung Gear VR
        ViewerProfile("gearvr_2015", "Samsung", "Gear VR (SM-R322)", 2015, 96f, 62f, 0.24f, 0.20f, 39f, ViewerButtonType.TOUCH_CAPACITIVE, false, true),
        ViewerProfile("gearvr_2016", "Samsung", "Gear VR (SM-R323)", 2016, 101f, 62f, 0.22f, 0.18f, 38f, ViewerButtonType.TOUCH_CAPACITIVE, false, true),
        ViewerProfile("gearvr_2017", "Samsung", "Gear VR (SM-R325)", 2017, 101f, 62f, 0.22f, 0.18f, 38f, ViewerButtonType.BLUETOOTH_REMOTE, false, true),

        // Zeiss, Homido, Merge, Destek, Xiaomi & Others
        ViewerProfile("zeiss_vr_one", "Zeiss", "VR ONE Plus", 2016, 100f, 63f, 0.20f, 0.14f, 40f, ViewerButtonType.NONE, false, true),
        ViewerProfile("homido_v2", "Homido", "Homido V2", 2016, 100f, 63f, 0.23f, 0.18f, 41f, ViewerButtonType.TOUCH_CAPACITIVE, true, true),
        ViewerProfile("homido_prime", "Homido", "Homido Prime", 2018, 106f, 64f, 0.20f, 0.16f, 39f, ViewerButtonType.TOUCH_CAPACITIVE, true, true),
        ViewerProfile("merge_vr", "Merge", "Merge VR Goggles", 2016, 96f, 64f, 0.25f, 0.19f, 42f, ViewerButtonType.TOUCH_CAPACITIVE, true, true),
        ViewerProfile("destek_v4", "Destek", "Destek V4", 2017, 103f, 64f, 0.21f, 0.16f, 41f, ViewerButtonType.TOUCH_CAPACITIVE, true, false),
        ViewerProfile("destek_v5", "Destek", "Destek V5", 2019, 110f, 64f, 0.19f, 0.15f, 39f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("xiaomi_vr_play2", "Xiaomi", "Mi VR Play 2", 2017, 93f, 63f, 0.25f, 0.19f, 44f, ViewerButtonType.NONE, false, false),
        ViewerProfile("baofeng_mojing_s1", "Baofeng", "Mojing S1", 2017, 110f, 63f, 0.19f, 0.16f, 38f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("fiit_vr_2s", "Fiit", "Fiit VR 2S", 2016, 102f, 64f, 0.22f, 0.17f, 41f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("irusu_monster", "Irusu", "Monster VR", 2020, 100f, 64f, 0.22f, 0.17f, 42f, ViewerButtonType.TOUCH_CAPACITIVE, true, false),
        ViewerProfile("utopia_360", "Utopia", "Utopia 360", 2016, 92f, 63f, 0.26f, 0.20f, 46f, ViewerButtonType.BLUETOOTH_REMOTE, true, false),
        ViewerProfile("mattel_viewmaster", "Mattel", "View-Master VR", 2015, 82f, 62f, 0.34f, 0.24f, 43f, ViewerButtonType.TOUCH_CAPACITIVE, false, true),
        ViewerProfile("dscvr_iamcardboard", "I Am Cardboard", "DSCVR", 2016, 86f, 63f, 0.31f, 0.22f, 41f, ViewerButtonType.TOUCH_CAPACITIVE, false, true),
        ViewerProfile("generic_open_visor", "Universal", "Open-Camera Phone Visor", 2025, 96f, 63f, 0.22f, 0.16f, 42f, ViewerButtonType.NONE, true, false)
    )

    val defaultProfile: ViewerProfile = all.first { it.id == "shinecon_g10" }

    fun findById(id: String): ViewerProfile = all.firstOrNull { it.id == id } ?: defaultProfile
}
