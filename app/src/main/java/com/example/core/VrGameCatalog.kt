package com.example.core

import androidx.compose.runtime.Immutable

enum class GameCategory(val labelEn: String, val labelBn: String) {
    ALL("All", "সব"),
    FAVORITES("Favorites", "পছন্দ"),
    RHYTHM("Rhythm", "রিদম"),
    ACTION("Action", "অ্যাকশন"),
    SPORTS("Sports", "স্পোর্টস"),
    ADVENTURE("Climb & Move", "অ্যাডভেঞ্চার"),
    PUZZLE("Puzzle", "পাজল"),
    CREATIVE("Creative & Social", "ক্রিয়েটিভ"),
}

enum class ArcadeEngineKind {
    FLAGSHIP_KOPA,
    RHYTHM_SLICER,
    AIM_SHOOTER,
    SPORTS_ARCADE,
    CLIMB_LOCOMOTION,
    PUZZLE_LOGIC,
    AIR_DRAW_STUDIO,
}

@Immutable
data class VrGameInfo(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val category: GameCategory,
    val engine: ArcadeEngineKind,
    val howToEn: String,
    val howToBn: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val tagEn: String,
    val tagBn: String,
    val durationSec: Int = 60,
    val usesBpm: Boolean = false,
) {
    fun title(lang: AppLanguage) = if (lang == AppLanguage.BN) titleBn else titleEn
    fun howTo(lang: AppLanguage) = if (lang == AppLanguage.BN) howToBn else howToEn
    fun tag(lang: AppLanguage) = if (lang == AppLanguage.BN) tagBn else tagEn
}

/**
 * Complete JIM VR Arcade Catalog:
 * Flagship Kopa + 48 original built-in games (49 legacy IDs) + 7 flagship additions = 56 playable titles total!
 */
object VrGameCatalog {
    val all: List<VrGameInfo> = listOf(
        // Flagship
        VrGameInfo("kopa", "Kopa Katana", "কোপা কাতানা", GameCategory.ACTION, ArcadeEngineKind.FLAGSHIP_KOPA,
            "Swipe fast across bamboo & crystal blocks while dodging red bombs.",
            "লাল বোমা এড়িয়ে বাঁশ ও ক্রিস্টাল ব্লক দ্রুত সোয়াইপ করে কাটুন।",
            0xFFFFBC52, 0xFF22E5FF, "Flagship", "ফ্ল্যাগশিপ"),

        // Rhythm (6)
        VrGameInfo("rhythm", "Rhythm Saber", "রিদম সাবার", GameCategory.RHYTHM, ArcadeEngineKind.RHYTHM_SLICER,
            "Slice incoming neon beat blocks on the 128 BPM rhythm lane for 8x combos!",
            "১২৮ BPM বিটে আসা নিওন ব্লক কেটে ৮x কম্বো তৈরি করুন!",
            0xFF22E5FF, 0xFF9172FF, "128 BPM", "১২৮ BPM", usesBpm = true),
        VrGameInfo("fruit", "Fruit Ninja VR", "ফ্রুট নিনজা VR", GameCategory.ACTION, ArcadeEngineKind.RHYTHM_SLICER,
            "Swipe through flying fruit arcs and avoid sizzling bombs in the sunset dojo.",
            "সূর্যাস্তের ডোজোতে উড়ে আসা ফল কাটুন, বোমা এড়িয়ে চলুন।",
            0xFFFF6178, 0xFFFFBC52, "Slice", "স্লাইস"),
        VrGameInfo("orbs", "Neon Orbs", "নিওন অর্বস", GameCategory.RHYTHM, ArcadeEngineKind.RHYTHM_SLICER,
            "Catch flowing cyan and magenta energy orbs along stereo rails.",
            "দুই ট্র্যাকে ছুটে আসা সায়ান ও গোলাপি অর্বগুলো ধরুন।",
            0xFF34F5A4, 0xFFFF59C7, "Synth", "সিন্থ", usesBpm = true),
        VrGameInfo("drumboat", "Viking Drums", "ভাইকিং ড্রামস", GameCategory.RHYTHM, ArcadeEngineKind.RHYTHM_SLICER,
            "Strike glowing runes on the drum line to row faster across the fjord!",
            "জ্বলন্ত রুন ড্রামে আঘাত করে নৌকা দ্রুত এগিয়ে নিন!",
            0xFFFFA726, 0xFF22E5FF, "Drums", "ড্রাম", usesBpm = true),
        VrGameInfo("fittargets", "Fit Targets", "ফিট টার্গেটস", GameCategory.RHYTHM, ArcadeEngineKind.RHYTHM_SLICER,
            "Punch blue & green targets in tempo and dodge sweeping red bars.",
            "নীল ও সবুজ টার্গেটে পাঞ্চ করুন আর লাল বার এড়িয়ে যান।",
            0xFF34F5A4, 0xFF22E5FF, "Cardio", "কার্ডিও", usesBpm = true),
        VrGameInfo("neonrail", "Neon Rail", "নিওন রেইল", GameCategory.RHYTHM, ArcadeEngineKind.AIM_SHOOTER,
            "Tap enemies on the beat while tilting/dodging incoming neon fire.",
            "বিটের তালে শত্রুদের শুট করুন ও নিওন গুলি এড়িয়ে চলুন।",
            0xFFFF59C7, 0xFF22E5FF, "Rail FPS", "রেইল", usesBpm = true),

        // Action & Combat (11)
        VrGameInfo("slowtime", "Slow Time", "স্লো টাইম", GameCategory.ACTION, ArcadeEngineKind.AIM_SHOOTER,
            "Time freezes until you move! Tap red glass threats and shatter bullets.",
            "আপনি না নড়লে সময় থেমে থাকে! লাল শত্রু ও গুলি ভেঙে ফেলুন।",
            0xFFFF4D6D, 0xFFE2ECF5, "Bullet Time", "স্লো-মো"),
        VrGameInfo("drones", "Drone Hunter", "ড্রোন হান্টার", GameCategory.ACTION, ArcadeEngineKind.AIM_SHOOTER,
            "Blast waves of flying plasma drones; hold shield button when charged.",
            "উড়ে আসা প্লাজমা ড্রোনগুলো ধ্বংস করুন এবং শিল্ড দিয়ে বাঁচুন।",
            0xFF22E5FF, 0xFFFF6178, "Waves", "ওয়েভস"),
        VrGameInfo("boxing", "Ring Fighter", "রিং ফাইটার", GameCategory.ACTION, ArcadeEngineKind.SPORTS_ARCADE,
            "Land crisp jabs and hooks as the opponent telegraphs swings — knockouts win!",
            "প্রতিপক্ষের আঘাত এড়িয়ে মাথা ও বডিতে পাঞ্চ করে নকআউট করুন!",
            0xFFFF6178, 0xFFFFBC52, "Boxing", "বক্সিং"),
        VrGameInfo("shapewall", "Shape Wall", "শেপ ওয়াল", GameCategory.ACTION, ArcadeEngineKind.RHYTHM_SLICER,
            "Punch glowing orange wall nodes and align with incoming cutouts.",
            "কমলা ব্লকগুলোতে পাঞ্চ করুন এবং দেয়ালের ফাঁক দিয়ে বের হন।",
            0xFFFF9800, 0xFF9172FF, "Reflex", "রিফ্লেক্স"),
        VrGameInfo("zombieyard", "Zombie Yard", "জম্বি ইয়ার্ড", GameCategory.ACTION, ArcadeEngineKind.AIM_SHOOTER,
            "Hold off night walkers with rapid headshots for instant bonus points.",
            "রাতের জম্বিদের হেডশট দিয়ে প্রতিহত করে বেশি স্কোর করুন।",
            0xFF7ED957, 0xFFFF6178, "Defense", "ডিফেন্স"),
        VrGameInfo("saber", "Energy Saber", "এনার্জি সাবার", GameCategory.ACTION, ArcadeEngineKind.RHYTHM_SLICER,
            "Deflect training drone lasers right back into the glowing core!",
            "ড্রোনের লেজার শট সাবার দিয়ে প্রতিহত করে ফিরিয়ে দিন!",
            0xFF22E5FF, 0xFF7C4DFF, "Deflect", "ডিফ্লেক্ট"),
        VrGameInfo("spells", "Spell Caster", "স্পেল কাস্টার", GameCategory.ACTION, ArcadeEngineKind.AIM_SHOOTER,
            "Cast fireballs and frost bolts to shatter floating arcane crystals.",
            "আগুন ও বরফের মন্ত্র ছুড়ে ভাসমান ক্রিস্টালগুলো ভেঙে ফেলুন।",
            0xFF9172FF, 0xFFFFBC52, "Magic", "ম্যাজিক"),
        VrGameInfo("skeet", "Skeet Range", "স্কিট রেঞ্জ", GameCategory.ACTION, ArcadeEngineKind.AIM_SHOOTER,
            "Track clay discs arcing across the sunlit field and tap to shatter.",
            "আকাশে ছোড়া ক্লে ডিস্কগুলো লক্ষ্য করে দ্রুত শুট করুন।",
            0xFFFFBC52, 0xFF42A5F5, "15 Shots", "১৫ শট"),
        VrGameInfo("paintball", "Paintball Arena", "পেইন্টবল অ্যারেনা", GameCategory.ACTION, ArcadeEngineKind.AIM_SHOOTER,
            "Splatter popping bots across cover barrels before they return fire.",
            "ব্যারেলের আড়াল থেকে উঠে আসা বটগুলোতে পেইন্টবল মারুন।",
            0xFFFF59C7, 0xFF34F5A4, "Arena", "অ্যারেনা"),
        VrGameInfo("archery", "Bow Master", "তীরন্দাজ VR", GameCategory.ACTION, ArcadeEngineKind.AIM_SHOOTER,
            "Aim precisely and loose arrows at moving bullseyes & castle targets.",
            "নড়াচড়া করা টার্গেটে নিখুঁতভাবে তীর ছুড়ে স্কোর বাড়ান।",
            0xFF34F5A4, 0xFFFFBC52, "Archery", "তীরন্দাজ"),
        VrGameInfo("slingshot", "Slingshot Towers", "স্লিংশট টাওয়ার", GameCategory.ACTION, ArcadeEngineKind.AIM_SHOOTER,
            "Tap and release charged shots to topple stacked crystal towers!",
            "শক্তিশালী শট ছুড়ে সাজানো ক্রিস্টাল টাওয়ারগুলো গুঁড়িয়ে দিন!",
            0xFFFFA726, 0xFF34F5A4, "Physics", "ফিজিক্স"),

        // Sports (8)
        VrGameInfo("golf", "Mini Golf", "মিনি গলফ", GameCategory.SPORTS, ArcadeEngineKind.SPORTS_ARCADE,
            "Tap the putter lane at the right angle and power to sink 3 glowing holes!",
            "সঠিক কোণ ও শক্তিতে বল ঠেলে তিনটি উজ্জ্বল গর্তে ফেলুন!",
            0xFF34F5A4, 0xFFFFBC52, "3 Holes", "৩ হোল"),
        VrGameInfo("pingpong", "Table Tennis", "টেবিল টেনিস", GameCategory.SPORTS, ArcadeEngineKind.SPORTS_ARCADE,
            "Rally fast returns with your paddle across the club net to 11 points.",
            "প্যাডেল দিয়ে বল ফিরিয়ে দিয়ে ১১ পয়েন্টের ম্যাচ জিতুন।",
            0xFF22E5FF, 0xFFFF6178, "To 11", "১১ পয়েন্ট"),
        VrGameInfo("basketball", "Hoops VR", "বাস্কেটবল VR", GameCategory.SPORTS, ArcadeEngineKind.SPORTS_ARCADE,
            "Shoot arc balls into the moving rim for swish streaks in 60 seconds.",
            "৬০ সেকেন্ডে বাস্কেটের রিংয়ে বল ফেলে সর্বোচ্চ স্কোর করুন।",
            0xFFFF9800, 0xFFE2ECF5, "60s", "৬০ সে."),
        VrGameInfo("bowling", "Neon Bowling", "নিওন বোলিং", GameCategory.SPORTS, ArcadeEngineKind.SPORTS_ARCADE,
            "Time the lane sweep and bowl strikes through all glowing pins!",
            "সঠিক সময়ে বল গড়িয়ে দিয়ে সব নিওন পিন একসাথে ফেলে দিন!",
            0xFF9172FF, 0xFF22E5FF, "Strikes", "স্ট্রাইক"),
        VrGameInfo("darts", "Pub Darts 301", "ডার্টস ৩০১", GameCategory.SPORTS, ArcadeEngineKind.SPORTS_ARCADE,
            "Lock the crosshair on bullseyes and rings to count down from 301.",
            "বুলসআইয়ে নিশানা লাগিয়ে ৩০১ থেকে শূন্যে নামিয়ে আনুন।",
            0xFFFF6178, 0xFF34F5A4, "301", "৩০১"),
        VrGameInfo("dodgeball", "Dodgeball Bots", "ডজবল বটস", GameCategory.SPORTS, ArcadeEngineKind.SPORTS_ARCADE,
            "Catch/tap incoming dodgeballs and hurl them straight back at robots.",
            "ধায় আসা বল ধরে রোবটগুলোর দিকে পাল্টা ছুড়ে মারুন।",
            0xFF42A5F5, 0xFFFF6178, "Catch", "ক্যাচ"),
        VrGameInfo("domeracket", "Cosmic Racket", "কসমিক র‍্যাকেট", GameCategory.SPORTS, ArcadeEngineKind.SPORTS_ARCADE,
            "Bounce the plasma ball into glowing dome panels to clear every ring.",
            "প্লাজমা বলটি ছুড়ে ডোমের উজ্জ্বল প্যানেলগুলো ভেঙে ফেলুন।",
            0xFF22E5FF, 0xFF9172FF, "Dome", "ডোম"),
        VrGameInfo("fishing", "Real Lake Fishing", "লেক ফিশিং", GameCategory.SPORTS, ArcadeEngineKind.SPORTS_ARCADE,
            "Cast out, hook the bobber when it dips, and reel in without snapping!",
            "ছিপ ফেলুন, ফাৎনা ডুবলেই হুক করুন আর সুতা না ছিঁড়ে টেনে তুলুন!",
            0xFF26C6DA, 0xFFFFBC52, "Chill", "রিল্যাক্স"),

        // Climb, Locomotion & Adventure (10)
        VrGameInfo("plank", "Sky Plank 90m", "স্কাই প্ল্যাংক ৯০মি", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Step carefully along the swaying 90m skyscraper plank — keep your balance!",
            "৯০ মিটার উঁচু ভবনের তক্তায় ব্যালেন্স রেখে শেষ প্রান্তে পৌঁছান!",
            0xFF42A5F5, 0xFFFFBC52, "Heights", "উচ্চতা"),
        VrGameInfo("climb", "Cliff Climb", "ক্লিফ ক্লাইম্ব", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Grip lit cliff handholds in sequence to scale the 27m sunlit peak.",
            "উজ্জ্বল হোল্ডগুলোতে একে একে ধরে ২৭ মিটার পাহাড়ে উঠুন।",
            0xFFFFA726, 0xFF34F5A4, "27m", "২৭মি"),
        VrGameInfo("pipeclimb", "Pipe Climb", "পাইপ ক্লাইম্ব", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Hook glowing bars and leap gaps while avoiding slick glass panels.",
            "বারে হুক লাগিয়ে লাফ দিন, পিচ্ছিল কাঁচের দেয়াল এড়িয়ে চলুন।",
            0xFF9172FF, 0xFFFF6178, "Skill", "স্কিল"),
        VrGameInfo("macacada", "Gorilla Tag Run", "গরিলা ট্যাগ রান", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Swing arm-to-arm across canopy branches and tag every roaming runner!",
            "ডাল থেকে ডালে লাফিয়ে দৌড়ে সব দৌড়বিদকে ট্যাগ করুন!",
            0xFF34F5A4, 0xFFFFBC52, "Tag", "ট্যাগ"),
        VrGameInfo("babuino", "Midnight Jungle", "মিডনাইট জঙ্গল", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Collect 8 glowing bananas in the night forest while dodging the hunter!",
            "রাতের জঙ্গলে শিকারী এড়িয়ে ৮টি উজ্জ্বল কলা সংগ্রহ করুন!",
            0xFF9172FF, 0xFFFFBC52, "Stealth", "স্টেলথ"),
        VrGameInfo("zerog", "Zero-G Arena", "জিরো-জি অ্যারেনা", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Push off zero-gravity walls and guide the neon disc into the goal ring.",
            "শূন্য মাধ্যাকর্ষণে ভেসে নিওন ডিস্কটি গোল রিংয়ে পাঠান।",
            0xFF22E5FF, 0xFFFF59C7, "Zero-G", "জিরো-জি"),
        VrGameInfo("kayak", "Kayak Mirage", "কায়াক মিরাজ", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Alternate left/right paddle strokes to steer cleanly through river buoy gates.",
            "ডানে-বামে বৈঠা বেয়ে নদীর বয়া গেটগুলোর মাঝ দিয়ে এগিয়ে যান।",
            0xFF22E5FF, 0xFF34F5A4, "Water", "নদী"),
        VrGameInfo("wingsuit", "Wingsuit Glide", "উইংস্যুট গ্লাইড", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Tilt left/right and dive through sky rings above the mountain ridge.",
            "ডানে-বামে ঝুঁকে পাহাড়ের উপর দিয়ে আকাশের রিংগুলো পার হন।",
            0xFF42A5F5, 0xFFFFBC52, "Flight", "উড়াল"),
        VrGameInfo("tableracing", "Table Racing", "টেবিল রেসিং", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Accelerate and steer past checkpoints for 3 speedy laps against the rival!",
            "৩ ল্যাপের রেসে প্রতিপক্ষকে হারিয়ে চেকপয়েন্টগুলো পার হন!",
            0xFFFF6178, 0xFFFFBC52, "3 Laps", "৩ ল্যাপ"),
        VrGameInfo("diorama", "Tiny Hero", "ক্ষুদ্র নায়ক", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Hop across floating forest stones, collect gold coins, and reach the flag!",
            "বনের পাথরে লাফিয়ে সোনার কয়েন সংগ্রহ করে পতাকায় পৌঁছান!",
            0xFF34F5A4, 0xFFFFD54F, "Platform", "প্ল্যাটফর্ম"),

        // Puzzle & Strategy (10)
        VrGameInfo("bomb", "Bomb Defusal", "বম্ব ডিফিউজ", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Read the wire rule card and cut matching wires before the countdown hits 0!",
            "সময় শেষ হওয়ার আগেই নিয়ম দেখে সঠিক তারগুলো কেটে বোমা নিষ্ক্রিয় করুন!",
            0xFFFF5252, 0xFFFFBC52, "Logic", "লজিক"),
        VrGameInfo("spydesk", "Spy Vault", "স্পাই ভল্ট", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Crack the glowing 4-digit vault sequence before the room fills with haze!",
            "সঠিক কোড ক্র্যাক করে গোপন ভল্টের দরজা খুলে ফেলুন!",
            0xFF22E5FF, 0xFF9172FF, "Escape", "এস্কেপ"),
        VrGameInfo("pieces", "Snap Pieces", "পিসেস ম্যাচ", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Match every floating tile pair swiftly to assemble the blueprint!",
            "সঠিক জোড়া মিলিয়ে দ্রুত ব্লুপ্রিন্টটি সম্পূর্ণ করুন!",
            0xFFFFBC52, 0xFF22E5FF, "Memory", "মেমোরি"),
        VrGameInfo("cubes", "Cube Fit", "কিউব ফিট", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Activate cubes in the glowing target pattern without missing a tile.",
            "টার্গেট প্যাটার্ন অনুযায়ী উজ্জ্বল কিউবগুলো পূরণ করুন।",
            0xFF9172FF, 0xFF34F5A4, "Pattern", "প্যাটার্ন"),
        VrGameInfo("fallingblocks", "Falling Blocks", "ফলিং ব্লকস", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Move, rotate, and drop neon tetrominoes to clear full horizontal lines!",
            "নিওন ব্লক ঘুরিয়ে ও সাজিয়ে পুরো লাইন ক্লিয়ার করুন!",
            0xFF22E5FF, 0xFFFF59C7, "Tetris", "টেট্রিস"),
        VrGameInfo("tinytown", "Tiny Town", "ছোট্ট শহর", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Place roads, houses, shops & parks on the tabletop grid for max harmony!",
            "টেবিলটপ গ্রিডে রাস্তা, বাড়ি, দোকান ও পার্ক বানিয়ে শহর গড়ুন!",
            0xFF34F5A4, 0xFFFFBC52, "Builder", "বিল্ডার"),
        VrGameInfo("dungeon", "Table Dungeon", "টেবিল ডানজন", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Step tile-by-tile, defeat goblins, grab relics, and reach the golden exit!",
            "টাইল বেয়ে হেঁটে গবলিন হারিয়ে সোনালি এক্সিটে পৌঁছান!",
            0xFFFFA726, 0xFF9172FF, "Tactics", "ট্যাকটিকস"),
        VrGameInfo("jewelthief", "Jewel Thief", "জুয়েল থিফ", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Snatch glowing gems and dodge sweeping red laser grids across vaults.",
            "নড়াচড়া করা লাল লেজার এড়িয়ে উজ্জ্বল রত্নগুলো সংগ্রহ করুন।",
            0xFF22E5FF, 0xFFFF4D6D, "Laser", "লেজার"),
        VrGameInfo("expediente", "Robot Office", "রোবট অফিস", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Fill robot boss orders fast: coffee, snack, trash, or big red button!",
            "রোবট বসের অর্ডার (কফি, স্ন্যাক, ফাইল) দ্রুত পূরণ করুন!",
            0xFFFFBC52, 0xFF42A5F5, "Sim", "সিম"),
        VrGameInfo("modelos", "3D Viewer Lab", "3D ভিউয়ার ল্যাব", GameCategory.CREATIVE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Inspect & tap spatial wireframe polyhedra facets in floating orbit.",
            "ভাসমান 3D জ্যামিতিক মডেল ঘুরিয়ে দেখুন ও অংশগুলো সাজান।",
            0xFF9172FF, 0xFF22E5FF, "Inspect", "ইন্সপেক্ট"),

        // Creative & Social (3)
        VrGameInfo("atelie", "Atelier 3D Paint", "আঁতলিয়ে 3D পেইন্ট", GameCategory.CREATIVE, ArcadeEngineKind.AIR_DRAW_STUDIO,
            "Paint glowing 3D neon tubes, ribbons & strokes floating in space!",
            "শূন্যে ভাসমান নিওন, টিউব ও রিবন ব্রাশ দিয়ে 3D আঁকাআঁকি করুন!",
            0xFFFF59C7, 0xFF22E5FF, "Brush", "ব্রাশ"),
        VrGameInfo("sketch", "Light Traces", "লাইট ট্রেস", GameCategory.CREATIVE, ArcadeEngineKind.AIR_DRAW_STUDIO,
            "Trace radiant constellations and freeform light paths across the void.",
            "আলোর রেখা টেনে তারামণ্ডল ও সুন্দর আকার তৈরি করুন।",
            0xFF22E5FF, 0xFFFFBC52, "Neon", "নিওন"),
        VrGameInfo("encontro", "Social Hangout", "সোশ্যাল হ্যাংআউট", GameCategory.CREATIVE, ArcadeEngineKind.AIR_DRAW_STUDIO,
            "Sketch, leave glowing doodles, and explore a calm shared-style lounge.",
            "শান্ত ভার্চুয়াল লাউঞ্জে উজ্জ্বল ডুডল এঁকে ও ঘুরে দেখুন।",
            0xFF34F5A4, 0xFF9172FF, "Lounge", "লাউঞ্জ"),

        // Upgraded Flagship Additions (7) — preserves all 50 original game IDs above
        VrGameInfo("chess", "Grandmaster Chess", "গ্র্যান্ডমাস্টার দাবা", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Full 8×8 legal Chess with castling, promotion, checkmate & 2-ply AI opponent.",
            "ক্যাসলিং, প্রমোশন, চেকমেট ও স্মার্ট AI সহ পূর্ণাঙ্গ দাবা খেলা।",
            0xFFFFBC52, 0xFF22E5FF, "Chess AI", "দাবা AI"),
        VrGameInfo("drone_sim", "Drone Simulator", "ড্রোন সিমুলেটর", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Pilot a responsive quadcopter through illuminated canyon gates with tilt control.",
            "হেড টিল্ট ও টাচ দিয়ে উজ্জ্বল গেটের ভেতর দিয়ে ড্রোন উড়ান।",
            0xFF9172FF, 0xFF22E5FF, "Flight", "ফ্লাইট"),
        VrGameInfo("space_shooter", "Space Shooter", "স্পেস শুটার", GameCategory.ACTION, ArcadeEngineKind.AIM_SHOOTER,
            "Defend the star lane against waves of alien interceptors with rapid plasma cannons.",
            "প্লাজমা কামান দিয়ে মহাকাশ শত্রুদের তরঙ্গ ধ্বংস করুন।",
            0xFF22E5FF, 0xFFFF6178, "Arcade", "আর্কেড"),
        VrGameInfo("flying_sim", "Flying Simulator", "ফ্লাইং সিমুলেটর", GameCategory.ADVENTURE, ArcadeEngineKind.CLIMB_LOCOMOTION,
            "Soar above floating cloud gates with gentle pitch and bank controls.",
            "মেঘের গেট ভেদ করে আকাশে উড়ে বেড়ান।",
            0xFFFFBC52, 0xFF42A5F5, "Soar", "উড়াল"),
        VrGameInfo("memory_puzzle", "Memory Puzzle", "মেমোরি পাজল", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Flip glowing spatial cards and match all 8 pairs in the fewest moves.",
            "উজ্জ্বল কার্ড উল্টে সবচেয়ে কম চালে ৮ জোড়া মিলান।",
            0xFF34F5A4, 0xFF22E5FF, "Pairs", "জোড়া"),
        VrGameInfo("escape_room", "Escape Room", "এস্কেপ রুম", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Solve the 3-stage vault chain: wires, keypad cipher & laser mirror alignment.",
            "তার কাটা, কোড ক্র্যাক ও লেজার আয়না মিলিয়ে ভল্ট থেকে বের হন।",
            0xFFFF59C7, 0xFFFFBC52, "3 Stages", "৩ ধাপ"),
        VrGameInfo("physics_puzzle", "Physics Puzzle", "ফিজিক্স পাজল", GameCategory.PUZZLE, ArcadeEngineKind.PUZZLE_LOGIC,
            "Pull back and launch shots to collapse the stacked golden tower in 5 tries.",
            "৫টি শটে সোনালি ব্লক টাওয়ার ভেঙে ফেলুন।",
            0xFFFFBC52, 0xFF34F5A4, "Tower", "টাওয়ার"),
    )

    val count: Int get() = all.size

    fun byId(id: String): VrGameInfo = all.firstOrNull { it.id == id } ?: all.first()

    fun filter(category: GameCategory, query: String, favorites: Set<String>): List<VrGameInfo> {
        val q = query.trim().lowercase()
        return all.filter { g ->
            val catOk = when (category) {
                GameCategory.ALL -> true
                GameCategory.FAVORITES -> g.id in favorites
                else -> g.category == category
            }
            val queryOk = q.isEmpty() ||
                g.titleEn.lowercase().contains(q) ||
                g.titleBn.contains(q) ||
                g.tagEn.lowercase().contains(q) ||
                g.howToEn.lowercase().contains(q)
            catOk && queryOk
        }
    }
}
