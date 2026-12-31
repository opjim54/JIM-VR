package com.example.engine

/**
 * Fast zero-latency offline English <-> Bengali translator engine for Onubad.
 * Works instantly inside VR without requiring internet, Shizuku, or external API keys.
 */
object OnubadTranslator {
    private val enToBnPhrases: LinkedHashMap<String, String> = linkedMapOf(
        "hello world" to "হ্যালো পৃথিবী",
        "good morning" to "সুপ্রভাত",
        "good night" to "শুভ রাত্রি",
        "how are you" to "আপনি কেমন আছেন?",
        "i am fine" to "আমি ভালো আছি",
        "thank you" to "ধন্যবাদ",
        "please help me" to "দয়া করে আমাকে সাহায্য করুন",
        "welcome to virtual reality" to "ভার্চুয়াল রিয়েলিটিতে স্বাগতম",
        "open browser" to "ব্রাউজার খুলুন",
        "open cinema" to "সিনেমা চালু করুন",
        "hand control" to "হাত দিয়ে কন্ট্রোল",
        "pinch to click" to "ক্লিক করতে পিঞ্চ করুন",
        "no controller needed" to "কোনো কন্ট্রোলার লাগবে না",
        "very smooth" to "খুবই স্মুথ",
        "see you soon" to "শীঘ্রই দেখা হবে",
        "where are you" to "আপনি কোথায়?",
        "what is this" to "এটা কী?",
        "i love bangladesh" to "আমি বাংলাদেশকে ভালোবাসি",
        "play game" to "গেম খেলুন",
        "turn left" to "বামে ঘোরান",
        "turn right" to "ডানে ঘোরান",
        "zoom in" to "বড় করুন",
        "zoom out" to "ছোট করুন",
    )

    private val enToBnWords: Map<String, String> = mapOf(
        "hello" to "হ্যালো", "hi" to "হাই", "welcome" to "স্বাগতম", "friend" to "বন্ধু",
        "air" to "বাতাস", "wind" to "বাতাস", "vr" to "ভিআর", "virtual" to "ভার্চুয়াল",
        "reality" to "রিয়েলিটি", "hand" to "হাত", "finger" to "আঙুল", "control" to "নিয়ন্ত্রণ",
        "click" to "ক্লিক", "pinch" to "পিঞ্চ", "drag" to "টেনে সরান", "scroll" to "স্ক্রল",
        "screen" to "স্ক্রিন", "window" to "উইন্ডো", "room" to "রুম", "space" to "স্পেস",
        "cinema" to "সিনেমা", "movie" to "সিনেমা", "video" to "ভিডিও", "photo" to "ছবি",
        "photos" to "ছবিগুলো", "picture" to "ছবি", "camera" to "ক্যামেরা", "light" to "আলো",
        "dark" to "অন্ধকার", "morning" to "সকাল", "night" to "রাত", "day" to "দিন",
        "river" to "নদী", "water" to "পানি", "sky" to "আকাশ", "sun" to "সূর্য",
        "moon" to "চাঁদ", "star" to "তারা", "bird" to "পাখি", "tree" to "গাছ",
        "bamboo" to "বাঁশ", "sword" to "তলোয়ার", "katana" to "কাতানা", "cut" to "কাটুন",
        "slice" to "স্লাইস", "game" to "গেম", "play" to "খেলুন", "score" to "স্কোর",
        "best" to "সেরা", "win" to "জয়", "fast" to "দ্রুত", "slow" to "ধীরে",
        "smooth" to "স্মুথ", "speed" to "গতি", "settings" to "সেটিংস", "language" to "ভাষা",
        "english" to "ইংরেজি", "bangla" to "বাংলা", "bengali" to "বাংলা", "translate" to "অনুবাদ",
        "translation" to "অনুবাদ", "notes" to "নোটস", "note" to "নোট", "write" to "লিখুন",
        "read" to "পড়ুন", "book" to "বই", "browser" to "ব্রাউজার", "web" to "ওয়েব",
        "search" to "খুঁজুন", "open" to "খুলুন", "close" to "বন্ধ করুন", "save" to "সেভ করুন",
        "delete" to "মুছে ফেলুন", "back" to "ফিরুন", "home" to "হোম", "start" to "শুরু",
        "stop" to "থামুন", "pause" to "বিরতি", "reset" to "রিসেট", "help" to "সাহায্য",
        "good" to "ভালো", "great" to "চমৎকার", "nice" to "সুন্দর", "awesome" to "দারুণ",
        "yes" to "হ্যাঁ", "no" to "না", "please" to "দয়া করে", "sorry" to "দুঃখিত",
        "thanks" to "ধন্যবাদ", "thank" to "ধন্যবাদ", "love" to "ভালোবাসা", "life" to "জীবন",
        "music" to "গান", "sound" to "শব্দ", "time" to "সময়", "today" to "আজ",
        "tomorrow" to "আগামীকাল", "world" to "পৃথিবী", "phone" to "ফোন", "headset" to "হেডসেট",
        "eye" to "চোখ", "eyes" to "চোখগুলো", "left" to "বাম", "right" to "ডান",
        "up" to "উপর", "down" to "নিচ", "new" to "নতুন", "big" to "বড়",
        "small" to "ছোট", "free" to "ফ্রি", "easy" to "সহজ", "ready" to "প্রস্তুত",
        "active" to "সক্রিয়", "i" to "আমি", "you" to "আপনি", "we" to "আমরা",
        "my" to "আমার", "your" to "আপনার", "is" to "হয়", "are" to "আছেন",
        "this" to "এটি", "that" to "ওটি", "and" to "এবং", "or" to "অথবা",
        "with" to "সাথে", "without" to "ছাড়া", "for" to "জন্য", "in" to "ভেতরে",
        "on" to "উপরে", "to" to "প্রতি", "from" to "থেকে",
    )

    private val bnToEnPhrases: Map<String, String> =
        enToBnPhrases.entries.associate { (en, bn) -> bn.replace("?", "") to en }

    private val bnToEnWords: Map<String, String> = buildMap {
        enToBnWords.forEach { (en, bn) ->
            if (!containsKey(bn)) put(bn, en)
        }
        put("আমি", "I")
        put("তুমি", "you")
        put("আপনি", "you")
        put("কেমন", "how")
        put("ভালো", "good")
        put("বাতাস", "air")
        put("স্বাগতম", "welcome")
        put("ধন্যবাদ", "thank you")
        put("বন্ধ", "close")
        put("চালু", "on")
        put("শুরু", "start")
        put("বাংলা", "Bangla")
        put("ইংরেজি", "English")
    }

    val quickEnPhrases = listOf(
        "Good morning",
        "Welcome to virtual reality",
        "Pinch to click",
        "Open cinema",
        "No controller needed",
        "How are you",
    )

    val quickBnPhrases = listOf(
        "সুপ্রভাত",
        "হাত দিয়ে কন্ট্রোল",
        "সিনেমা চালু করুন",
        "আমি বাংলাদেশকে ভালোবাসি",
        "খুবই স্মুথ",
    )

    fun translate(input: String, enToBn: Boolean): String {
        val cleaned = input.trim()
        if (cleaned.isEmpty()) return ""
        return if (enToBn) {
            val lower = cleaned.lowercase().trimEnd('.', '!', '?')
            enToBnPhrases[lower]?.let { return it }

            var partial = lower
            enToBnPhrases.forEach { (phrase, bn) ->
                if (partial.contains(phrase)) {
                    partial = partial.replace(phrase, bn)
                }
            }
            val tokens = partial.split(Regex("\\s+"))
            val translated = tokens.joinToString(" ") { raw ->
                val punct = raw.takeLastWhile { !it.isLetterOrDigit() && it.code < 0x0980 }
                val core = raw.removeSuffix(punct).lowercase()
                (enToBnWords[core] ?: raw.removeSuffix(punct)) + punct
            }
            translated
        } else {
            val noPunct = cleaned.trimEnd('।', '?', '!', '.')
            bnToEnPhrases[noPunct]?.let { return it.replaceFirstChar { c -> c.uppercase() } }
            val tokens = noPunct.split(Regex("\\s+"))
            tokens.joinToString(" ") { word ->
                bnToEnWords[word] ?: word
            }.replaceFirstChar { it.uppercase() }
        }
    }
}
