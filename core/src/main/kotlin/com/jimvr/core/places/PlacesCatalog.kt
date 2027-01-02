package com.jimvr.core.places

import kotlinx.serialization.Serializable

@Serializable
enum class PlaceCategory {
    NATURAL,
    LUXURY,
    ATMOSPHERIC
}

@Serializable
enum class EnvAnimationType {
    OCEAN_WAVES,
    SUNSET_WAVES,
    ALPINE_CLOUDS,
    FALLING_SNOW,
    LAKE_RIPPLES,
    WATERFALL_MIST,
    ISLAND_BREEZE,
    CHERRY_PETALS,
    DESERT_SHIMMER,
    UNDERWATER_CAUSTICS,
    CINEMA_REACTIVE,
    SUN_MOTES,
    FIREPLACE_EMBERS,
    COASTAL_BREEZE,
    POOL_SHIMMER,
    GLASS_REFLECTIONS,
    STUDIO_DUST,
    RAIN_WINDOW,
    THUNDERSTORM,
    STAR_TWINKLE,
    AURORA_CURTAINS,
    CYBERPUNK_RAIN,
    SPACE_ORBIT,
    DEEP_SPACE_NEBULA,
    FUTURISTIC_TRAFFIC,
    NEON_HORIZON
}

@Serializable
enum class EnvLightingMode {
    DAY,
    SUNSET,
    NIGHT,
    AUTO_TIME
}

@Serializable
data class VirtualPlace(
    val id: String,
    val category: PlaceCategory,
    val nameEn: String,
    val nameBn: String,
    val subtitleEn: String,
    val subtitleBn: String,
    val panoramaAsset: String,
    val thumbnailAsset: String,
    val animationType: EnvAnimationType,
    val soundscapeId: String,
    val defaultLighting: EnvLightingMode,
    val ambientTintHex: Long
)

/**
 * Complete 26-environment photorealistic Places catalog matching Part 6 requirements:
 * 10 Natural, 7 Luxury, 9 Atmospheric — every place backed by a real 360° equirectangular
 * panorama, real-time GLES 3.0 animated layer, and dedicated ambient soundscape.
 */
object PlacesCatalog {
    val all: List<VirtualPlace> = listOf(
        // === NATURAL ENVIRONMENTS (10) ===
        VirtualPlace("tropical_beach", PlaceCategory.NATURAL, "Tropical Beach", "ট্রপিক্যাল সমুদ্রসৈকত",
            "Sunlit turquoise surf, shoreline foam & warm coastal breeze", "রোদেলা ফিরোজা ঢেউ, ফেনা ও শীতল সমুদ্রের বাতাস",
            "environments/tropical_beach.webp", "previews/tropical_beach.jpg", EnvAnimationType.OCEAN_WAVES, "ocean_waves", EnvLightingMode.DAY, 0xFF38BDF8),
        VirtualPlace("sunset_beach", PlaceCategory.NATURAL, "Sunset Beach", "সূর্যাস্তের সৈকত",
            "Golden horizon reflections & gentle evening ocean swells", "সোনালি দিগন্তের প্রতিফলন ও শান্ত সন্ধ্যার ঢেউ",
            "environments/sunset_beach.webp", "previews/sunset_beach.jpg", EnvAnimationType.SUNSET_WAVES, "ocean_waves", EnvLightingMode.SUNSET, 0xFFF59E0B),
        VirtualPlace("mountain_valley", PlaceCategory.NATURAL, "Mountain Valley", "পাহাড়ি উপত্যকা",
            "High alpine peaks with drifting clouds & crisp mountain wind", "উঁচু আল্পাইন চূড়া, ভাসমান মেঘ ও নির্মল পাহাড়ি বাতাস",
            "environments/mountain_valley.webp", "previews/mountain_valley.jpg", EnvAnimationType.ALPINE_CLOUDS, "mountain_wind", EnvLightingMode.DAY, 0xFF60A5FA),
        VirtualPlace("snow_forest", PlaceCategory.NATURAL, "Snow Forest", "তুষার অরণ্য",
            "Quiet winter pines with drifting snowflakes & misty breeze", "নীরব শীতের অরণ্য, ঝরে পড়া তুষার ও কুয়াশাচ্ছন্ন বাতাস",
            "environments/snow_forest.webp", "previews/snow_forest.jpg", EnvAnimationType.FALLING_SNOW, "winter_wind", EnvLightingMode.DAY, 0xFFBAE6FD),
        VirtualPlace("lakeside_cabin", PlaceCategory.NATURAL, "Lakeside Cabin", "হ্রদের পাড়ে কেবিন",
            "Golden sunrise ripples across a peaceful wooded mountain lake", "শান্ত পাহাড়ি হ্রদে সোনালি ভোরের ঢেউ ও পাখির ডাক",
            "environments/lakeside_cabin.webp", "previews/lakeside_cabin.jpg", EnvAnimationType.LAKE_RIPPLES, "lake_birds", EnvLightingMode.SUNSET, 0xFFFBBF24),
        VirtualPlace("waterfall", PlaceCategory.NATURAL, "Waterfall", "জলপ্রপাত",
            "Cascading woodland rapids with rising mist & lush foliage", "সবুজ বনের মাঝে প্রবাহমান ঝরনা ও ভাসমান জলকণা",
            "environments/waterfall.webp", "previews/waterfall.jpg", EnvAnimationType.WATERFALL_MIST, "waterfall_rush", EnvLightingMode.DAY, 0xFF34D399),
        VirtualPlace("tropical_island", PlaceCategory.NATURAL, "Tropical Island", "গ্রীষ্মমণ্ডলীয় দ্বীপ",
            "Dramatic coastal cove with rolling ocean waves & soaring seabirds", "পাথুরে উপকূলে আছড়ে পড়া ঢেউ ও সামুদ্রিক পাখি",
            "environments/tropical_island.webp", "previews/tropical_island.jpg", EnvAnimationType.ISLAND_BREEZE, "ocean_waves", EnvLightingMode.DAY, 0xFF0EA5E9),
        VirtualPlace("japanese_garden", PlaceCategory.NATURAL, "Japanese Garden", "জাপানি উদ্যান",
            "Tranquil stone lantern pond with gently drifting blossom petals", "শান্ত পদ্মপুকুর, পাথরের লণ্ঠন ও উড়ে যাওয়া ফুলের পাপড়ি",
            "environments/japanese_garden.webp", "previews/japanese_garden.jpg", EnvAnimationType.CHERRY_PETALS, "zen_garden", EnvLightingMode.DAY, 0xFFF472B6),
        VirtualPlace("desert_oasis", PlaceCategory.NATURAL, "Desert Oasis", "মরুভূমির মরূদ্যান",
            "Sun-baked desert ridges with golden dust & warm dry breeze", "সোনালি মরুভূমির পাহাড়, সূর্যের আলো ও মৃদু বাতাস",
            "environments/desert_oasis.webp", "previews/desert_oasis.jpg", EnvAnimationType.DESERT_SHIMMER, "desert_wind", EnvLightingMode.DAY, 0xFFD97706),
        VirtualPlace("underwater_world", PlaceCategory.NATURAL, "Underwater World", "সমুদ্রতলের জগত",
            "Sunlit coral reef seabed with dancing caustics & rising bubbles", "প্রবাল প্রাচীরে সূর্যের আলোর খেলা ও ভেসে ওঠা বুদবুদ",
            "environments/underwater_world.webp", "previews/underwater_world.jpg", EnvAnimationType.UNDERWATER_CAUSTICS, "underwater_deep", EnvLightingMode.DAY, 0xFF06B6D4),

        // === LUXURY ENVIRONMENTS (7) ===
        VirtualPlace("luxury_cinema", PlaceCategory.LUXURY, "Luxury Cinema", "লাক্সারি সিনেমা হল",
            "Grand velvet auditorium with reactive screen-bounce acoustics", "ভেলভেট আসন ও প্রাণবন্ত আলোকসজ্জার প্রিমিয়াম সিনেমা হল",
            "environments/luxury_cinema.webp", "previews/luxury_cinema.jpg", EnvAnimationType.CINEMA_REACTIVE, "cinema_hall", EnvLightingMode.NIGHT, 0xFFF59E0B),
        VirtualPlace("modern_apartment", PlaceCategory.LUXURY, "Modern Apartment", "আধুনিক অ্যাপার্টমেন্ট",
            "Panoramic sunlit loft apartment overlooking misty hills", "পাহাড়ের দৃশ্যসহ প্রশস্ত আধুনিক গ্লাস অ্যাপার্টমেন্ট",
            "environments/modern_apartment.webp", "previews/modern_apartment.jpg", EnvAnimationType.SUN_MOTES, "soft_room", EnvLightingMode.DAY, 0xFFE2E8F0),
        VirtualPlace("private_lounge", PlaceCategory.LUXURY, "Private Lounge", "প্রাইভেট লাউঞ্জ",
            "Warm timber lounge illuminated by a crackling stone fireplace", "উষ্ণ অগ্নিকুণ্ডের আলোয় সাজানো আরামদায়ক প্রাইভেট লাউঞ্জ",
            "environments/private_lounge.webp", "previews/private_lounge.jpg", EnvAnimationType.FIREPLACE_EMBERS, "fireplace_crackle", EnvLightingMode.NIGHT, 0xFFFB923C),
        VirtualPlace("luxury_bedroom", PlaceCategory.LUXURY, "Luxury Bedroom", "লাক্সারি বেডরুম",
            "Serene ocean-view luxury suite with soft coastal light", "সমুদ্রমুখী বারান্দাসহ প্রশান্ত লাক্সারি বেডরুম স্যুইট",
            "environments/luxury_bedroom.webp", "previews/luxury_bedroom.jpg", EnvAnimationType.COASTAL_BREEZE, "soft_room", EnvLightingMode.DAY, 0xFFFDE68A),
        VirtualPlace("rooftop_pool", PlaceCategory.LUXURY, "Rooftop Infinity Pool", "রুফটপ ইনফিনিটি পুল",
            "Elevated glass terrace overlooking city skyline & ocean horizon", "শহরের আকাশরেখা ও সমুদ্রের দৃশ্যসহ রুফটপ টেরেস",
            "environments/rooftop_pool.webp", "previews/rooftop_pool.jpg", EnvAnimationType.POOL_SHIMMER, "rooftop_breeze", EnvLightingMode.DAY, 0xFF38BDF8),
        VirtualPlace("glass_house", PlaceCategory.LUXURY, "Modern Glass House", "আধুনিক গ্লাস হাউস",
            "Architectural floor-to-ceiling glass pavilion by calm water", "জলাশয়ের তীরে আধুনিক স্থাপত্যশৈলীর স্বচ্ছ কাঁচের ভবন",
            "environments/glass_house.webp", "previews/glass_house.jpg", EnvAnimationType.GLASS_REFLECTIONS, "soft_room", EnvLightingMode.DAY, 0xFF93C5FD),
        VirtualPlace("private_office", PlaceCategory.LUXURY, "Private Office", "প্রাইভেট অফিস",
            "Bright minimalist workspace studio built for deep spatial focus", "মনোযোগী কাজের জন্য উজ্জ্বল মিনিমালিস্ট স্টুডিও অফিস",
            "environments/private_office.webp", "previews/private_office.jpg", EnvAnimationType.STUDIO_DUST, "soft_room", EnvLightingMode.DAY, 0xFFCBD5E1),

        // === ATMOSPHERIC ENVIRONMENTS (9) ===
        VirtualPlace("rainy_night_room", PlaceCategory.ATMOSPHERIC, "Rainy Night Room", "বর্ষার রাতের ঘর",
            "Cozy midnight lounge with rain-streaked glass, fireplace & thunder", "জানালার কাঁচে বৃষ্টির ফোঁটা, উষ্ণ আলো ও দূরবর্তী বজ্রপাত",
            "environments/rainy_night_room.webp", "previews/rainy_night_room.jpg", EnvAnimationType.RAIN_WINDOW, "rain_thunder", EnvLightingMode.NIGHT, 0xFF60A5FA),
        VirtualPlace("thunderstorm", PlaceCategory.ATMOSPHERIC, "Thunderstorm", "বজ্রঝড়",
            "Dramatic storm horizon with heavy rain & flashing lightning", "ঘন মেঘের আকাশে প্রবল বৃষ্টি ও ঝলসানো বজ্রপাত",
            "environments/thunderstorm.webp", "previews/thunderstorm.jpg", EnvAnimationType.THUNDERSTORM, "storm_heavy", EnvLightingMode.NIGHT, 0xFF818CF8),
        VirtualPlace("night_sky", PlaceCategory.ATMOSPHERIC, "Night Sky", "তারাময় রাতের আকাশ",
            "Crystal-clear desert Milky Way arch with twinkling starlight", "পরিষ্কার মরু-আকাশে ছায়াপথ ও ঝিকিমিকি নক্ষত্ররাজি",
            "environments/night_sky.webp", "previews/night_sky.jpg", EnvAnimationType.STAR_TWINKLE, "night_crickets", EnvLightingMode.NIGHT, 0xFFA5B4FC),
        VirtualPlace("aurora_borealis", PlaceCategory.ATMOSPHERIC, "Aurora Borealis", "অরোরা বোরিয়ালিস",
            "Arctic fjord bathed in rippling emerald & violet Northern Lights", "বরফের পাহাড়ের ওপর সবুজ ও বেগুনি মেরুপ্রভার নাচন",
            "environments/aurora_borealis.webp", "previews/aurora_borealis.jpg", EnvAnimationType.AURORA_CURTAINS, "arctic_aurora", EnvLightingMode.NIGHT, 0xFF34D399),
        VirtualPlace("cyberpunk_city", PlaceCategory.ATMOSPHERIC, "Cyberpunk City", "সাইবারপাঙ্ক শহর",
            "Glowing night waterfront skyline with neon rain reflections", "নিয়ন আলোকিত রাতের মহানগরী ও ভেজা পথের প্রতিফলন",
            "environments/cyberpunk_city.webp", "previews/cyberpunk_city.jpg", EnvAnimationType.CYBERPUNK_RAIN, "cyber_city", EnvLightingMode.NIGHT, 0xFFEC4899),
        VirtualPlace("space_station", PlaceCategory.ATMOSPHERIC, "Space Station", "মহাকাশ স্টেশন",
            "Orbital cupola deck gazing down at glowing Earth & stars", "কক্ষপথের পর্যবেক্ষণ ডেক থেকে নীল পৃথিবী ও নক্ষত্র দর্শন",
            "environments/space_station.webp", "previews/space_station.jpg", EnvAnimationType.SPACE_ORBIT, "space_station", EnvLightingMode.NIGHT, 0xFF38BDF8),
        VirtualPlace("deep_space", PlaceCategory.ATMOSPHERIC, "Deep Space", "গভীর মহাকাশ",
            "Luminous cosmic nebula, ringed gas giant & drifting star dust", "রঙিন নীহারিকা, বলয়যুক্ত গ্রহ ও অসীম নক্ষত্রের জগত",
            "environments/deep_space.webp", "previews/deep_space.jpg", EnvAnimationType.DEEP_SPACE_NEBULA, "deep_space", EnvLightingMode.NIGHT, 0xFF8B5CF6),
        VirtualPlace("futuristic_city", PlaceCategory.ATMOSPHERIC, "Futuristic City", "ভবিষ্যতের শহর",
            "Towering illuminated glass towers with gliding aerial light lanes", "উন্নত কাঁচের অট্টালিকা ও আকাশপথে আলোর রেখা",
            "environments/futuristic_city.webp", "previews/futuristic_city.jpg", EnvAnimationType.FUTURISTIC_TRAFFIC, "cyber_city", EnvLightingMode.SUNSET, 0xFF38BDF8),
        VirtualPlace("neon_universe", PlaceCategory.ATMOSPHERIC, "Neon Universe", "নিয়ন মহাবিশ্ব",
            "Mirror-dark architectural horizon with cyan-violet light monoliths", "কালো আয়নার মতো মেঝেতে সায়ান ও বেগুনি আলোর স্তম্ভ",
            "environments/neon_universe.webp", "previews/neon_universe.jpg", EnvAnimationType.NEON_HORIZON, "neon_synth", EnvLightingMode.NIGHT, 0xFFA855F7)
    )

    val defaultPlace: VirtualPlace = all.first { it.id == "aurora_borealis" }

    fun findById(id: String): VirtualPlace = all.firstOrNull { it.id == id } ?: defaultPlace

    fun byCategory(category: PlaceCategory): List<VirtualPlace> = all.filter { it.category == category }

    /** Selects an atmospheric environment appropriate for local hour of day (0..23). */
    fun recommendedForHour(hour24: Int): VirtualPlace = when (hour24) {
        in 6..11 -> findById("lakeside_cabin")
        in 12..16 -> findById("tropical_beach")
        in 17..19 -> findById("sunset_beach")
        in 20..22 -> findById("rainy_night_room")
        else -> findById("night_sky")
    }
}
