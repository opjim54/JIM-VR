package com.example.core

/**
 * Clean bilingual helper for all upgraded JIM-VR XR modules so English and বাংলা
 * stay 100% consistent without touching legacy AppStrings keys.
 */
object UiCopy {
    fun t(lang: AppLanguage, en: String, bn: String): String =
        if (lang == AppLanguage.BN) bn else en

    fun isBn(lang: AppLanguage): Boolean = lang == AppLanguage.BN

    fun destinationLabel(dest: VrDestination, lang: AppLanguage): String = when (dest) {
        VrDestination.LAUNCHER -> t(lang, "VR Home", "VR হোম")
        VrDestination.SETUP_WIZARD -> t(lang, "Setup Guide", "সেটআপ গাইড")
        VrDestination.APP_LIBRARY -> t(lang, "App Library", "অ্যাপ লাইব্রেরি")
        VrDestination.PLACES -> t(lang, "Places (20)", "প্লেসেস (২০)")
        VrDestination.IMMERSIVE_PLACE -> t(lang, "Immersive View", "ইমারসিভ ভিউ")
        VrDestination.FLOATING_ROOM -> t(lang, "Floating Apps", "ফ্লোটিং অ্যাপস")
        VrDestination.CINEMA -> t(lang, "VR Cinema", "VR সিনেমা")
        VrDestination.MEDIA_PLAYER -> t(lang, "Media Player", "মিডিয়া প্লেয়ার")
        VrDestination.VR_ARCADE -> t(lang, "VR Arcade", "VR আর্কেড")
        VrDestination.ARCADE_GAME -> t(lang, "Game", "গেম")
        VrDestination.KOPA_GAME -> t(lang, "Kopa Katana", "কোপা কাতানা")
        VrDestination.AIR_DRAW -> t(lang, "Air Draw 3D", "এয়ার ড্র 3D")
        VrDestination.MISSIONS -> t(lang, "Missions & XP", "মিশন ও XP")
        VrDestination.ONUBAD -> t(lang, "Onubad OCR", "অনুবাদ OCR")
        VrDestination.BROWSER -> t(lang, "WebXR Browser", "WebXR ব্রাউজার")
        VrDestination.YOUTUBE -> t(lang, "YouTube VR", "ইউটিউব VR")
        VrDestination.NOTES -> t(lang, "Notes", "নোটস")
        VrDestination.CALCULATOR -> t(lang, "Calculator", "ক্যালকুলেটর")
        VrDestination.PHOTOS -> t(lang, "Gallery", "গ্যালারি")
        VrDestination.TELEPROMPTER -> t(lang, "Teleprompter", "টেলিপ্রম্পটার")
        VrDestination.CLOCK -> t(lang, "Clock & Timer", "ঘড়ি ও টাইমার")
        VrDestination.CAMERA_APP -> t(lang, "VR Camera", "VR ক্যামেরা")
        VrDestination.FILE_MANAGER -> t(lang, "File Manager", "ফাইল ম্যানেজার")
        VrDestination.DOWNLOADS -> t(lang, "Downloads", "ডাউনলোডস")
        VrDestination.NOTIFICATIONS -> t(lang, "Notifications", "নোটিফিকেশন")
        VrDestination.RECORDING_DASHBOARD -> t(lang, "Recording Studio", "রেকর্ডিং স্টুডিও")
        VrDestination.CALIBRATION_CENTER -> t(lang, "Calibration", "ক্যালিব্রেশন")
        VrDestination.DEVICE_INFO -> t(lang, "Device Info", "ডিভাইস তথ্য")
        VrDestination.COMPANION_CONTROLLER -> t(lang, "Phone Remote", "ফোন রিমোট")
        VrDestination.HAND_GUIDE -> t(lang, "Hand Tracking", "হ্যান্ড ট্র্যাকিং")
        VrDestination.SETTINGS -> t(lang, "Settings", "সেটিংস")
    }
}
