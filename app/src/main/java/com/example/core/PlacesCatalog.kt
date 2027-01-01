package com.example.core

import androidx.compose.runtime.Immutable

@Immutable
data class PlaceInfo(
    val env: VrEnvironment,
    val titleEn: String,
    val titleBn: String,
    val subtitleEn: String,
    val subtitleBn: String,
    val category: PlaceCategory,
    val ambientProfile: AmbientSoundProfile,
    val accentHex: Long,
    val secondaryHex: Long,
    val featuresEn: String,
    val featuresBn: String,
    val defaultLighting: PlaceLightingMode = PlaceLightingMode.DAY,
) {
    fun title(lang: AppLanguage) = if (lang == AppLanguage.BN) titleBn else titleEn
    fun subtitle(lang: AppLanguage) = if (lang == AppLanguage.BN) subtitleBn else subtitleEn
    fun features(lang: AppLanguage) = if (lang == AppLanguage.BN) featuresBn else featuresEn
}

/**
 * Full 20 curated, real-time animated Virtual Places in JIM-VR.
 * Every place pairs procedural/AGSL animation with matched spatial ambient audio.
 */
object PlacesCatalog {
    val all: List<PlaceInfo> = listOf(
        PlaceInfo(
            VrEnvironment.CINEMA, "Premium Cinema Hall", "প্রিমিয়াম সিনেমা হল",
            "Dark luxury curved theater with aisle glow", "অন্ধকার লাক্সারি কার্ভড থিয়েটার ও ফ্লোর লাইটিং",
            PlaceCategory.CINEMA, AmbientSoundProfile.THEATER_AMBIENCE, 0xFFFF6178, 0xFF22E5FF,
            "Curved screen • Aisle LEDs • Volumetric beam", "কার্ভড স্ক্রিন • ফ্লোর LED • প্রজেক্টর আলো",
            PlaceLightingMode.NIGHT,
        ),
        PlaceInfo(
            VrEnvironment.TROPICAL_BEACH, "Tropical Sea Beach", "ট্রপিক্যাল সি বিচ",
            "Animated waves, foam shoreline, palms & birds", "চলমান ঢেউ, ফেনা, পাম গাছ ও উড়ন্ত পাখি",
            PlaceCategory.NATURE, AmbientSoundProfile.OCEAN_WAVES, 0xFF22E5FF, 0xFF34F5A4,
            "Ocean waves • Shoreline foam • Swaying palms • Clouds", "সাগরের ঢেউ • ফেনা • দুলতে থাকা পাম • মেঘ",
            PlaceLightingMode.DAY,
        ),
        PlaceInfo(
            VrEnvironment.SUNSET_BEACH, "Sunset Beach", "সূর্যাস্তের সৈকত",
            "Golden horizon reflection over calm ocean surf", "সোনালি সূর্যাস্ত ও শান্ত সমুদ্রের প্রতিফলন",
            PlaceCategory.NATURE, AmbientSoundProfile.OCEAN_WAVES, 0xFFFF9E44, 0xFFFF5F7E,
            "Sun water path • Moving clouds • Birds • Surf foam", "জলে সূর্যের পথ • মেঘ • পাখি • ঢেউ",
            PlaceLightingMode.SUNSET,
        ),
        PlaceInfo(
            VrEnvironment.MOUNTAIN_VALLEY, "Mountain Valley", "পাহাড়ি উপত্যকা",
            "Layered misty peaks, drifting fog & alpine breeze", "কুয়াশাচ্ছন্ন পাহাড় ও শান্ত বাতাস",
            PlaceCategory.NATURE, AmbientSoundProfile.FOREST_BIRDS, 0xFF5FB4FF, 0xFF34F5A4,
            "Drifting valley mist • Soaring eagles • Sunbeams", "কুয়াশা • পাখি • সূর্যের রশ্মি",
            PlaceLightingMode.DAY,
        ),
        PlaceInfo(
            VrEnvironment.SNOWY_FOREST, "Snowy Forest", "বরফের বন",
            "Winter pine canopy, wind-swept snow & fog", "বরফে ঢাকা পাইন বন ও ঝরতে থাকা তুষার",
            PlaceCategory.NATURE, AmbientSoundProfile.SNOW_WIND, 0xFFB8E8FF, 0xFF7FA6E8,
            "Falling snow • Wind sway • Winter mist • Pine layers", "তুষারপাত • বাতাস • শীতল কুয়াশা",
            PlaceLightingMode.DAY,
        ),
        PlaceInfo(
            VrEnvironment.RAINY_ROOM, "Rainy Luxury Room", "বৃষ্টির লাক্সারি রুম",
            "Raindrops on glass, lightning & warm hearth", "জানালার কাঁচে বৃষ্টি, বজ্রপাত ও ফায়ারপ্লেস",
            PlaceCategory.COZY, AmbientSoundProfile.RAIN_THUNDER, 0xFF64B5F6, 0xFFFFB74D,
            "Glass droplets • Slanted rain • Lightning • Fireplace", "বৃষ্টির ফোঁটা • বিদ্যুৎ চমক • আগুন",
            PlaceLightingMode.NIGHT,
        ),
        PlaceInfo(
            VrEnvironment.SPACE_STATION, "Space Station Deck", "স্পেস স্টেশন ডেক",
            "Observation window over rotating Earth & stars", "জানালা দিয়ে ঘূর্ণায়মান পৃথিবী ও তারা",
            PlaceCategory.COSMIC, AmbientSoundProfile.SPACE_DRONE, 0xFF22E5FF, 0xFF9172FF,
            "Rotating Earth • Nebula • Twinkling stars • Zero-G motes", "পৃথিবী • নেবুলা • তারা • কণা",
            PlaceLightingMode.NIGHT,
        ),
        PlaceInfo(
            VrEnvironment.UNDERWATER_WORLD, "Underwater World", "সমুদ্রতলের জগৎ",
            "Caustic sunbeams, fish schools, kelp & bubbles", "পানির নিচে মাছের ঝাঁক, আলো ও বুদবুদ",
            PlaceCategory.NATURE, AmbientSoundProfile.UNDERWATER, 0xFF00D4FF, 0xFF26F0C0,
            "Caustics • Rising bubbles • Swimming fish • Swaying kelp", "কস্টিক আলো • বুদবুদ • মাছ • শৈবাল",
            PlaceLightingMode.DAY,
        ),
        PlaceInfo(
            VrEnvironment.JAPANESE_GARDEN, "Japanese Garden", "জাপানি বাগান",
            "Koi pond ripples, torii gate & drifting sakura", "তোরি গেট, পুকুরের ঢেউ ও সাকুরা পাপড়ি",
            PlaceCategory.COZY, AmbientSoundProfile.FOREST_BIRDS, 0xFFFF88B8, 0xFFFFBC52,
            "Falling sakura petals • Water ripples • Glowing lanterns", "সাকুরা ফুল • পুকুরের ঢেউ • লণ্ঠন",
            PlaceLightingMode.SUNSET,
        ),
        PlaceInfo(
            VrEnvironment.LUXURY_APARTMENT, "Luxury Modern Apt", "লাক্সারি অ্যাপার্টমেন্ট",
            "Floor-to-ceiling skyline glass & ambient lighting", "আকাশচুম্বী শহরের দৃশ্য ও নরম আলো",
            PlaceCategory.URBAN, AmbientSoundProfile.CITY_HUM, 0xFFFFCA6C, 0xFF7CB7FF,
            "Skyline shimmer • Window reflections • Warm lamps", "শহরের আলো • কাঁচের প্রতিফলন",
            PlaceLightingMode.SUNSET,
        ),
        PlaceInfo(
            VrEnvironment.ROOFTOP_POOL, "Rooftop Infinity Pool", "রুফটপ ইনফিনিটি পুল",
            "Glowing pool ripples overlooking the night skyline", "রাতের শহরের উপরে ঝলমলে ইনফিনিটি পুল",
            PlaceCategory.URBAN, AmbientSoundProfile.OCEAN_WAVES, 0xFF22E5FF, 0xFFFF7EB3,
            "Pool caustics • City bokeh • Underwater LEDs", "পুলের ঢেউ • শহরের বোকেহ আলো",
            PlaceLightingMode.NIGHT,
        ),
        PlaceInfo(
            VrEnvironment.FUTURISTIC_CITY, "Futuristic City", "ভবিষ্যতের শহর",
            "Sci-fi towers, aerial traffic & cyan horizon", "সাই-ফাই টাওয়ার ও উড়ন্ত লাইট ট্র্যাফিক",
            PlaceCategory.URBAN, AmbientSoundProfile.CITY_HUM, 0xFF22E5FF, 0xFF34F5A4,
            "Flying light streams • Holo towers • Beacon pulses", "উড়ন্ত যান • হোলোগ্রাম টাওয়ার",
            PlaceLightingMode.NIGHT,
        ),
        PlaceInfo(
            VrEnvironment.NIGHT_SKY, "Night Sky Observatory", "রাতের আকাশ",
            "Milky Way, twinkling stars & shooting meteors", "ছায়াপথ, ঝিকমিকে তারা ও উল্কাপাত",
            PlaceCategory.COSMIC, AmbientSoundProfile.NIGHT_CRICKETS, 0xFF8EA8FF, 0xFF9172FF,
            "Shooting stars • Constellation glow • Mountain rim", "উল্কা • তারামণ্ডল • পাহাড়ের ছায়া",
            PlaceLightingMode.NIGHT,
        ),
        PlaceInfo(
            VrEnvironment.LAKESIDE_CABIN, "Lakeside Cabin", "লেকের ধারের ক্যাবিন",
            "Timber porch, glowing fireflies & mirror lake", "কাঠের ক্যাবিন, জোনাকি ও শান্ত লেক",
            PlaceCategory.COZY, AmbientSoundProfile.NIGHT_CRICKETS, 0xFFFFB74D, 0xFF34F5A4,
            "Fireflies • Lake mirror • Warm cabin light • Mist", "জোনাকি • লেকের প্রতিফলন • উষ্ণ আলো",
            PlaceLightingMode.SUNSET,
        ),
        PlaceInfo(
            VrEnvironment.DESERT_OASIS, "Desert Oasis", "মরুদ্যান",
            "Golden dunes, shimmering water pool & palms", "সোনালি বালিয়াড়ি, মরুঝিল ও খেজুর গাছ",
            PlaceCategory.NATURE, AmbientSoundProfile.DESERT_WIND, 0xFFFFC14D, 0xFF26C6DA,
            "Drifting sand • Heat shimmer • Oasis ripples • Palms", "উড়ন্ত বালি • মরীচিকা • খেজুর গাছ",
            PlaceLightingMode.SUNSET,
        ),
        PlaceInfo(
            VrEnvironment.TROPICAL_ISLAND, "Tropical Island", "ট্রপিক্যাল দ্বীপ",
            "Turquoise lagoon, swaying trees & circling gulls", "নীল লেগুন, দ্বীপ ও উড়ন্ত গাংচিল",
            PlaceCategory.NATURE, AmbientSoundProfile.OCEAN_WAVES, 0xFF00E5CC, 0xFFFFD54F,
            "Turquoise surf • Circling birds • Drifting cumulus", "নীল ঢেউ • গাংচিল • ভাসমান মেঘ",
            PlaceLightingMode.DAY,
        ),
        PlaceInfo(
            VrEnvironment.WATERFALL, "Waterfall Canyon", "জলপ্রপাত",
            "Multi-ribbon cascade, mist spray & faint rainbow", "বহুধারা জলপ্রপাত, কুয়াশা ও রংধনু",
            PlaceCategory.NATURE, AmbientSoundProfile.WATERFALL, 0xFF4DD0E1, 0xFF66FFA6,
            "Cascading water • Rising mist • Rainbow sheen", "পানির ধারা • কুয়াশা • রংধনু",
            PlaceLightingMode.DAY,
        ),
        PlaceInfo(
            VrEnvironment.CYBERPUNK_CITY, "Neon Cyberpunk City", "নিওন সাইবারপাঙ্ক শহর",
            "Neon rain, glowing signs & wet street reflections", "নিওন বৃষ্টি, সাইনবোর্ড ও ভেজা রাস্তার আলো",
            PlaceCategory.URBAN, AmbientSoundProfile.CYBER_RAIN, 0xFFFF4DA6, 0xFF22E5FF,
            "Neon rain • Holo signs • Flying cars • Puddle glow", "নিওন বৃষ্টি • হোলো সাইন • ফ্লাইং কার",
            PlaceLightingMode.NIGHT,
        ),
        PlaceInfo(
            VrEnvironment.FIREPLACE_LOUNGE, "Fireplace Lounge", "ফায়ারপ্লেস লাউঞ্জ",
            "Crackling roaring flames, embers & warm shadows", "দপ দপ করা আগুন, স্ফুলিঙ্গ ও উষ্ণ লাউঞ্জ",
            PlaceCategory.COZY, AmbientSoundProfile.FIREPLACE_CRACKLE, 0xFFFF7A2F, 0xFFFFD166,
            "Animated flames • Rising embers • Flickering walls", "জ্বলন্ত আগুন • স্ফুলিঙ্গ • উষ্ণ আলো",
            PlaceLightingMode.NIGHT,
        ),
        PlaceInfo(
            VrEnvironment.AURORA, "Aurora Borealis", "অরোরা বোরিয়ালিস",
            "Undulating northern lights reflected in icy lake", "আকাশে নাচতে থাকা মেরুজ্যোতি ও বরফের লেক",
            PlaceCategory.COSMIC, AmbientSoundProfile.SNOW_WIND, 0xFF34F5A4, 0xFF9172FF,
            "Aurora curtains • Starfield • Ice lake mirror", "অরোরা তরঙ্গ • তারা • বরফের লেক",
            PlaceLightingMode.NIGHT,
        ),
    )

    val count: Int get() = all.size

    fun byEnv(env: VrEnvironment): PlaceInfo =
        all.firstOrNull { it.env == env } ?: all.last()

    fun filter(category: PlaceCategory, query: String, favorites: Set<String>): List<PlaceInfo> {
        val q = query.trim().lowercase()
        return all.filter { p ->
            val catOk = when (category) {
                PlaceCategory.ALL -> true
                PlaceCategory.FAVORITES -> p.env.key in favorites
                else -> p.category == category
            }
            val queryOk = q.isEmpty() ||
                p.titleEn.lowercase().contains(q) ||
                p.titleBn.contains(q) ||
                p.subtitleEn.lowercase().contains(q) ||
                p.featuresEn.lowercase().contains(q)
            catOk && queryOk
        }
    }

    fun ambientProfileFor(env: VrEnvironment): AmbientSoundProfile = when (env) {
        VrEnvironment.RIVER -> AmbientSoundProfile.WATERFALL
        VrEnvironment.OBSIDIAN -> AmbientSoundProfile.SPACE_DRONE
        VrEnvironment.NIGHT_STREET -> AmbientSoundProfile.CYBER_RAIN
        VrEnvironment.FUTURE_PLAZA -> AmbientSoundProfile.CITY_HUM
        VrEnvironment.SUNSET_PENTHOUSE -> AmbientSoundProfile.CITY_HUM
        else -> byEnv(env).ambientProfile
    }
}
