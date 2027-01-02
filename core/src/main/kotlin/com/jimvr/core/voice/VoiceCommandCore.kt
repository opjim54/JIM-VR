package com.jimvr.core.voice

sealed class VoiceIntent {
    data object OpenHome : VoiceIntent()
    data object OpenPlaces : VoiceIntent()
    data object OpenCinema : VoiceIntent()
    data object OpenArcade : VoiceIntent()
    data object OpenApps : VoiceIntent()
    data object OpenWindows : VoiceIntent()
    data object OpenPhoneLink : VoiceIntent()
    data object OpenRecording : VoiceIntent()
    data object OpenCalibration : VoiceIntent()
    data object OpenManual : VoiceIntent()
    data object OpenSettings : VoiceIntent()
    data object LaunchVrMode : VoiceIntent()
    data object RecenterHead : VoiceIntent()
    data object SwitchLanguage : VoiceIntent()
    data class SelectPlace(val placeId: String) : VoiceIntent()
    data class LaunchGame(val gameId: String) : VoiceIntent()
    data class Unknown(val rawText: String) : VoiceIntent()
}

/**
 * Offline bilingual Voice Command parser supporting English, বাংলা, and Banglish.
 */
object BilingualVoiceParser {
    fun parse(raw: String): VoiceIntent {
        val q = raw.trim().lowercase()
        if (q.isEmpty()) return VoiceIntent.Unknown(raw)

        // Direct Place intents
        val placeKeywords = listOf(
            "tropical_beach" to listOf("tropical beach", "beach", "somudro", "সমুদ্র", "সৈকত"),
            "sunset_beach" to listOf("sunset", "shondha", "সূর্যাস্ত"),
            "mountain_valley" to listOf("mountain", "pahar", "পাহাড়"),
            "snow_forest" to listOf("snow", "borof", "তুষার", "বরফ"),
            "lakeside_cabin" to listOf("lake", "cabin", "হ্রদ"),
            "waterfall" to listOf("waterfall", "jhorna", "জলপ্রপাত", "ঝরনা"),
            "japanese_garden" to listOf("garden", "bagan", "উদ্যান", "বাগান"),
            "desert_oasis" to listOf("desert", "morubhumi", "মরুভূমি"),
            "underwater_world" to listOf("underwater", "ocean floor", "সমুদ্রতল"),
            "luxury_cinema" to listOf("theater", "theatre", "hall", "সিনেমা হল"),
            "private_lounge" to listOf("lounge", "fireplace", "লাউঞ্জ"),
            "rainy_night_room" to listOf("rainy", "brishti", "বৃষ্টি", "বর্ষা"),
            "thunderstorm" to listOf("thunder", "storm", "ঝড়", "বজ্র"),
            "night_sky" to listOf("night sky", "stars", "তারা", "রাতের আকাশ"),
            "aurora_borealis" to listOf("aurora", "northern lights", "অরোরা"),
            "cyberpunk_city" to listOf("cyberpunk", "সাইবারপাঙ্ক"),
            "space_station" to listOf("space station", "orbit", "মহাকাশ স্টেশন"),
            "deep_space" to listOf("deep space", "nebula", "গভীর মহাকাশ"),
            "neon_universe" to listOf("neon", "নিয়ন")
        )
        for ((id, kws) in placeKeywords) {
            if (kws.any { q.contains(it) }) return VoiceIntent.SelectPlace(id)
        }

        // Direct Game intents
        if (q.contains("kopa") || q.contains("কোপা") || q.contains("katana")) return VoiceIntent.LaunchGame("kopa_katana")
        if (q.contains("chess") || q.contains("দাবা") || q.contains("daba")) return VoiceIntent.LaunchGame("spatial_chess")
        if (q.contains("bowling") || q.contains("বোলিং")) return VoiceIntent.LaunchGame("bowling_strike")
        if (q.contains("archery") || q.contains("তীর")) return VoiceIntent.LaunchGame("archery_wind")
        if (q.contains("golf") || q.contains("গলফ")) return VoiceIntent.LaunchGame("mini_golf")
        if (q.contains("rhythm") || q.contains("রিদম")) return VoiceIntent.LaunchGame("rhythm_prism")
        if (q.contains("draw") || q.contains("আঁকা") || q.contains("aka")) return VoiceIntent.LaunchGame("air_draw_studio")

        // System / Navigation intents
        return when {
            q.contains("recenter") || q.contains("center") || q.contains("সেন্টার") -> VoiceIntent.RecenterHead
            q.contains("bangla") || q.contains("english") || q.contains("language") || q.contains("বাংলা") || q.contains("ভাষা") -> VoiceIntent.SwitchLanguage
            q.contains("manual") || q.contains("help") || q.contains("guide") || q.contains("ম্যানুয়াল") || q.contains("সাহায্য") -> VoiceIntent.OpenManual
            q.contains("enter vr") || q.contains("start vr") || q.contains("sbs") || q.contains("ভিআর চালু") -> VoiceIntent.LaunchVrMode
            q.contains("cinema") || q.contains("movie") || q.contains("সিনেমা") -> VoiceIntent.OpenCinema
            q.contains("place") || q.contains("environment") || q.contains("jayga") || q.contains("পরিবেশ") || q.contains("জায়গা") -> VoiceIntent.OpenPlaces
            q.contains("game") || q.contains("arcade") || q.contains("খেলা") || q.contains("গেম") -> VoiceIntent.OpenArcade
            q.contains("phone link") || q.contains("mirror") || q.contains("ফোন লিংক") -> VoiceIntent.OpenPhoneLink
            q.contains("record") || q.contains("রেকর্ড") -> VoiceIntent.OpenRecording
            q.contains("calibrat") || q.contains("lens") || q.contains("লেন্স") || q.contains("ক্যালিব্রেট") -> VoiceIntent.OpenCalibration
            q.contains("window") || q.contains("জানালা") -> VoiceIntent.OpenWindows
            q.contains("app") || q.contains("অ্যাপ") -> VoiceIntent.OpenApps
            q.contains("setting") || q.contains("সেটিং") -> VoiceIntent.OpenSettings
            q.contains("home") || q.contains("হোম") -> VoiceIntent.OpenHome
            else -> VoiceIntent.Unknown(raw)
        }
    }
}
