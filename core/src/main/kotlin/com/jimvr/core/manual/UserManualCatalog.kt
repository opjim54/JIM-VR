package com.jimvr.core.manual

import kotlinx.serialization.Serializable

@Serializable
enum class ManualSectionGroup(val labelEn: String, val labelBn: String) {
    BASICS("Getting Started & Optics", "শুরু ও অপটিক্স"),
    INTERACTION("Tracking & Gestures", "ট্র্যাকিং ও জেসচার"),
    WORKSPACE("Windows, Phone Apps & Link", "উইন্ডো, ফোন অ্যাপ ও লিংক"),
    EXPERIENCES("Places, Cinema & Arcade", "প্লেস, সিনেমা ও আর্কেড"),
    MEDIA_SYSTEM("Audio, Recording & System", "অডিও, রেকর্ডিং ও সিস্টেম")
}

@Serializable
data class ManualGuide(
    val id: String,
    val number: Int,
    val group: ManualSectionGroup,
    val titleEn: String,
    val titleBn: String,
    val summaryEn: String,
    val summaryBn: String,
    val whenToUseEn: String,
    val whenToUseBn: String,
    val stepsEn: List<String>,
    val stepsBn: List<String>,
    val controlsEn: String,
    val controlsBn: String,
    val exampleEn: String,
    val exampleBn: String,
    val mistakesEn: String,
    val mistakesBn: String,
    val requirementsEn: String,
    val requirementsBn: String,
    val contextKey: String
)

/**
 * Complete offline searchable bilingual USER MANUAL containing all 27 required guides
 * (Part 23E). Every documented step, button, gesture, and hardware caveat matches
 * the actual clean-slate JIM-VR implementation.
 */
object UserManualCatalog {
    val all: List<ManualGuide> = listOf(
        ManualGuide(
            "getting_started", 1, ManualSectionGroup.BASICS,
            "Getting Started with JIM-VR", "JIM-VR দিয়ে শুরু করুন",
            "Learn how JIM-VR turns your Android phone into a spatial VR/XR workspace with or without a VR headset.",
            "আপনার সাধারণ অ্যান্ড্রয়েড ফোনকে কীভাবে ভিআর বক্সসহ বা ছাড়াই স্প্যাশাল ভিআর প্ল্যাটফর্মে পরিণত করবেন তা শিখুন।",
            "Use this guide right after installing JIM-VR for the first time.",
            "প্রথমবার JIM-VR ইনস্টল করার পরপরই এই গাইডটি দেখুন।",
            listOf(
                "Open JIM-VR and choose English or বাংলা on the Welcome screen.",
                "Review your automatic Device Compatibility Scan to see which VR features your phone supports.",
                "Pick your VR headset model (or choose Phone-in-Hand mode if you do not have a headset yet).",
                "Tap Enter Spatial VR from Home anytime to launch the 360° stereo workspace."
            ),
            listOf(
                "JIM-VR খুলে স্বাগত পর্দা থেকে English অথবা বাংলা ভাষা নির্বাচন করুন।",
                "স্বয়ংক্রিয় ডিভাইস কম্প্যাটিবিলিটি স্ক্যান দেখে জেনে নিন আপনার ফোনে কোন ফিচারগুলো চলবে।",
                "আপনার ভিআর বক্স মডেল বেছে নিন (ভিআর বক্স না থাকলে হাতে ধরে ব্যবহার মোড বেছে নিন)।",
                "হোম থেকে 'স্প্যাশাল ভিআর শুরু করুন' ট্যাপ করে ৩৬০° ওয়ার্কস্পেসে প্রবেশ করুন।"
            ),
            "Language Switch Pill · Guided Setup Wizard · Enter VR Button",
            "ভাষা পরিবর্তন বাটন · গাইডেড সেটআপ উইজার্ড · ভিআর চালু বাটন",
            "First-time user with a Shinecon G10: select Bangla, pick Shinecon G10 in Setup, then tap Enter VR.",
            "উদাহরণ: Shinecon G10 ব্যবহারকারী বাংলা বেছে নিয়ে সেটআপে Shinecon G10 নির্বাচন করে ভিআর শুরু করবেন।",
            "Skipping calibration or leaving the VR Box front camera cover closed blocks hand tracking.",
            "ক্যালিব্রেশন বাদ দেওয়া বা ভিআর বক্সের ক্যামেরা ঢাকনা বন্ধ রাখলে হ্যান্ড ট্র্যাকিং কাজ করবে না।",
            "Android 7.0+ (API 24+). No root or Shizuku required for core VR.",
            "অ্যান্ড্রয়েড ৭.০+ (API 24+)। মূল ভিআর ব্যবহারে রুট বা Shizuku লাগে না।",
            "onboarding"
        ),
        ManualGuide(
            "home_navigation", 2, ManualSectionGroup.BASICS,
            "Home Screen and Navigation", "হোম স্ক্রিন ও নেভিগেশন",
            "Navigate the JIM-VR Universal Navigator, Top Telemetry Pill, Bottom Spatial Dock, Search, Favorites, and Quick Settings.",
            "JIM-VR ইউনিভার্সাল নেভিগেটর, স্ট্যাটাস পিল, বটম ডক, সার্চ, ফেভারিট এবং কুইক সেটিংস ব্যবহারের নিয়ম।",
            "Use whenever switching between Places, Cinema, Arcade, Phone Apps, Recording, or Manual.",
            "প্লেস, সিনেমা, আর্কেড, ফোন অ্যাপ, রেকর্ডিং বা ম্যানুয়ালে যেতে এটি ব্যবহার করুন।",
            listOf(
                "Check the Top Status Pill for live time, battery %, phone temperature, and active tracking mode.",
                "Use the Bottom Spatial Dock to jump directly to Home, Apps, Places, Cinema, Arcade, Windows, or Manual.",
                "Tap Quick Settings (sliders icon) to toggle SBS Stereo, Hand Tracking, Spatial Audio, or Language instantly.",
                "Use the Search bar or microphone button to find any app, game, place, or manual guide."
            ),
            listOf(
                "ওপরের স্ট্যাটাস পিলে সময়, ব্যাটারি %, তাপমাত্রা ও ট্র্যাকিং মোড দেখুন।",
                "নিচের স্প্যাশাল ডক থেকে সরাসরি হোম, অ্যাপস, প্লেস, সিনেমা, আর্কেড, উইন্ডো বা ম্যানুয়ালে যান।",
                "কুইক সেটিংস আইকনে ট্যাপ করে SBS মোড, হ্যান্ড ট্র্যাকিং, অডিও বা ভাষা তাৎক্ষণিক বদলান।",
                "সার্চ বার বা মাইক বাটন দিয়ে যেকোনো অ্যাপ, গেম, প্লেস বা গাইড খুঁজুন।"
            ),
            "Bottom Spatial Dock · Top Telemetry Pill · Quick Settings · Voice Search",
            "বটম স্প্যাশাল ডক · টপ স্ট্যাটাস পিল · কুইক সেটিংস · ভয়েস সার্চ",
            "Tap Quick Settings → toggle Language to বাংলা → every screen updates immediately without losing open windows.",
            "উদাহরণ: কুইক সেটিংস খুলে বাংলা সিলেক্ট করলে খোলা উইন্ডো না হারিয়েই পুরো অ্যাপ বাংলা হয়ে যাবে।",
            "Confusing 2D Companion Mode with Immersive VR Mode—tap the glowing 'Enter Spatial VR' CTA when inserting the phone into a headset.",
            "২ডি মোডকে ভিআর মোড ভাববেন না—ফোন হেডসেটে ঢোকানোর আগে 'স্প্যাশাল ভিআর শুরু করুন' চাপুন।",
            "Works on all supported Android phones in portrait or landscape.",
            "সব সমর্থিত অ্যান্ড্রয়েড ফোনে পোর্ট্রেট ও ল্যান্ডস্কেপ উভয় মোডে কাজ করে।",
            "home"
        ),
        ManualGuide(
            "vr_box_setup", 3, ManualSectionGroup.BASICS,
            "Connecting and Using a VR Box", "ভিআর বক্স সংযোগ ও ব্যবহার",
            "Properly mount your smartphone inside Cardboard, VR Box, Shinecon, BOBOVR, Gear VR, or Daydream viewers.",
            "Cardboard, VR Box, Shinecon, BOBOVR বা অন্যান্য হেডসেটে সঠিকভাবে ফোন বসানোর নিয়ম।",
            "Follow before starting stereo VR viewing sessions.",
            "স্টেরিও ভিআর দেখার আগে এটি অনুসরণ করুন।",
            listOf(
                "Clean both headset lenses and your phone screen with a soft cloth.",
                "Slide open or remove the front visor flap so your phone's rear camera has an unobstructed view (needed for hand tracking & passthrough).",
                "Tap Enter Spatial VR in JIM-VR so the screen locks cleanly to landscape stereo view.",
                "Align the white vertical center line on the screen with the center divider inside your VR Box tray and close it securely."
            ),
            listOf(
                "নরম কাপড় দিয়ে হেডসেটের লেন্স ও ফোনের স্ক্রিন পরিষ্কার করুন।",
                "হ্যান্ড ট্র্যাকিং ও পাসথ্রু ব্যবহারের জন্য ভিআর বক্সের সামনের ক্যামেরা ঢাকনা খুলে রাখুন।",
                "JIM-VR-এ 'স্প্যাশাল ভিআর' চালু করুন যাতে স্ক্রিন ল্যান্ডস্কেপ স্টেরিও মোডে সেট হয়।",
                "স্ক্রিনের মাঝের সাদা দাগটি ভিআর বক্সের মাঝের বিভাজকের সাথে মিলিয়ে ফোনটি বসান।"
            ),
            "Enter Spatial VR · Landscape Center Alignment Line",
            "স্প্যাশাল ভিআর বাটন · সেন্টার অ্যালাইনমেন্ট লাইন",
            "On a VR Shinecon G10, remove the magnetic front plate so the rear camera sees your hands cleanly.",
            "উদাহরণ: Shinecon G10-এর সামনের ম্যাগনেটিক ঢাকনা খুলে রাখলে পেছনের ক্যামেরা স্পষ্ট হাত দেখতে পায়।",
            "Placing the phone off-center causes double vision or eye strain; re-align using the center divider line.",
            "ফোন একপাশে সরে গেলে চোখ ব্যথা বা ডাবল ছবি হতে পারে; মাঝের দাগ মিলিয়ে বসান।",
            "Any phone-compatible VR viewer; optional Bluetooth controller if visor covers camera.",
            "যেকোনো ফোন ভিআর বক্স; ক্যামেরা ঢাকা থাকলে ব্লুটুথ কন্ট্রোলার ব্যবহার করুন।",
            "calibration"
        ),
        ManualGuide(
            "lens_calibration", 4, ManualSectionGroup.BASICS,
            "Headset and Lens Calibration", "হেডসেট ও লেন্স ক্যালিব্রেশন",
            "Match JIM-VR's optical k1/k2 barrel distortion, IPD, FOV, and chromatic correction to your exact headset.",
            "আপনার ভিআর বক্সের সাথে k1/k2 ব্যারেল ডিস্টর্শন, IPD, FOV এবং কালার অ্যালাইনমেন্ট সঠিকভাবে মিলিয়ে নিন।",
            "Use whenever image edges look curved, blurry, or cause eye fatigue.",
            "ছবির কিনারা বাঁকা, ঝাপসা বা চোখে চাপ মনে হলে এটি ব্যবহার করুন।",
            listOf(
                "Open Calibration Center from Home or Settings.",
                "Search and select your headset from the 46 built-in presets (e.g., VR Box 2.0, Shinecon G10, BOBOVR Z4, Cardboard v2).",
                "Fine-tune IPD (54–74 mm) until the test crosshairs merge effortlessly into one sharp image.",
                "Adjust Barrel Distortion and Chromatic Correction sliders if edges show color fringing, then tap Save."
            ),
            listOf(
                "হোম বা সেটিংস থেকে ক্যালিব্রেশন সেন্টার খুলুন।",
                "৪৬টি প্রিসেট থেকে আপনার হেডসেট খুঁজুন (যেমন VR Box 2.0, Shinecon G10, BOBOVR Z4)।",
                "IPD স্লাইডার (৫৪–৭৪ মিমি) এমনভাবে সেট করুন যেন ক্রসহেয়ার একটি স্পষ্ট ছবিতে মিলে যায়।",
                "কিনারায় রঙের দাগ থাকলে ব্যারেল ডিস্টর্শন ও ক্রোম্যাটিক কারেকশন ঠিক করে সেভ করুন।"
            ),
            "Preset Picker (46 Viewers) · IPD / FOV / Barrel / Chromatic Sliders · Test Pattern",
            "৪৬টি হেডসেট প্রিসেট · IPD / FOV / ব্যারেল / ক্রোম্যাটিক স্লাইডার · টেস্ট প্যাটার্ন",
            "If you wear glasses or feel eyes crossing, increase IPD by 2 mm steps while checking the stereo grid.",
            "উদাহরণ: চোখে চাপ লাগলে স্টেরিও গ্রিড দেখতে দেখতে IPD ২ মিমি করে বাড়ান।",
            "Setting distortion too high shrinks the field of view unnecessarily—start with your headset preset first.",
            "ডিস্টর্শন অতিরিক্ত বাড়ালে দেখার ক্ষেত্র ছোট হয়ে যায়—আগে সঠিক প্রিসেট বেছে নিন।",
            "Works on all Android 7.0+ devices via JIM-VR's OpenGL ES 3.0 optical shader.",
            "অ্যান্ড্রয়েড ৭.০+ সব ফোনে OpenGL ES 3.0 অপটিক্যাল শেডারের মাধ্যমে কাজ করে।",
            "calibration"
        ),
        ManualGuide(
            "sbs_mode", 5, ManualSectionGroup.BASICS,
            "Understanding SBS Mode", "SBS মোড বোঝা ও ব্যবহার",
            "Learn the difference between Side-by-Side (SBS) Stereo VR mode and Mono Phone-in-Hand mode.",
            "সাইড-বাই-সাইড (SBS) স্টেরিও ভিআর মোড এবং মনো হ্যান্ডহেল্ড মোডের পার্থক্য জানুন।",
            "Switch to SBS when using a VR Box; switch to Mono when exploring 360° scenes in your hands.",
            "ভিআর বক্সে ব্যবহারের সময় SBS চালু রাখুন; হাতে ফোন ধরে দেখতে মনো মোড ব্যবহার করুন।",
            listOf(
                "Open Quick Settings or the Spatial VR toolbar.",
                "Toggle SBS Stereo ON to render calibrated left-eye and right-eye views with real lens warp.",
                "Toggle SBS Stereo OFF (Mono Mode) to view a full-screen 360° scene without lenses."
            ),
            listOf(
                "কুইক সেটিংস বা স্প্যাশাল ভিআর টুলবার খুলুন।",
                "ভিআর বক্সের জন্য SBS স্টেরিও চালু (ON) করুন—বাম ও ডান চোখের ক্যালিব্রেটেড ছবি দেখাবে।",
                "হেডসেট ছাড়া পূর্ণ স্ক্রিনে ৩৬০° পরিবেশ দেখতে SBS বন্ধ (Mono মোড) করুন।"
            ),
            "SBS / Mono Toggle · Hardware Back Button to Exit VR",
            "SBS / মনো টগল · ভিআর থেকে বের হতে ব্যাক বাটন",
            "Preview any of the 26 Places in Mono Mode first, then flip SBS ON before placing your phone in the VR Box.",
            "উদাহরণ: আগে মনো মোডে প্লেস দেখে পছন্দ করুন, তারপর SBS চালু করে ভিআর বক্সে বসান।",
            "Watching SBS mode without lenses shows two split images—this is completely normal for VR optics.",
            "লেন্স ছাড়া SBS মোডে দুটি আলাদা ছবি দেখাবে—এটি ভিআর অপটিক্সের স্বাভাবিক নিয়ম।",
            "OpenGL ES 3.0 device (standard on all Android 7.0+ phones).",
            "OpenGL ES 3.0 সমর্থিত অ্যান্ড্রয়েড ৭.০+ ফোন।",
            "home"
        ),
        ManualGuide(
            "head_tracking", 6, ManualSectionGroup.INTERACTION,
            "Head Tracking and Center View", "হেড ট্র্যাকিং ও সেন্টার ভিউ",
            "Understand how JIM-VR selects 6DoF (ARCore), 3DoF (Gyroscope), or No-Gyro visual tracking, and how to recenter.",
            "JIM-VR কীভাবে 6DoF (ARCore), 3DoF (Gyroscope) বা নো-জাইরো ট্র্যাকিং ব্যবহার করে এবং কীভাবে ভিউ সেন্টার করবেন।",
            "Use Recenter whenever floating menus sit off to the side or after changing seating direction.",
            "মেনু একপাশে সরে গেলে বা বসার দিক পরিবর্তন করলে সেন্টার ভিউ ব্যবহার করুন।",
            listOf(
                "Check the Top Status Pill to confirm your active mode: 6DoF (ARCore), 3DoF (Gyro), or No-Gyro Visual.",
                "Look straight ahead comfortably in the direction you want as 'forward'.",
                "Tap Recenter (crosshair icon), press Volume Down, or say 'Recenter' via Voice Commands.",
                "In Settings → Tracking, enable ARCore 6DoF if your phone supports Google Play Services for AR."
            ),
            listOf(
                "ওপরের স্ট্যাটাস পিলে আপনার সক্রিয় মোড দেখুন: 6DoF (ARCore), 3DoF (Gyro), বা No-Gyro।",
                "আপনি যেদিকে মুখ করে আরামে বসতে চান সেদিকে সোজা তাকান।",
                "Recenter আইকন চাপুন, ভলিউম ডাউন চাপুন অথবা ভয়েসে 'সেন্টার' বলুন।",
                "ফোনে ARCore থাকলে সেটিংস → ট্র্যাকিং থেকে 6DoF চালু করতে পারেন।"
            ),
            "Recenter Crosshair · Volume Down Shortcut · ARCore 6DoF Toggle",
            "সেন্টার ভিউ আইকন · ভলিউম ডাউন শর্টকাট · ARCore 6DoF টগল",
            "Sitting in bed looking slightly upward? Look comfortably straight, tap Recenter, and the workspace aligns to you.",
            "উদাহরণ: বিছানায় হেলান দিয়ে আরামদায়ক দিকে তাকিয়ে Recenter চাপলে পুরো ওয়ার্কস্পেস সামনে চলে আসবে।",
            "Phones without a hardware gyroscope use camera/accelerometer fallback and cannot deliver full 6DoF positional movement.",
            "জাইরোস্কোপহীন ফোনে ক্যামেরা ও অ্যাক্সেলেরোমিটার ফলব্যাক চলে, এতে আসল 6DoF পজিশন ট্র্যাকিং সম্ভব নয়।",
            "Gyroscope recommended for smooth 3DoF; ARCore + uncovered rear camera for 6DoF.",
            "মসৃণ 3DoF-এর জন্য জাইরোস্কোপ এবং 6DoF-এর জন্য ARCore ও খোলা ব্যাক ক্যামেরা প্রয়োজন।",
            "calibration"
        ),
        ManualGuide(
            "gaze_controls", 7, ManualSectionGroup.INTERACTION,
            "Gaze Controls", "গেজ (দৃষ্টি) কন্ট্রোল",
            "Aim at any button or card simply by looking at it and click automatically via the smooth dwell ring.",
            "হাত বা কন্ট্রোলার ছাড়াই কেবল তাকিয়ে থেকে যেকোনো বাটন ক্লিক করার পদ্ধতি।",
            "Ideal when your VR Box covers the rear camera or you want effortless hands-free navigation.",
            "ভিআর বক্সের ক্যামেরা ঢাকা থাকলে বা হাত ব্যবহার না করেই চালাতে এটি সেরা।",
            listOf(
                "Enable Gaze Dwell Selection in Settings → Controls (or Quick Settings).",
                "Turn your head so the center circular reticle rests on any button or icon.",
                "Hold steady for ~1 second while the cyan progress ring fills completely to trigger a click.",
                "You can also click immediately while looking at a target by pressing Volume Up or a headset button."
            ),
            listOf(
                "সেটিংস → কন্ট্রোল (বা কুইক সেটিংস) থেকে গেজ ডুয়েল সিলেকশন চালু করুন।",
                "মাথা ঘুরিয়ে মাঝের বৃত্তাকার রেটিকলটি পছন্দের বাটনের ওপর রাখুন।",
                "প্রায় ১ সেকেন্ড স্থির থাকুন—সায়ান রিং পূর্ণ হলেই স্বয়ংক্রিয় ক্লিক হয়ে যাবে।",
                "তাকিয়ে থাকা অবস্থায় ভলিউম আপ বা হেডসেট বাটন চাপলেও তাৎক্ষণিক ক্লিক হবে।"
            ),
            "Center Gaze Reticle · Dwell Fill Ring · Volume Up Instant Click",
            "মাঝের গেজ রেটিকল · ডুয়েল প্রগ্রেস রিং · ভলিউম আপ ক্লিক",
            "Look at the Cinema card until the cyan circle completes, and Cinema launches completely hands-free.",
            "উদাহরণ: সিনেমা কার্ডের দিকে ১ সেকেন্ড তাকিয়ে থাকলে হাত ছাড়াই সিনেমা খুলে যাবে।",
            "Moving your head off the button before the ring completes cancels the click cleanly to prevent mistakes.",
            "রিং পূর্ণ হওয়ার আগে মাথা সরিয়ে নিলে ক্লিক বাতিল হবে, ফলে ভুল ক্লিক হয় না।",
            "Works on every Android phone with zero camera permission required.",
            "ক্যামেরা পারমিশন ছাড়াই সব অ্যান্ড্রয়েড ফোনে কাজ করে।",
            "settings"
        ),
        ManualGuide(
            "hand_tracking_setup", 8, ManualSectionGroup.INTERACTION,
            "Hand Tracking and Camera Setup", "হ্যান্ড ট্র্যাকিং ও ক্যামেরা সেটআপ",
            "Configure your phone's rear camera for responsive real-time hand and finger tracking.",
            "সঠিক ও দ্রুত হ্যান্ড ও ফিঙ্গার ট্র্যাকিংয়ের জন্য ফোনের ক্যামেরা প্রস্তুত করুন।",
            "Use before navigating or grabbing floating windows with bare hands.",
            "খালি হাতে জানালা ধরা ও বাটন ক্লিক করার আগে এটি সেটআপ করুন।",
            listOf(
                "Remove or open the front camera cover on your VR Box so the rear lens sees clearly ahead.",
                "Ensure your room has even lighting (avoid pointing directly at a bright bulb or sitting in pitch darkness).",
                "Grant Camera permission when JIM-VR explains why it is needed.",
                "Hold your hand 25–55 cm in front of the camera inside the Calibration Center preview until the tracking indicator turns green."
            ),
            listOf(
                "ভিআর বক্সের সামনের ক্যামেরা ঢাকনা খুলুন যাতে পেছনের ক্যামেরা স্পষ্ট দেখতে পায়।",
                "ঘরে পর্যাপ্ত সমান আলো রাখুন (সরাসরি উজ্জ্বল বাল্ব বা ঘন অন্ধকার এড়িয়ে চলুন)।",
                "ব্যাখ্যা দেখে JIM-VR-কে ক্যামেরা পারমিশন দিন।",
                "ক্যালিব্রেশন সেন্টারে ক্যামেরার ২৫–৫৫ সেমি সামনে হাত ধরুন যতক্ষণ না ট্র্যাকিং সবুজ হয়।"
            ),
            "Camera Permission · Hand Sensitivity Slider · GPU/CPU Auto Accelerator",
            "ক্যামেরা পারমিশন · হ্যান্ড সেন্সিটিভিটি স্লাইডার · অটো GPU/CPU ত্বরণ",
            "Check Calibration Center → Hand Tracking to test live pinch detection and adjust sensitivity.",
            "উদাহরণ: ক্যালিব্রেশন সেন্টারের হ্যান্ড টেস্টে গিয়ে পিন্চ পরীক্ষা করে সেন্সিটিভিটি ঠিক করুন।",
            "Remember: one phone camera has a narrower field of view than a multi-camera Quest headset—keep hands centered within view.",
            "মনে রাখবেন: একটি ফোন ক্যামেরার ক্ষেত্র মাল্টি-ক্যামেরা কোয়েস্ট হেডসেটের চেয়ে ছোট—হাত মাঝামাঝি রাখুন।",
            "Working rear camera, ≥3 GB RAM recommended, well-lit room, uncovered VR Box front.",
            "সচল ব্যাক ক্যামেরা, ৩ জিবি+ র‍্যাম, ভালো আলো এবং খোলা ক্যামেরা কভার।",
            "calibration"
        ),
        ManualGuide(
            "hand_gestures", 9, ManualSectionGroup.INTERACTION,
            "Pinch, Poke, Grab, Drag and Scroll Gestures", "পিন্চ, পোক, গ্র্যাব, ড্র্যাগ ও স্ক্রল জেসচার",
            "Master all intuitive JIM-VR bare-hand gestures with built-in anti-jitter and safe release.",
            "অ্যান্টি-জিটার ও নিরাপদ রিলিজসহ JIM-VR-এর সব সহজ হ্যান্ড জেসচার শিখুন।",
            "Reference anytime while interacting with floating menus, windows, or games.",
            "মেনু, ভাসমান জানালা বা গেম খেলার সময় যেকোনো মুহূর্তে এটি দেখে নিন।",
            listOf(
                "PINCH: Lightly touch thumb tip and index fingertip together to click any targeted control.",
                "INDEX POKE: Extend only your index finger and tap forward gently on nearby buttons or keys.",
                "PALM MENU: Turn your open palm toward the camera for ~0.5 seconds to summon the Universal Floating Menu.",
                "PINCH & DRAG: Pinch a window's bottom handle bar and move your hand smoothly to reposition it.",
                "TWO-HAND RESIZE: Pinch with both hands on a window and spread/bring hands together to resize.",
                "SCROLL & SAFE RELEASE: Pinch and glide vertically to scroll; open fingers (or lower hand) to release cleanly—objects never stay stuck if tracking drops."
            ),
            listOf(
                "পিন্চ (PINCH): বুড়ো আঙুল ও তর্জনীর মাথা একসাথে ছুঁইয়ে যেকোনো বাটন ক্লিক করুন।",
                "ইন্ডেক্স পোক (POKE): শুধু তর্জনী সোজা করে কাছের বাটন বা কীবোর্ডে আলতো টোকা দিন।",
                "পাম মেনু (PALM MENU): খোলা হাতের তালু ক্যামেরার দিকে ০.৫ সেকেন্ড ধরে রাখলে মূল মেনু খুলবে।",
                "পিন্চ ও ড্র্যাগ: জানালার নিচের বারে পিন্চ করে ধরে হাত সরিয়ে জানালা স্থানান্তর করুন।",
                "দুই হাতে রিসাইজ: দুই হাতে পিন্চ করে কাছে বা দূরে নিয়ে জানালার আকার ছোট-বড় করুন।",
                "স্ক্রল ও রিলিজ: পিন্চ ধরে ওপরে-নিচে নিলে স্ক্রল হবে; হাত সরালে বা আঙুল ছাড়লে নিরাপদে ছেড়ে দেবে।"
            ),
            "Pinch · Index Poke · Palm Hold · Pinch-Drag · Two-Hand Spread · Vertical Scroll",
            "পিন্চ · ইন্ডেক্স পোক · পাম মেনু · ড্র্যাগ · দুই হাতে রিসাইজ · স্ক্রল",
            "Aim at the Browser window's bottom white bar, pinch and move left, then release to dock it beside Notes.",
            "উদাহরণ: ব্রাউজার জানালার নিচের বারে পিন্চ করে বামে সরিয়ে ছেড়ে দিলে নোটসের পাশে সাজানো যাবে।",
            "Making a tight fist will NOT click—JIM-VR's fist guard blocks accidental clicks during normal movement.",
            "মুষ্টিবদ্ধ হাত ভুল ক্লিক করবে না—ফিস্ট গার্ড সাধারণ হাত নাড়ানোকে ক্লিক থেকে আলাদা রাখে।",
            "Camera hand tracking enabled; lighting clear enough for MediaPipe landmark detection.",
            "হ্যান্ড ট্র্যাকিং চালু এবং পর্যাপ্ত আলো থাকতে হবে।",
            "home"
        ),
        ManualGuide(
            "floating_windows", 10, ManualSectionGroup.WORKSPACE,
            "Using Floating Windows", "ভাসমান উইন্ডো ব্যবহার",
            "Arrange, resize, pin, attach, minimize, maximize, and persist multiple spatial windows simultaneously.",
            "একাধিক ভাসমান জানালা সাজানো, ছোট-বড় করা, পিন করা, মিনিমাইজ ও সেভ করার নিয়ম।",
            "Use for multitasking—such as watching a video while taking Notes or browsing the web.",
            "ভিডিও দেখার পাশাপাশি নোট নেওয়া বা ব্রাউজিং করার মতো মাল্টিটাস্কিংয়ে ব্যবহার করুন।",
            listOf(
                "Open Window Manager from the Bottom Dock to inspect all active spatial windows.",
                "Choose a layout preset: Single, Dual, Triple (curved arc), Stacked, Cinema, or Custom.",
                "Use each window's bottom Control Bar to Move, Resize (-/+), Minimize, Maximize, or Close.",
                "Tap the Anchor icon to switch between World-Pinned, Wall-Attached, Desk-Attached, or Head-Following mode.",
                "Your window positions save automatically and restore cleanly on your next launch."
            ),
            listOf(
                "বটম ডক থেকে উইন্ডো ম্যানেজার খুলে সব খোলা জানালা দেখুন।",
                "পছন্দের লেআউট বেছে নিন: সিঙ্গেল, ডুয়াল, ট্রিপল, স্ট্যাকড, সিনেমা বা কাস্টম।",
                "প্রতিটি জানালার নিচের কন্ট্রোল বার দিয়ে সরানো, আকার বদলানো, মিনিমাইজ, ম্যাক্সিমাইজ বা বন্ধ করুন।",
                "অ্যাংকর আইকন দিয়ে ওয়ার্ল্ড-পিন, দেয়াল, টেবিল বা হেড-ফলো মোড বেছে নিন।",
                "আপনার সাজানো লেআউট স্বয়ংক্রিয়ভাবে সংরক্ষিত হয় এবং পরের বার আবার ফিরে আসে।"
            ),
            "Layout Presets · Window Control Bar · Anchor Toggle · Hide All Toggle",
            "লেআউট প্রিসেট · উইন্ডো কন্ট্রোল বার · অ্যাংকর টগল · হাইড অল",
            "Select Dual Layout to place Spatial Browser on the left and Notes on the right at comfortable reading distance.",
            "উদাহরণ: ডুয়াল লেআউট বেছে বামে ব্রাউজার এবং ডানে নোটস রেখে একসাথে কাজ করুন।",
            "Remember that JIM-VR's Spatial Window Manager organizes apps inside JIM-VR's workspace—not Android's OS-level desktop window server.",
            "মনে রাখবেন: এটি JIM-VR-এর নিজস্ব স্প্যাশাল ওয়ার্কস্পেস উইন্ডো ম্যানেজার, অ্যান্ড্রয়েড ওএস ডেস্কটপ নয়।",
            "Available on all Android 7.0+ phones with zero Shizuku required.",
            "Shizuku ছাড়াই সব অ্যান্ড্রয়েড ৭.০+ ফোনে কাজ করে।",
            "windows"
        ),
        ManualGuide(
            "phone_apps", 11, ManualSectionGroup.WORKSPACE,
            "Opening and Managing Phone Applications", "ফোনের অ্যাপ খোলা ও পরিচালনা",
            "Understand how JIM-VR opens installed Android apps via Native Spatial Apps, Web Spatial Windows, Optional Shizuku Mode, Phone Link, or External Launch.",
            "নেটিভ স্প্যাশাল অ্যাপ, ওয়েব উইন্ডো, ঐচ্ছিক Shizuku মোড, ফোন লিংক বা এক্সটার্নাল লঞ্চের মাধ্যমে ফোনের অ্যাপ চালানোর নিয়ম।",
            "Use whenever you want to access YouTube, Chrome, WhatsApp, Messenger, Facebook, Instagram, Telegram, or other phone apps.",
            "ইউটিউব, ক্রোম, হোয়াটসঅ্যাপ, মেসেঞ্জার, ফেসবুক, ইনস্টাগ্রাম বা অন্য ফোনের অ্যাপ ব্যবহারে এটি দেখুন।",
            listOf(
                "Open App Library from the Dock; use Folders, Favorites, Recent Apps, or Search to find any app.",
                "Native JIM-VR apps (Browser, Media, Gallery, Files, Notes, Calculator, Calendar, Clock, Camera OCR, Music, Drawing) always open directly in floating spatial windows.",
                "Popular web-enabled apps (YouTube, WhatsApp Web, Telegram Web, Instagram, Facebook, Messenger) offer one-tap Spatial Web Windows with ZERO Shizuku.",
                "For advanced direct third-party app embedding (Android 11+, best Android 13+), optionally enable Advanced Shizuku Mode via the built-in Setup Wizard.",
                "Protected DRM/banking apps cannot be captured by Android security rules and open safely externally with a quick return back to JIM-VR."
            ),
            listOf(
                "ডক থেকে অ্যাপ লাইব্রেরি খুলুন; ফোল্ডার, ফেভারিট, রিসেন্ট বা সার্চ ব্যবহার করে অ্যাপ খুঁজুন।",
                "JIM-VR-এর নিজস্ব অ্যাপগুলো (ব্রাউজার, মিডিয়া, গ্যালারি, ফাইল, নোটস, ক্যালকুলেটর, ঘড়ি, OCR) সবসময় সরাসরি ভাসমান জানালায় খোলে।",
                "ইউটিউব, হোয়াটসঅ্যাপ ওয়েব, টেলিগ্রাম ওয়েব, ফেসবুক ও ইনস্টাগ্রাম Shizuku ছাড়াই স্প্যাশাল ওয়েব জানালায় চলে।",
                "তৃতীয় পক্ষের অ্যাপ সরাসরি এম্বেড করতে চাইলে সেটআপ উইজার্ড দিয়ে ঐচ্ছিক Shizuku মোড চালু করতে পারেন (অ্যান্ড্রয়েড ১১+)।",
                "ব্যাংকিং ও DRM সুরক্ষিত অ্যাপ অ্যান্ড্রয়েডের নিরাপত্তার কারণে বাইরে খুলবে এবং সহজেই JIM-VR-এ ফিরে আসা যাবে।"
            ),
            "App Library · Create Folder · Compatibility Badge · Optional Shizuku Wizard",
            "অ্যাপ লাইব্রেরি · ফোল্ডার তৈরি · কম্প্যাটিবিলিটি ব্যাজ · ঐচ্ছিক Shizuku উইজার্ড",
            "Tap YouTube → choose 'Open in Spatial Window' to watch right inside your virtual room without Shizuku.",
            "উদাহরণ: ইউটিউবে ট্যাপ করে 'স্প্যাশাল জানালায় খুলুন' চাপলে Shizuku ছাড়াই রুমে ভিডিও দেখা যাবে।",
            "If an embedded app shows a black screen, that app enforces Android FLAG_SECURE/DRM protection—use External Launch instead.",
            "কোনো এম্বেড করা অ্যাপ কালো দেখালে সেটি Android DRM/FLAG_SECURE সুরক্ষিত—এক্ষেত্রে এক্সটার্নাল লঞ্চ ব্যবহার করুন।",
            "Zero-Shizuku works everywhere. Optional Shizuku Mode requires Shizuku app + Wireless Debugging (Android 11+).",
            "Shizuku ছাড়াই সব ফোনে চলে। ঐচ্ছিক Shizuku মোডের জন্য Shizuku অ্যাপ ও ওয়্যারলেস ডিবাগিং লাগবে।",
            "apps"
        ),
        ManualGuide(
            "phone_link", 12, ManualSectionGroup.WORKSPACE,
            "Phone Link and Device Pairing", "ফোন লিংক ও ডিভাইস পেয়ারিং",
            "Stream a second Android phone's live screen over local Wi-Fi or USB into a resizable floating JIM-VR window.",
            "লোকাল ওয়াই-ফাই বা ইউএসবি-র মাধ্যমে দ্বিতীয় একটি অ্যান্ড্রয়েড ফোনের স্ক্রিন JIM-VR-এর ভাসমান জানালায় দেখুন।",
            "Use when you want to view WhatsApp, social feeds, or apps from a second phone inside VR without Shizuku.",
            "Shizuku ছাড়াই অন্য একটি ফোনের অ্যাপ ভিআর-এর ভেতরে বড় পর্দায় দেখতে এটি ব্যবহার করুন।",
            listOf(
                "Install JIM-VR on both Android phones and connect them to the same Wi-Fi router (or link via USB ADB forward).",
                "On the VR Headset phone, open Phone Link → VR Receiver Mode and note the displayed LAN IP and 4-digit Pairing PIN.",
                "On the second phone, open Phone Link → Companion Sender Mode, enter the IP and PIN, and approve Android's Screen Capture consent prompt.",
                "The second phone's screen appears inside a resizable portrait/landscape floating JIM-VR window with reconnect controls."
            ),
            listOf(
                "দুটি অ্যান্ড্রয়েড ফোনেই JIM-VR ইনস্টল করুন এবং একই ওয়াই-ফাই নেটওয়ার্কে যুক্ত করুন।",
                "ভিআর হেডসেটের ফোনে ফোন লিংক → VR Receiver চালু করে প্রদর্শিত LAN IP ও ৪-সংখ্যার পিন দেখুন।",
                "দ্বিতীয় ফোনে ফোন লিংক → Companion Sender খুলে IP ও পিন লিখে স্ক্রিন ক্যাপচার অনুমতি দিন।",
                "দ্বিতীয় ফোনের স্ক্রিন ভাসমান জানালায় লাইভ দেখাবে এবং আকার ও পোর্ট্রেট/ল্যান্ডস্কেপ বদলানো যাবে।"
            ),
            "VR Receiver Mode · Companion Sender Mode · 4-Digit PIN · Portrait/Landscape Toggle",
            "ভিআর রিসিভার · কম্প্যানিয়ন সেন্ডার · ৪-সংখ্যার পিন · পোর্ট্রেট/ল্যান্ডস্কেপ",
            "Keep your main phone in your hand while a spare phone sits in the VR Box—mirror WhatsApp and chats cleanly over local Wi-Fi.",
            "উদাহরণ: একটি ফোন ভিআর বক্সে রেখে হাতে থাকা অন্য ফোনের স্ক্রিন লোকাল ওয়াই-ফাইয়ে মিরর করুন।",
            "Phone Link streams your companion screen over local LAN (no internet required), but DRM apps like Netflix still appear black per Android policy.",
            "ফোন লিংক লোকাল নেটওয়ার্কে চলে (ইন্টারনেট লাগে না), তবে DRM সুরক্ষিত অ্যাপ কালো দেখাবে।",
            "Two Android phones on same local Wi-Fi (or USB tunnel); MediaProjection user consent on sender.",
            "একই ওয়াই-ফাইয়ে দুটি অ্যান্ড্রয়েড ফোন এবং সেন্ডার ফোনে স্ক্রিন ক্যাপচার অনুমতি।",
            "phone_link"
        ),
        ManualGuide(
            "virtual_places", 13, ManualSectionGroup.EXPERIENCES,
            "Exploring Virtual Places", "ভার্চুয়াল প্লেস ঘুরে দেখা",
            "Step into 26 photorealistic 360° Natural, Luxury, and Atmospheric animated worlds.",
            "২৬টি ফটোরিয়ালিস্টিক ৩৬০° প্রাকৃতিক, লাক্সারি ও অ্যাটমস্ফেরিক জীবন্ত পরিবেশে ভ্রমণ করুন।",
            "Use anytime to change your virtual room backdrop for relaxation, study, cinema, or focus.",
            "বিশ্রাম, পড়াশোনা, সিনেমা বা কাজের পরিবেশ বদলাতে যেকোনো সময় ব্যবহার করুন।",
            listOf(
                "Open Places Library from Home or the Bottom Spatial Dock.",
                "Browse Natural (10), Luxury (7), and Atmospheric (9) tabs—such as Tropical Beach, Snow Forest, Rainy Night Room, Aurora Borealis, or Space Station.",
                "Tap the heart icon to save Favorites or tap 'Set as Home' to make any world your startup home.",
                "Tap Enter Place to load the 360° photorealistic skybox, real-time animated weather/waves, and ambient soundscape."
            ),
            listOf(
                "হোম বা বটম ডক থেকে প্লেস লাইব্রেরি খুলুন।",
                "প্রাকৃতিক (১০), লাক্সারি (৭) এবং অ্যাটমস্ফেরিক (৯) বিভাগ ঘুরে দেখুন—যেমন সমুদ্রসৈকত, তুষার অরণ্য, বর্ষার রাত বা মহাকাশ স্টেশন।",
                "হৃদয় আইকনে ট্যাপ করে ফেভারিট রাখুন বা 'হোম হিসেবে সেট করুন' চাপুন।",
                "'পরিবেশে প্রবেশ করুন' ট্যাপ করলেই ৩৬০° দৃশ্য, লাইভ অ্যানিমেশন ও প্রাকৃতিক শব্দ চালু হবে।"
            ),
            "Category Tabs · Favorite Heart · Set Default Home · Ambient Sound Slider",
            "বিভাগ ট্যাব · ফেভারিট · ডিফল্ট হোম · পরিবেশগত সাউন্ড স্লাইডার",
            "Pick 'Rainy Night Room' while reading Notes for cozy rain-streaked ambience and distant thunder.",
            "উদাহরণ: নোটস পড়ার সময় 'বর্ষার রাতের ঘর' বেছে নিলে বৃষ্টির শব্দ ও শান্ত পরিবেশ পাবেন।",
            "Avoid switching rapidly on low-RAM phones—let the smooth cross-fade complete before picking another place.",
            "কম র‍্যামের ফোনে দ্রুত একের পর এক প্লেস বদলাবেন না—স্মুথ ট্রানজিশন শেষ হতে দিন।",
            "Works offline on all Android 7.0+ devices; all 26 panoramas are bundled locally.",
            "অ্যান্ড্রয়েড ৭.০+ সব ফোনে অফলাইনে কাজ করে; ২৬টি পরিবেশই অ্যাপের ভেতরে সংযুক্ত।",
            "places"
        ),
        ManualGuide(
            "env_quality_lighting", 14, ManualSectionGroup.EXPERIENCES,
            "Changing Environments and Quality Settings", "পরিবেশের আলো ও মান পরিবর্তন",
            "Control Day/Sunset/Night lighting, Automatic Time-of-Day environments, Ambient Audio, and Low–Ultra graphics profiles.",
            "দিন/সন্ধ্যা/রাতের আলো, সময় অনুযায়ী স্বয়ংক্রিয় পরিবেশ এবং Low থেকে Ultra গ্রাফিক্স মান নিয়ন্ত্রণ করুন।",
            "Adjust when your phone warms up or you want customized atmosphere.",
            "ফোন গরম হলে বা পছন্দের আলো-আবহ তৈরি করতে এটি ব্যবহার করুন।",
            listOf(
                "Inside Places Library or Quick Settings, choose Day, Sunset, Night, or Auto Time-of-Day.",
                "Adjust the Ambient Sound volume slider independently from media/cinema volume.",
                "Under Settings → Graphics, choose Low, Medium, High, or Ultra (or leave Auto Recommended).",
                "Thermal Guard automatically steps down particle density if your phone gets warm."
            ),
            listOf(
                "প্লেস লাইব্রেরি বা কুইক সেটিংস থেকে দিন, সূর্যাস্ত, রাত অথবা স্বয়ংক্রিয় সময় মোড বেছে নিন।",
                "মিডিয়া ভলিউম থেকে আলাদাভাবে পরিবেশগত শব্দের ভলিউম কম-বেশি করুন।",
                "সেটিংস → গ্রাফিক্স থেকে Low, Medium, High বা Ultra বেছে নিন (অথবা Auto রাখুন)।",
                "ফোন গরম হলে থার্মাল গার্ড স্বয়ংক্রিয়ভাবে পার্টিকেল কমিয়ে তাপমাত্রা নিরাপদ রাখে।"
            ),
            "Lighting Chips (Day/Sunset/Night/Auto) · Quality Profile Selector · Ambience Volume",
            "আলোর মোড (দিন/সূর্যাস্ত/রাত/অটো) · গ্রাফিক্স প্রোফাইল · অ্যাম্বিয়েন্ট ভলিউম",
            "Switch to Low or Medium on a 3 GB RAM phone to maintain steady 60 FPS with minimal battery heat.",
            "উদাহরণ: ৩ জিবি র‍্যামের ফোনে Low বা Medium রাখলে ফোন ঠান্ডা থাকে এবং ৬০ FPS স্থির পাওয়া যায়।",
            "Forcing Ultra on a budget phone can cause frame drops—use the Hardware Scan's recommended tier.",
            "বাজেট ফোনে জোর করে Ultra দিলে ফ্রেম ড্রপ হতে পারে—হার্ডওয়্যার স্ক্যানের প্রস্তাবিত মান রাখুন।",
            "Available on all devices.",
            "সব ফোনে উপলব্ধ।",
            "places"
        ),
        ManualGuide(
            "vr_cinema", 15, ManualSectionGroup.EXPERIENCES,
            "Using VR Cinema", "ভিআর সিনেমা ব্যবহার",
            "Watch local videos or compatible web streams on a giant curved screen inside Luxury Cinema, Private Theater, or Void spaces.",
            "লাক্সারি সিনেমা হল বা প্রাইভেট থিয়েটারের বিশাল বাঁকানো পর্দায় লোকাল বা ওয়েব ভিডিও দেখুন।",
            "Use for movies, anime, lectures, or YouTube videos on a theater-scale virtual screen.",
            "সিনেমা, ভিডিও বা ইউটিউব বড় পর্দায় উপভোগ করতে এটি ব্যবহার করুন।",
            listOf(
                "Open VR Cinema from Home or the Spatial Dock.",
                "Tap 'Pick Local Video' to choose any MP4/MKV/WEBM file from your phone (or paste a stream/YouTube URL).",
                "Pick your Theater Style: Luxury Cinema Hall, Curved Giant Screen, or Dark Private Theater.",
                "Use Cinema Controls to tune Screen Size, Distance, Curvature, Height, Theater Dimming, Playback Speed, and Subtitles.",
                "Tap Enter Cinema VR to watch in full GLES 3.0 stereo or mono mode."
            ),
            listOf(
                "হোম বা স্প্যাশাল ডক থেকে ভিআর সিনেমা খুলুন।",
                "'লোকাল ভিডিও বাছুন' ট্যাপ করে ফোনের যেকোনো ভিডিও নিন (অথবা স্ট্রিম/ইউটিউব লিংক দিন)।",
                "থিয়েটারের ধরন বেছে নিন: লাক্সারি সিনেমা হল, বিশাল বাঁকানো পর্দা বা প্রাইভেট থিয়েটার।",
                "পর্দার আকার, দূরত্ব, বাঁকানো মাত্রা, থিয়েটার আলো, প্লেব্যাক স্পিড ও সাবটাইটেল সাজান।",
                "'সিনেমা ভিআর শুরু করুন' ট্যাপ করে স্টেরিও বা মনো মোডে উপভোগ করুন।"
            ),
            "Local Video Picker · Theater Style Switcher · Size/Distance/Curvature Sliders · Subtitle & Audio Track Picker",
            "লোকাল ভিডিও বাছাই · থিয়েটার স্টাইল · পর্দার আকার/দূরত্ব/কার্ভ স্লাইডার · সাবটাইটেল ও অডিও ট্র্যাক",
            "Load a movie, choose Luxury Cinema, set curvature to 40%, dim hall lights to 85%, and enable Cinema Reverb.",
            "উদাহরণ: একটি মুভি লোড করে লাক্সারি সিনেমা হল, ৪০% কার্ভ ও সিনেমা রিভার্ব চালু করে দেখুন।",
            "DRM-encrypted streaming apps cannot be decoded directly inside custom GL cinema—use local videos or standard web streams.",
            "DRM সুরক্ষিত স্ট্রিমিং অ্যাপ সরাসরি GL সিনেমায় চালানো যায় না—লোকাল ভিডিও বা সাধারণ স্ট্রিম ব্যবহার করুন।",
            "Android 7.0+ with Media3 ExoPlayer; uses standard Android file picker (no broad storage permission needed).",
            "অ্যান্ড্রয়েড ৭.০+ Media3 ExoPlayer; সাধারণ ফাইল পিকার ব্যবহার করে (অতিরিক্ত স্টোরেজ পারমিশন লাগে না)।",
            "cinema"
        ),
        ManualGuide(
            "video_2d_3d", 16, ManualSectionGroup.EXPERIENCES,
            "Playing 2D and 3D Videos", "২ডি, ৩ডি, ১৮০° ও ৩৬০° ভিডিও চালানো",
            "Switch seamlessly between Flat 2D, Curved 2D, Side-by-Side (SBS) 3D, Over-Under (OU) 3D, VR 180°, and VR 360° formats.",
            "২ডি, কার্ভড ২ডি, SBS ৩ডি, OU ৩ডি, ১৮০° এবং ৩৬০° ভিডিও ফরম্যাট সঠিকভাবে চালানোর নিয়ম।",
            "Use whenever playing stereoscopic 3D movies or spherical 180°/360° VR footage.",
            "৩ডি মুভি বা ১৮০°/৩৬০° ভিআর ভিডিও দেখার সময় এটি ব্যবহার করুন।",
            listOf(
                "Load your video inside VR Cinema.",
                "Select the matching projection pill: 2D Flat, 2D Curved, SBS 3D, OU 3D, VR 180°, or VR 360°.",
                "Enable SBS Stereo Mode when watching 3D content inside a VR Box so each eye receives its dedicated half-frame.",
                "Load external .srt or .vtt subtitles if needed and pick your audio track."
            ),
            listOf(
                "ভিআর সিনেমায় আপনার ভিডিও লোড করুন।",
                "সঠিক প্রজেকশন মোড বেছে নিন: 2D, 2D কার্ভড, SBS 3D, OU 3D, VR 180°, বা VR 360°।",
                "ভিআর বক্সে ৩ডি দেখার সময় SBS স্টেরিও চালু রাখুন যাতে প্রতিটি চোখ নিজস্ব ৩ডি ফ্রেম পায়।",
                "প্রয়োজনে .srt/.vtt সাবটাইটেল ও পছন্দের অডিও ট্র্যাক নির্বাচন করুন।"
            ),
            "Projection Pills (2D / Curved / SBS 3D / OU 3D / 180° / 360°) · Track Selector",
            "প্রজেকশন বাটন (2D / কার্ভড / SBS 3D / OU 3D / 180° / 360°) · ট্র্যাক বাছাই",
            "For a side-by-side 3D movie file, select 'SBS 3D' and turn Stereo VR ON—the two halves fuse into genuine depth.",
            "উদাহরণ: SBS ৩ডি মুভির জন্য 'SBS 3D' বেছে স্টেরিও ভিআর চালু করলে দুই ছবি মিলে আসল ৩ডি গভীরতা দেবে।",
            "Selecting 2D for an SBS video shows two pictures side-by-side inside each eye—simply tap 'SBS 3D' to fix it.",
            "SBS ভিডিওতে ২ডি বাছলে দুটি ছবি পাশাপাশি দেখাবে—ঠিক করতে 'SBS 3D' চাপুন।",
            "Hardware video decoding supported up to your phone's verified MediaCodec limit.",
            "আপনার ফোনের MediaCodec সীমা অনুযায়ী হার্ডওয়্যার ভিডিও ডিকোডিং সমর্থিত।",
            "cinema"
        ),
        ManualGuide(
            "vr_arcade", 17, ManualSectionGroup.EXPERIENCES,
            "Using the VR Arcade and Each Game", "ভিআর আর্কেড ও প্রতিটি গেম খেলার নিয়ম",
            "Play all 16 distinct built-in VR Arcade games across Action, Adventure, Simulation, Sports, Casual, Puzzle, Rhythm, Fitness, and Creative categories.",
            "অ্যাকশন, অ্যাডভেঞ্চার, সিমুলেশন, স্পোর্টস, ক্যাজুয়াল, পাজল, রিদম, ফিটনেস ও ক্রিয়েটিভ বিভাগের ১৬টি আসল গেম খেলুন।",
            "Open whenever you want quick, responsive, fully playable VR games with scores, XP, and achievements.",
            "যেকোনো সময় মজার গেম, হাই স্কোর, এক্সপি ও অ্যাচিভমেন্ট অর্জন করতে আর্কেড খুলুন।",
            listOf(
                "Open VR Arcade from Home or the Dock and filter by category or Favorites.",
                "Select any game card to view its description, tutorial, best score, and choose Easy / Normal / Hard difficulty.",
                "Every game supports Pause, Instant Restart, Sound effects, and Hand/Touch/Gaze/Controller input.",
                "Complete games to earn XP, track Game History, and unlock persistent Achievements."
            ),
            listOf(
                "হোম বা ডক থেকে ভিআর আর্কেড খুলে বিভাগ বা ফেভারিট অনুযায়ী গেম খুঁজুন।",
                "যেকোনো গেম কার্ডে ট্যাপ করে টিউটোরিয়াল, সেরা স্কোর ও Easy/Normal/Hard কঠিনতা বেছে নিন।",
                "প্রতিটি গেমে পজ, রিস্টার্ট, সাউন্ড এফেক্ট এবং হাত/টাচ/গেজ/কন্ট্রোলার সুবিধা আছে।",
                "খেলে এক্সপি জিতুন, গেম হিস্ট্রি দেখুন এবং স্থায়ী অ্যাচিভমেন্ট আনলক করুন।"
            ),
            "Category Filters · Difficulty Pills · In-Game Pause / Restart / Tutorial",
            "বিভাগ ফিল্টার · কঠিনতা বাটন · পজ / রিস্টার্ট / টিউটোরিয়াল",
            "Open Kopa Katana (Normal), read the 1-line slash tip, slice glowing lanterns for combos, and unlock the Katana Master achievement.",
            "উদাহরণ: কোপা কাতানা (Normal) খুলে আলোকিত ব্লক কেটে কম্বো তৈরি করুন ও অ্যাচিভমেন্ট আনলক করুন।",
            "All 16 titles have distinct rules—check the quick Tutorial strip on each game's start overlay before playing.",
            "১৬টি গেমের নিয়ম আলাদা—খেলার আগে প্রতিটি গেমের শুরুর সংক্ষিপ্ত টিউটোরিয়ালটি পড়ে নিন।",
            "All 16 games work completely offline on every Android 7.0+ phone.",
            "সব ১৬টি গেম অ্যান্ড্রয়েড ৭.০+ সব ফোনে সম্পূর্ণ অফলাইনে চলে।",
            "arcade"
        ),
        ManualGuide(
            "controllers", 18, ManualSectionGroup.INTERACTION,
            "Connecting Controllers", "কন্ট্রোলার সংযোগ ও ব্যবহার",
            "Pair Xbox, PlayStation, Nintendo, generic Bluetooth gamepads, VR Box remotes, keyboards, or mice.",
            "Xbox, PlayStation, Nintendo, ব্লুটুথ গেমপ্যাড, ভিআর রিমোট, কীবোর্ড বা মাউস সংযোগ করুন।",
            "Use for precision arcade gaming or when your VR headset blocks the phone camera.",
            "গেম খেলার নিখুঁত নিয়ন্ত্রণের জন্য বা ভিআর বক্সে ক্যামেরা ঢাকা থাকলে এটি ব্যবহার করুন।",
            listOf(
                "Pair your Bluetooth controller or plug in a USB-OTG gamepad in Android Bluetooth Settings.",
                "Open Controller Center inside JIM-VR to verify live detection (Xbox/PS/Nintendo/VR Remote/Mouse).",
                "Test stick movement, A/Cross (Select), B/Circle (Back), Triggers, and Menu button in the live tester.",
                "Optional: toggle 'Pause Hand Tracking when Controller Active' to save battery and reduce heat."
            ),
            listOf(
                "অ্যান্ড্রয়েড ব্লুটুথ সেটিংসে আপনার কন্ট্রোলার পেয়ার করুন অথবা USB-OTG দিয়ে যুক্ত করুন।",
                "JIM-VR-এর কন্ট্রোলার সেন্টার খুলে সংযুক্ত কন্ট্রোলারের লাইভ স্ট্যাটাস দেখুন।",
                "জয়স্টিক, A (সিলেক্ট), B (ব্যাক), ট্রিগার ও মেনু বাটন লাইভ টেস্টারে পরীক্ষা করুন।",
                "ব্যাটারি ও তাপ বাঁচাতে কন্ট্রোলার সংযুক্ত থাকলে হ্যান্ড ট্র্যাকিং পজ অপশন চালু রাখতে পারেন।"
            ),
            "Left Stick (Cursor/Move) · A/X (Select) · B/O (Back) · Menu/Start (Navigator)",
            "বাম স্টিক (কার্সর) · A/X (সিলেক্ট) · B/O (ব্যাক) · মেনু/স্টার্ট (নেভিগেটর)",
            "Pair an Xbox or cheap VR Box Bluetooth remote—left stick aims the reticle and Trigger/A clicks cleanly.",
            "উদাহরণ: সাধারণ ব্লুটুথ ভিআর রিমোট পেয়ার করলেই স্টিক দিয়ে কার্সর নড়ানো ও বাটনে ক্লিক করা যাবে।",
            "Some mini VR remotes have a side switch (Game vs Key mode)—switch it to Game mode for analog stick support.",
            "অনেক ছোট ভিআর রিমোটে Game/Key সুইচ থাকে—স্টিক কাজ না করলে সুইচটি Game মোডে দিন।",
            "Standard Android HID Bluetooth/USB gamepads, keyboards, or mice.",
            "যেকোনো স্ট্যান্ডার্ড অ্যান্ড্রয়েড HID ব্লুটুথ/ইউএসবি গেমপ্যাড, কীবোর্ড বা মাউস।",
            "controllers"
        ),
        ManualGuide(
            "vr_recording", 19, ManualSectionGroup.MEDIA_SYSTEM,
            "Recording the VR Experience", "ভিআর স্ক্রিন রেকর্ডিং",
            "Record SBS Stereo, Single-Eye, 16:9 Landscape, or 9:16 Vertical videos with pause/resume and mic audio.",
            "SBS স্টেরিও, এক চোখ, ১৬:৯ ল্যান্ডস্কেপ বা ৯:১৬ ভার্টিক্যাল ভিডিও (মাইক অডিও ও পজ/রিজিউমসহ) রেকর্ড করুন।",
            "Use to capture gameplay clips, cinema demos, or shareable 9:16 social reels.",
            "গেমপ্লে ক্লিপ, ডেমো বা সোশ্যাল মিডিয়ার জন্য ৯:১৬ ভিডিও তৈরি করতে ব্যবহার করুন।",
            listOf(
                "Open Recording Dashboard from Home or Quick Settings.",
                "Pick Output Mode (SBS Stereo, Single Eye, 16:9 Landscape, or 9:16 Upright), Resolution, FPS, and Bitrate.",
                "Optionally enable Microphone Audio (grants mic permission with clear explanation).",
                "Tap Start Recording and approve Android's per-session screen capture dialog.",
                "Use Pause, Resume, or Stop anytime from the dashboard or the live notification."
            ),
            listOf(
                "হোম বা কুইক সেটিংস থেকে রেকর্ডিং ড্যাশবোর্ড খুলুন।",
                "আউটপুট মোড (SBS, এক চোখ, ১৬:৯ বা ৯:১৬), রেজোলিউশন, FPS ও বিটরেট বেছে নিন।",
                "প্রয়োজনে মাইক্রোফোন অডিও চালু করুন।",
                "'রেকর্ডিং শুরু করুন' ট্যাপ করে অ্যান্ড্রয়েডের স্ক্রিন ক্যাপচার অনুমতি দিন।",
                "যেকোনো সময় ড্যাশবোর্ড বা নোটিফিকেশন থেকে পজ, রিজিউম বা বন্ধ করুন।"
            ),
            "Mode Chips (SBS / Single Eye / 16:9 / 9:16) · Pause/Resume · Stop",
            "আউটপুট মোড (SBS / এক চোখ / ১৬:৯ / ৯:১৬) · পজ/রিজিউম · বন্ধ",
            "Choose 9:16 Upright + 1080p + 30 FPS to record a crisp Kopa Katana highlight ready to post to Reels/Shorts.",
            "উদাহরণ: ৯:১৬ মোড ও ১০৮০পি বেছে কোপা কাতানা গেমপ্লে সরাসরি শর্টস/রিলসের উপযোগী করে রেকর্ড করুন।",
            "On Android 14+, Android requires fresh consent for every new recording session and stops capture if the screen locks.",
            "অ্যান্ড্রয়েড ১৪+ ভার্সনে প্রতিবার নতুন রেকর্ডিংয়ের আগে নতুন অনুমতি দিতে হয় এবং স্ক্রিন লক হলে রেকর্ডিং বন্ধ হয়।",
            "MediaProjection consent per session; DRM/protected app frames appear black per Android policy.",
            "প্রতি সেশনে MediaProjection অনুমতি প্রয়োজন; DRM সুরক্ষিত কনটেন্ট রেকর্ড করা যায় না।",
            "recording"
        ),
        ManualGuide(
            "finding_sharing_recordings", 20, ManualSectionGroup.MEDIA_SYSTEM,
            "Finding and Sharing Recordings", "রেকর্ডিং খুঁজে পাওয়া ও শেয়ার করা",
            "Browse, preview, export to Gallery, share, or delete your saved JIM-VR videos.",
            "সংরক্ষিত JIM-VR ভিডিওগুলো দেখা, গ্যালারিতে পাওয়া, শেয়ার করা ও মুছে ফেলার নিয়ম।",
            "Use right after finishing a VR recording session.",
            "ভিআর রেকর্ডিং শেষ করার পর ভিডিও দেখতে বা শেয়ার করতে ব্যবহার করুন।",
            listOf(
                "Open Recording Dashboard → Saved Recordings History (or Media Gallery).",
                "All recordings are saved directly into Movies/JIM VR so they also appear in your phone's Gallery app.",
                "Tap Play to inspect a clip, Share to send via WhatsApp/YouTube/Telegram, or Delete (with confirmation)."
            ),
            listOf(
                "রেকর্ডিং ড্যাশবোর্ডের 'সংরক্ষিত রেকর্ডিং' তালিকা (বা মিডিয়া গ্যালারি) খুলুন।",
                "সব ভিডিও ফোনের Movies/JIM VR ফোল্ডারে সেভ হয়, তাই ফোনের গ্যালারিতেও দেখা যাবে।",
                "দেখতে Play, পাঠাতে Share অথবা মুছতে Delete (নিশ্চিতকরণসহ) ট্যাপ করুন।"
            ),
            "Recording History List · Play · Share · Delete with Confirmation",
            "রেকর্ডিং হিস্ট্রি · প্লে · শেয়ার · নিশ্চিতকরণসহ ডিলিট",
            "Tap Share on your 9:16 recording to upload straight to YouTube Shorts or send to friends.",
            "উদাহরণ: ৯:১৬ রেকর্ডিংয়ের Share বাটনে ট্যাপ করে সরাসরি বন্ধুদের পাঠান।",
            "Deleting a recording asks for confirmation first so you never lose clips accidentally.",
            "ভুলবশত ভিডিও মুছে যাওয়া ঠেকাতে ডিলিটের আগে নিশ্চিতকরণ বার্তা দেখায়।",
            "Uses Android MediaStore (Movies/JIM VR).",
            "অ্যান্ড্রয়েড MediaStore (Movies/JIM VR) ব্যবহার করে।",
            "recording"
        ),
        ManualGuide(
            "spatial_audio", 21, ManualSectionGroup.MEDIA_SYSTEM,
            "Spatial Audio Settings", "স্প্যাশাল অডিও সেটিংস",
            "Configure 3D directional panning, room/cinema reverb acoustics, environmental soundscapes, and independent volumes.",
            "থ্রিডি ডিরেকশনাল অডিও, সিনেমা রিভার্ব, পরিবেশগত শব্দ এবং আলাদা ভলিউম নিয়ন্ত্রণ করুন।",
            "Wear wired or Bluetooth stereo headphones for full binaural depth and directional cues.",
            "সেরা ৩ডি শব্দের অভিজ্ঞতার জন্য স্টেরিও হেডফোন বা ইয়ারফোন ব্যবহার করুন।",
            listOf(
                "Open Settings → Spatial Audio (or Quick Settings).",
                "Toggle Master Sound, Directional 3D SFX, Cinema Room Acoustics, and Environmental Ambience independently.",
                "Pick Cinema Room Preset: IMAX Hall, Concert Hall, Cozy Studio, or Open Air.",
                "Tap 'Test 3D Spatial Sweep' to hear directional audio orbit left-to-right around your head."
            ),
            listOf(
                "সেটিংস → স্প্যাশাল অডিও (বা কুইক সেটিংস) খুলুন।",
                "মাস্টার সাউন্ড, থ্রিডি SFX, সিনেমা রিভার্ব এবং পরিবেশগত সাউন্ড আলাদাভাবে চালু/বন্ধ করুন।",
                "সিনেমা অ্যাকোস্টিক প্রিসেট বেছে নিন: IMAX হল, কনসার্ট হল, স্টুডিও বা ওপেন এয়ার।",
                "'৩ডি অডিও টেস্ট' ট্যাপ করে বাম-ডান চারপাশের শব্দের অবস্থান পরীক্ষা করুন।"
            ),
            "Master / SFX / Ambience Volume Sliders · Acoustic Presets · 3D Test Sweep",
            "মাস্টার / SFX / অ্যাম্বিয়েন্ট ভলিউম · অ্যাকোস্টিক প্রিসেট · ৩ডি টেস্ট",
            "Enable IMAX Hall acoustics before starting a movie in Luxury Cinema for rich theater presence.",
            "উদাহরণ: লাক্সারি সিনেমায় মুভি দেখার আগে IMAX হল প্রিসেট চালু করুন।",
            "Turning Master Sound OFF cleanly silences ALL game SFX, UI clicks, and ambient audio immediately.",
            "মাস্টার সাউন্ড বন্ধ করলে গেম, মেনু ও পরিবেশগত সব শব্দ তাৎক্ষণিক নীরব হয়ে যাবে।",
            "Any stereo headphones or phone speakers; AudioFocus automatically ducks ambience during Cinema/calls.",
            "যেকোনো হেডফোন বা ফোনের স্পিকার; সিনেমা বা কল এলে ব্যাকগ্রাউন্ড সাউন্ড স্বয়ংক্রিয়ভাবে কমে।",
            "settings"
        ),
        ManualGuide(
            "language_switching", 22, ManualSectionGroup.MEDIA_SYSTEM,
            "Language Switching (English ↔ বাংলা)", "ভাষা পরিবর্তন (English ↔ বাংলা)",
            "Switch the entire JIM-VR interface, dialogs, errors, and all 27 User Manual guides instantaneously between English and বাংলা.",
            "পুরো JIM-VR অ্যাপ, মেনু, বার্তা ও ২৭টি ইউজার ম্যানুয়াল গাইড তাৎক্ষণিক English ও বাংলার মধ্যে পরিবর্তন করুন।",
            "Use anytime from Onboarding, Home Quick Bar, Quick Settings, or Settings.",
            "অনবোর্ডিং, হোম, কুইক সেটিংস বা সেটিংস থেকে যেকোনো সময় পরিবর্তন করুন।",
            listOf(
                "Tap the EN / বাংলা chip in the top Home bar, Quick Settings, or Settings → Language.",
                "All screens, menus, tooltips, notifications, and User Manual articles update immediately.",
                "Your open windows, saved calibration, favorites, and game scores remain completely untouched."
            ),
            listOf(
                "হোমের ওপরের বার, কুইক সেটিংস বা সেটিংস → ভাষা থেকে EN / বাংলা চিপে ট্যাপ করুন।",
                "সব স্ক্রিন, মেনু, বার্তা এবং ইউজার ম্যানুয়াল তাৎক্ষণিক নতুন ভাষায় বদলে যাবে।",
                "আপনার খোলা জানালা, ক্যালিব্রেশন, ফেভারিট বা গেম স্কোর কোনোভাবেই রিসেট হবে না।"
            ),
            "EN / বাংলা Instant Language Chip",
            "EN / বাংলা তাৎক্ষণিক ভাষা সুইচ",
            "Switch to বাংলা during onboarding to read every button and calibration instruction in clear everyday Bengali.",
            "উদাহরণ: শুরুতেই বাংলা বেছে নিলে প্রতিটি বাটন ও সেটআপ ধাপ সহজ বাংলায় পড়তে পারবেন।",
            "You never need to reinstall or restart the app after changing language.",
            "ভাষা বদলানোর পর অ্যাপ রিস্টার্ট বা রিইনস্টল করতে হয় না।",
            "Fully offline; bundled Hind Siliguri font guarantees clean Bangla rendering on all Android versions.",
            "সম্পূর্ণ অফলাইন; সংযুক্ত Hind Siliguri ফন্ট সব অ্যান্ড্রয়েড ফোনে পরিষ্কার বাংলা দেখায়।",
            "settings"
        ),
        ManualGuide(
            "graphics_performance", 23, ManualSectionGroup.MEDIA_SYSTEM,
            "Graphics and Performance Settings", "গ্রাফিক্স ও পারফরম্যান্স সেটিংস",
            "Balance photorealistic sharpness, 60/90 FPS smoothness, reduced motion, and battery/thermal comfort.",
            "ফটোরিয়ালিস্টিক মান, ৬০/৯০ FPS মসৃণতা, রিডিউসড মোশন এবং ব্যাটারি-তাপমাত্রার ভারসাম্য রাখুন।",
            "Adjust if you want maximum smoothness on budget devices or 90 FPS on flagship screens.",
            "কম ক্ষমতার ফোনে দ্রুত গতি বা ফ্ল্যাগশিপ ফোনে ৯০ FPS পেতে এটি সাজিয়ে নিন।",
            listOf(
                "Open Settings → Performance & Graphics.",
                "Choose Low, Medium, High, Ultra, or keep Auto (matched to your Device Capability Scan).",
                "Toggle 90 FPS Mode (enabled only when your display hardware reports ≥90 Hz support).",
                "Toggle Reduced Motion if you prefer calmer, minimal UI transitions."
            ),
            listOf(
                "সেটিংস → গ্রাফিক্স ও পারফরম্যান্স খুলুন।",
                "Low, Medium, High, Ultra অথবা অটো (ডিভাইস স্ক্যান অনুযায়ী) বেছে নিন।",
                "ফোনের ডিসপ্লে ৯০ Hz সমর্থিত হলে ৯০ FPS মোড চালু করতে পারেন।",
                "কম অ্যানিমেশন পছন্দ করলে 'রিডিউসড মোশন' চালু করুন।"
            ),
            "Quality Tier Picker · 90 Hz Toggle · Reduced Motion · Live Thermal Indicator",
            "কোয়ালিটি টিয়ার · ৯০ Hz টগল · রিডিউসড মোশন · লাইভ তাপমাত্রা",
            "If your phone reaches 42°C during long sessions, JIM-VR smoothly steps down particles and hand rate to prevent stutter.",
            "উদাহরণ: দীর্ঘ ব্যবহারে ফোন ৪২°C হলে JIM-VR স্বয়ংক্রিয়ভাবে লোড কমিয়ে ল্যাগ প্রতিরোধ করে।",
            "Avoid charging your phone while running stereo VR inside a closed headset—charging adds extra heat.",
            "চার্জার লাগানো অবস্থায় ভিআর বক্সের ভেতর ফোন চালাবেন না—এতে অতিরিক্ত গরম হতে পারে।",
            "Adaptive profiles run across Low-End, Mid-Range, and Flagship Android phones.",
            "লো-এন্ড, মিড-রেঞ্জ ও ফ্ল্যাগশিপ সব অ্যান্ড্রয়েড ফোনের জন্য উপযোগী।",
            "settings"
        ),
        ManualGuide(
            "permissions_privacy", 24, ManualSectionGroup.MEDIA_SYSTEM,
            "Permissions and Privacy", "অনুমতি ও প্রাইভেসি",
            "See exactly why JIM-VR requests optional permissions and what stays strictly on your phone.",
            "JIM-VR কেন ঐচ্ছিক অনুমতি চায় এবং আপনার কোন ডেটা শুধু ফোনেই থাকে তা জানুন।",
            "Review anytime before granting Camera, Microphone, Notifications, or optional Shizuku access.",
            "ক্যামেরা, মাইক্রোফোন বা অন্য কোনো অনুমতি দেওয়ার আগে এটি দেখে নিন।",
            listOf(
                "Camera (Optional): Used strictly on-device for Hand Tracking, Camera Passthrough, ARCore 6DoF, and Onubad OCR.",
                "Microphone (Optional): Used only when you enable Mic Recording or Voice Commands.",
                "MediaProjection (Per-Session): Requested only when you tap Start Recording or start Phone Link Sender.",
                "Shizuku (Strictly Opt-In): Never enabled silently; only used if you explicitly set up Advanced Third-Party App Windows.",
                "All notes, settings, scores, and room layouts stay locally on your phone."
            ),
            listOf(
                "ক্যামেরা (ঐচ্ছিক): কেবল আপনার ফোনেই হ্যান্ড ট্র্যাকিং, পাসথ্রু, ARCore ও OCR-এর কাজে ব্যবহৃত হয়।",
                "মাইক্রোফোন (ঐচ্ছিক): কেবল মাইকসহ রেকর্ডিং বা ভয়েস কমান্ড ব্যবহার করলে লাগে।",
                "MediaProjection (প্রতি সেশন): কেবল রেকর্ডিং বা ফোন লিংক সেন্ডার চালু করলে অনুমতি চায়।",
                "Shizuku (ঐচ্ছিক): কখনোই গোপনে চালু হয় না; কেবল আপনি চাইলে তৃতীয় পক্ষের অ্যাপ উইন্ডোর জন্য।",
                "আপনার নোটস, সেটিংস ও স্কোর সম্পূর্ণভাবে ফোনের ভেতরেই থাকে।"
            ),
            "Just-In-Time Permission Explanations · Device Privacy Summary",
            "ব্যবহারের আগে স্পষ্ট ব্যাখ্যা · প্রাইভেসি সারসংক্ষেপ",
            "Deny Camera permission if you only want 2D browsing, VR Cinema, or Gamepad Arcade—JIM-VR never crashes.",
            "উদাহরণ: শুধু সিনেমা বা গেমপ্যাড আর্কেড খেলতে চাইলে ক্যামেরা অনুমতি না দিলেও JIM-VR সুন্দরভাবে চলবে।",
            "Note: Onubad OCR uses Google ML Kit on-device text recognition, which per Google ML Kit terms may send anonymous diagnostic metrics (never your images or text).",
            "বিশেষ দ্রষ্টব্য: Onubad OCR-এ Google ML Kit ব্যবহৃত হয়, যা ছবি বা লেখা নয়—কেবল সাধারণ ব্যবহারের পরিসংখ্যান পাঠাতে পারে।",
            "Zero mandatory dangerous permissions required to open and explore JIM-VR.",
            "JIM-VR খুলতে ও ঘুরে দেখতে কোনো বাধ্যতামূলক পারমিশন লাগে না।",
            "settings"
        ),
        ManualGuide(
            "troubleshooting", 25, ManualSectionGroup.MEDIA_SYSTEM,
            "Troubleshooting Common Problems", "সাধারণ সমস্যার সমাধান",
            "Quick fixes for blurry stereo, hand tracking loss, head drift, black DRM windows, or Phone Link connection errors.",
            "ঝাপসা ছবি, হ্যান্ড ট্র্যাকিং সমস্যা, হেড ড্রিফট, কালো DRM স্ক্রিন বা ফোন লিংক সংযোগ সমস্যার সমাধান।",
            "Check whenever something behaves unexpectedly.",
            "কোনো ফিচার প্রত্যাশিতভাবে কাজ না করলে এই সমাধানগুলো দেখুন।",
            listOf(
                "Double Vision / Blurry Edges: Open Calibration Center, pick your exact headset preset, align the phone's center line, and fine-tune IPD.",
                "Hand Not Detected: Open the VR Box front cover, turn on room light, hold hand 30–50 cm centered in front of the rear lens.",
                "View Drifted Sideways: Look straight ahead and tap Recenter (or press Volume Down).",
                "Black Screen on Banking/Netflix App: Android blocks screen capture/virtual displays on DRM/FLAG_SECURE apps—open externally.",
                "Phone Link Won't Connect: Ensure both phones are on the same private Wi-Fi (not mobile data) and re-check the 4-digit PIN."
            ),
            listOf(
                "ছবি ডাবল বা ঝাপসা: ক্যালিব্রেশন সেন্টারে সঠিক হেডসেট বেছে ফোনের মাঝের দাগ ও IPD ঠিক করুন।",
                "হাত শনাক্ত হচ্ছে না: ভিআর বক্সের সামনের ঢাকনা খুলুন, আলো বাড়ান এবং ক্যামেরার ৩০–৫০ সেমি সামনে হাত রাখুন।",
                "দৃশ্য একপাশে সরে গেছে: সোজা তাকিয়ে Recenter বা ভলিউম ডাউন চাপুন।",
                "ব্যাংকিং/Netflix কালো দেখাচ্ছে: Android DRM নিরাপত্তার কারণে এটি ক্যাপচার হয় না—বাইরে খুলুন।",
                "ফোন লিংক যুক্ত হচ্ছে না: দুটি ফোন একই ওয়াই-ফাইয়ে আছে কিনা এবং ৪-সংখ্যার পিন মিলিয়ে দেখুন।"
            ),
            "Calibration Center · Recenter · Device Diagnostics · Reset Defaults",
            "ক্যালিব্রেশন সেন্টার · রিসেন্টার · ডিভাইস ডায়াগনস্টিকস · রিসেট",
            "If recording refuses to start on Android 14+, tap Start Recording again to grant a fresh single-session capture token.",
            "উদাহরণ: অ্যান্ড্রয়েড ১৪+-এ রেকর্ডিং শুরু না হলে আবার Start Recording চাপুন যাতে নতুন অনুমতি টোকেন তৈরি হয়।",
            "Never force-close while recording is finalizing—tap Stop so MediaStore finishes writing the MP4 cleanly.",
            "রেকর্ডিং সেভ হওয়ার সময় অ্যাপ জোর করে বন্ধ করবেন না—Stop চেপে MP4 সেভ হতে দিন।",
            "All troubleshooting tools are built directly into JIM-VR Settings.",
            "সব সমাধানের টুল JIM-VR সেটিংসের ভেতরেই রয়েছে।",
            "settings"
        ),
        ManualGuide(
            "device_compatibility", 26, ManualSectionGroup.MEDIA_SYSTEM,
            "Device Compatibility and Feature Availability", "ডিভাইস কম্প্যাটিবিলিটি ও ফিচার প্রাপ্যতা",
            "Inspect your phone's real hardware scan and see honest Support / Fallback / Unavailable badges for every XR capability.",
            "আপনার ফোনের আসল হার্ডওয়্যার স্ক্যান দেখুন এবং প্রতিটি এক্সআর ফিচারের সঠিক সক্ষমতা জানুন।",
            "Check anytime to understand why a specific hardware feature uses a fallback on your phone.",
            "আপনার ফোনে কোনো ফিচার কীভাবে কাজ করবে বা বিকল্প মোড কী হবে তা জানতে এটি দেখুন।",
            listOf(
                "Open Device Compatibility Center from Home or Settings.",
                "Review detected RAM, CPU cores, Android API level, Display Hz, Gyroscope, Accelerometer, Camera, ARCore, and H.264 encoder limits.",
                "Check the honest Feature Availability cards: Supported (Green), Fallback Available (Amber), or Hardware Unavailable (Slate).",
                "Tap 'Apply Recommended Profile' to tune JIM-VR automatically for smooth performance."
            ),
            listOf(
                "হোম বা সেটিংস থেকে ডিভাইস কম্প্যাটিবিলিটি সেন্টার খুলুন।",
                "র‍্যাম, প্রসেসর কোর, অ্যান্ড্রয়েড ভার্সন, ডিসপ্লে Hz, জাইরোস্কোপ, ক্যামেরা, ARCore ও ভিডিও এনকোডার দেখুন।",
                "প্রতিটি ফিচারের অবস্থা দেখুন: সমর্থিত (সবুজ), বিকল্প মোড (হলুদ), বা হার্ডওয়্যার অনুপস্থিত।",
                "'প্রস্তাবিত প্রোফাইল প্রয়োগ করুন' ট্যাপ করলে ফোন অনুযায়ী সেরা সেটিংস সেট হয়ে যাবে।"
            ),
            "Device Compatibility Scan · Recommended Tier Button",
            "ডিভাইস কম্প্যাটিবিলিটি স্ক্যান · প্রস্তাবিত প্রোফাইল বাটন",
            "On a budget phone with no gyroscope, the scan clearly reports 'No-Gyro Visual Fallback' instead of faking 6DoF.",
            "উদাহরণ: জাইরোস্কোপহীন বাজেট ফোনে স্ক্যানটি স্পষ্টভাবে 'নো-জাইরো বিকল্প মোড' দেখাবে।",
            "JIM-VR never displays fake hardware specs—every indicator comes directly from Android system sensors and codecs.",
            "JIM-VR কখনোই ভুয়া হার্ডওয়্যার তথ্য দেখায় না—প্রতিটি মান আসল সেন্সর ও কোডেক থেকে নেওয়া।",
            "Android 7.0 (API 24) to Android 16+ (API 36).",
            "অ্যান্ড্রয়েড ৭.০ (API 24) থেকে অ্যান্ড্রয়েড ১৬+ (API 36)।",
            "device_info"
        ),
        ManualGuide(
            "reset_support", 27, ManualSectionGroup.MEDIA_SYSTEM,
            "Resetting Settings and Getting Support", "সেটিংস রিসেট ও সহায়তা",
            "Safely restore default calibration/settings with confirmation without ever touching your personal gallery files or recordings.",
            "আপনার ব্যক্তিগত ফাইল বা রেকর্ডিং না মুছেই নিরাপদভাবে অ্যাপ সেটিংস রিসেট ও সহায়তা নিন।",
            "Use if custom optical sliders feel misaligned or you want a fresh start.",
            "ক্যালিব্রেশন বা সেটিংস এলোমেলো হয়ে গেলে নতুনভাবে শুরু করতে ব্যবহার করুন।",
            listOf(
                "Open Settings → Reset & Support.",
                "Tap 'Reset Calibration & Preferences' and confirm in the safety dialog—your saved Movies/JIM VR recordings are NEVER deleted.",
                "Open 'About JIM-VR & Open-Source Licenses' to check app version, build info, and attributions.",
                "Use 'Copy Diagnostics Summary' when asking for support or reporting a phone compatibility note."
            ),
            listOf(
                "সেটিংস → রিসেট ও সহায়তা খুলুন।",
                "'ক্যালিব্রেশন ও সেটিংস রিসেট করুন' ট্যাপ করে নিশ্চিত করুন—আপনার Movies/JIM VR রেকর্ডিং কখনোই মুছবে না।",
                "অ্যাপ ভার্সন ও ওপেন-সোর্স লাইসেন্স দেখতে 'JIM-VR সম্পর্কে' খুলুন।",
                "কোনো সমস্যার জন্য সহায়তা চাইলে 'ডায়াগনস্টিক তথ্য কপি করুন' ব্যবহার করুন।"
            ),
            "Reset with Confirmation Dialog · Copy Diagnostics · About & Licenses",
            "নিশ্চিতকরণসহ রিসেট · ডায়াগনস্টিক কপি · অ্যাবাউট ও লাইসেন্স",
            "After experimenting with custom k1/k2 sliders, tap Reset Calibration to snap straight back to Shinecon G10 defaults.",
            "উদাহরণ: কাস্টম স্লাইডার বদলানোর পর রিসেট চাপলে আবার নিরাপদ ডিফল্ট অপটিক্স ফিরে আসবে।",
            "All destructive actions in JIM-VR require explicit confirmation so accidental clicks never wipe data.",
            "JIM-VR-এ যেকোনো ডেটা মুছে ফেলার আগে অবশ্যই নিশ্চিতকরণ নেওয়া হয়।",
            "Offline About & Diagnostics available on every device.",
            "সব ডিভাইসে অফলাইনেই উপলব্ধ।",
            "settings"
        )
    )

    fun findById(id: String): ManualGuide = all.firstOrNull { it.id == id } ?: all.first()

    fun findForContext(contextKey: String): ManualGuide =
        all.firstOrNull { it.contextKey == contextKey } ?: all.first()

    fun search(query: String): List<ManualGuide> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all
        return all.filter { g ->
            g.titleEn.lowercase().contains(q) ||
                g.titleBn.lowercase().contains(q) ||
                g.summaryEn.lowercase().contains(q) ||
                g.summaryBn.lowercase().contains(q) ||
                g.controlsEn.lowercase().contains(q) ||
                g.stepsEn.any { it.lowercase().contains(q) } ||
                g.stepsBn.any { it.lowercase().contains(q) }
        }
    }
}
