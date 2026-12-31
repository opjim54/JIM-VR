package com.example.core

import androidx.compose.runtime.Immutable

/**
 * RealityLenses catalog — 46 calibrated mobile VR headset optical profiles
 * (Cardboard, Daydream, Gear VR, VR Box, Shinecon, BOBOVR, Destek, Xiaomi, Zeiss, etc.).
 */
object ViewerCatalog {
    enum class ButtonType(val labelEn: String, val labelBn: String) {
        TOUCH("Capacitive touch lever", "টাচ লিভার বাটন"),
        MAGNET("Magnet ring (use hands/gaze)", "ম্যাগনেট (হাত/গেজ ব্যবহার করুন)"),
        REMOTE("Bluetooth remote", "ব্লুটুথ রিমোট"),
        CONTROLLER("Motion controller", "মোশন কন্ট্রোলার"),
        TOUCHPAD("Side touchpad", "সাইড টাচপ্যাড"),
        NONE("No button (use hands/gaze)", "বাটন নেই (হাত/গেজ)"),
    }

    @Immutable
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
        val buttonType: ButtonType,
        val adjustableIpd: Boolean,
        val officialProfile: Boolean = false,
    ) {
        val title: String get() = "$brand $name"
        val recommendedFovScale: Float get() = (fovDeg / 95f).coerceIn(0.84f, 1.16f)
        val recommendedBarrel: Float get() = (k1 * 0.72f).coerceIn(0.08f, 0.38f)
        val recommendedIpd: Float get() = lensSeparationMm.coerceIn(54f, 74f)
    }

    private fun v(
        id: String,
        brand: String,
        name: String,
        year: Int,
        fov: Float,
        sep: Float,
        k1: Float,
        k2: Float,
        button: ButtonType,
        adj: Boolean,
        s2l: Float = 42f,
        official: Boolean = false,
    ) = ViewerProfile(id, brand, name, year, fov, sep, k1, k2, s2l, button, adj, official)

    val all: List<ViewerProfile> = listOf(
        // Google
        v("cardboard-v1", "Google", "Cardboard v1", 2014, 80f, 60f, 0.441f, 0.156f, ButtonType.MAGNET, false, 42f, true),
        v("cardboard-v2", "Google", "Cardboard v2", 2015, 100f, 64f, 0.34f, 0.55f, ButtonType.TOUCH, false, 39f, true),
        v("daydream-2016", "Google", "Daydream View (2016)", 2016, 90f, 62f, 0.385f, 0.593f, ButtonType.CONTROLLER, false, 39f),
        v("daydream-2017", "Google", "Daydream View (2017)", 2017, 100f, 62f, 0.385f, 0.593f, ButtonType.CONTROLLER, false, 39f),
        v("cardboard-generic", "Generic", "Cardboard Viewer", 2015, 90f, 62f, 0.34f, 0.55f, ButtonType.TOUCH, false, 39f),
        // Samsung
        v("gearvr-2015", "Samsung", "Gear VR (SM-R322)", 2015, 96f, 62f, 0.28f, 0.22f, ButtonType.TOUCHPAD, false, 39f),
        v("gearvr-2016", "Samsung", "Gear VR (SM-R323)", 2016, 101f, 62f, 0.28f, 0.22f, ButtonType.TOUCHPAD, false, 39f),
        v("gearvr-2017", "Samsung", "Gear VR (SM-R324/R325)", 2017, 101f, 62f, 0.28f, 0.22f, ButtonType.CONTROLLER, false, 39f),
        // VR Box
        v("vrbox-1", "VR Box", "VR Box 1.0", 2015, 85f, 60f, 0.22f, 0.24f, ButtonType.TOUCH, true),
        v("vrbox-2", "VR Box", "VR Box 2.0", 2016, 90f, 62f, 0.24f, 0.26f, ButtonType.TOUCH, true),
        v("vrbox-3", "VR Box", "VR Box 3.0", 2017, 95f, 62f, 0.25f, 0.27f, ButtonType.REMOTE, true),
        v("vrbox-remote", "VR Box", "VR Box Remote", 2016, 90f, 62f, 0.24f, 0.26f, ButtonType.REMOTE, true),
        // VR Shinecon
        v("shinecon-g01", "Shinecon", "SC-G01", 2016, 85f, 61f, 0.23f, 0.22f, ButtonType.NONE, true),
        v("shinecon-g02", "Shinecon", "SC-G02", 2016, 88f, 62f, 0.24f, 0.22f, ButtonType.NONE, true),
        v("shinecon-g02ed", "Shinecon", "SC-G02ED", 2017, 88f, 62f, 0.24f, 0.22f, ButtonType.NONE, true),
        v("shinecon-g03", "Shinecon", "SC-G03", 2017, 90f, 62f, 0.25f, 0.23f, ButtonType.TOUCH, true),
        v("shinecon-g04", "Shinecon", "SC-G04", 2017, 95f, 62f, 0.26f, 0.24f, ButtonType.NONE, true),
        v("shinecon-g04a", "Shinecon", "SC-G04A", 2018, 95f, 62f, 0.26f, 0.24f, ButtonType.TOUCH, true),
        v("shinecon-g04bs", "Shinecon", "SC-G04BS", 2018, 95f, 62f, 0.26f, 0.24f, ButtonType.TOUCH, true),
        v("shinecon-g04e", "Shinecon", "SC-G04E", 2018, 95f, 62f, 0.26f, 0.24f, ButtonType.TOUCH, true),
        v("shinecon-g05", "Shinecon", "SC-G05", 2018, 100f, 63f, 0.28f, 0.26f, ButtonType.TOUCH, true),
        v("shinecon-g05a", "Shinecon", "SC-G05A", 2018, 100f, 63f, 0.28f, 0.26f, ButtonType.TOUCH, true),
        v("shinecon-g06", "Shinecon", "SC-G06", 2018, 100f, 63f, 0.28f, 0.26f, ButtonType.TOUCH, true),
        v("shinecon-g06a", "Shinecon", "SC-G06A", 2019, 100f, 63f, 0.28f, 0.26f, ButtonType.TOUCH, true),
        v("shinecon-g06b", "Shinecon", "SC-G06B", 2019, 100f, 63f, 0.28f, 0.26f, ButtonType.TOUCH, true),
        v("shinecon-g06e", "Shinecon", "SC-G06E", 2019, 100f, 63f, 0.28f, 0.26f, ButtonType.TOUCH, true),
        v("shinecon-g07e", "Shinecon", "SC-G07E", 2019, 105f, 63f, 0.30f, 0.28f, ButtonType.TOUCH, true),
        v("shinecon-g10", "Shinecon", "SC-G10", 2020, 105f, 63f, 0.30f, 0.28f, ButtonType.TOUCH, true),
        v("shinecon-g13", "Shinecon", "SC-G13", 2020, 108f, 63f, 0.31f, 0.29f, ButtonType.TOUCH, true),
        v("shinecon-g15", "Shinecon", "SC-G15", 2021, 110f, 63f, 0.32f, 0.30f, ButtonType.TOUCH, true),
        // BOBOVR
        v("bobovr-z4", "BOBOVR", "Z4", 2016, 110f, 63f, 0.32f, 0.30f, ButtonType.TOUCH, true),
        v("bobovr-z5", "BOBOVR", "Z5", 2017, 110f, 63f, 0.33f, 0.31f, ButtonType.REMOTE, true),
        v("bobovr-z6", "BOBOVR", "Z6", 2018, 110f, 63f, 0.33f, 0.31f, ButtonType.TOUCH, true),
        // Other Brands
        v("zeiss-vrone", "Zeiss", "VR One Plus", 2016, 100f, 62f, 0.30f, 0.20f, ButtonType.NONE, false),
        v("merge-vr", "Merge", "Merge VR", 2016, 90f, 62f, 0.30f, 0.22f, ButtonType.TOUCH, true),
        v("homido-v2", "Homido", "Homido V2", 2016, 100f, 62f, 0.30f, 0.24f, ButtonType.NONE, true),
        v("viewmaster", "Mattel", "View-Master VR", 2015, 90f, 62f, 0.40f, 0.20f, ButtonType.TOUCH, false),
        v("mi-vr-play", "Xiaomi", "Mi VR Play", 2016, 93f, 62f, 0.27f, 0.24f, ButtonType.TOUCH, false),
        v("mi-vr-play2", "Xiaomi", "Mi VR Play 2", 2017, 93f, 62f, 0.27f, 0.24f, ButtonType.TOUCH, false),
        v("mojing-3plus", "Baofeng", "Mojing III Plus", 2015, 96f, 62f, 0.30f, 0.24f, ButtonType.NONE, true),
        v("destek-v4", "Destek", "V4", 2018, 103f, 63f, 0.30f, 0.28f, ButtonType.TOUCH, true),
        v("destek-v5", "Destek", "V5", 2019, 110f, 63f, 0.32f, 0.30f, ButtonType.TOUCH, true),
        v("utopia-360", "Utopia", "Utopia 360", 2017, 100f, 62f, 0.30f, 0.26f, ButtonType.REMOTE, true),
        v("fiit-2n", "Fiit VR", "2N", 2018, 95f, 62f, 0.27f, 0.25f, ButtonType.TOUCH, true),
        v("irusu-monster", "Irusu", "Monster", 2019, 105f, 63f, 0.30f, 0.28f, ButtonType.TOUCH, true),
        v("dscvr", "I Am Cardboard", "DSCVR", 2016, 90f, 62f, 0.34f, 0.50f, ButtonType.TOUCH, false, 39f),
    )

    val brands: List<String> = all.map { it.brand }.distinct()

    fun byId(id: String): ViewerProfile = all.firstOrNull { it.id == id } ?: all.first { it.id == "vrbox-1" }

    fun search(query: String, brand: String? = null): List<ViewerProfile> {
        val q = query.trim().lowercase()
        return all.filter {
            (brand == null || it.brand == brand) &&
                (q.isEmpty() || "${it.brand} ${it.name} ${it.year}".lowercase().contains(q))
        }
    }
}
