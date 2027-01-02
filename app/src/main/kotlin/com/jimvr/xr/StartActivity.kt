package com.jimvr.xr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import rikka.shizuku.Shizuku

/**
 * Clean, zero-crash JIM-VR v3.0 Launch & Permission Screen:
 * 1. One-tap "Allow Permissions" (Camera for bare-hand Katana & passthrough)
 * 2. Instant primary buttons: "Start VR (Headset Stereo)" & "Single Screen (Phone Mode)"
 * 3. Instant English <-> বাংলা switch, Hand Tracking, Gaze Dwell, Optional Shizuku & PC Screen.
 */
class StartActivity : ComponentActivity() {
    private lateinit var prefs: Prefs
    private lateinit var list: LinearLayout
    private var savePc: (() -> Unit)? = null
    private var lastCrash: String? = null

    private val binderReady = Shizuku.OnBinderReceivedListener { runOnUiThread(::render) }
    private val binderDead = Shizuku.OnBinderDeadListener { runOnUiThread(::render) }
    private val shizukuPerm = Shizuku.OnRequestPermissionResultListener { _, _ -> runOnUiThread(::render) }

    private val cameraPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        prefs.hands = granted
        val msg = if (granted) tr("Camera Allowed! Hand Tracking & 3D Katana Ready", "ক্যামেরা অনুমতি সফল! হ্যান্ড ট্র্যাকিং প্রস্তুত")
        else tr("Camera skipped — Gaze & Touch mode ready", "ক্যামেরা ছাড়াই গেজ ও টাচ মোড প্রস্তুত")
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        }
        prefs = Prefs(this)
        lastCrash = JimVrApp.readAndClearCrash(this)
        intent.getStringExtra("open_mode")?.let { openMode ->
            prefs.stereo = intent.getBooleanExtra("open_stereo", false)
            startActivity(Intent(this, VrActivity::class.java).putExtra("open_mode", openMode))
            finish()
            return
        }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF060A12.toInt())
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(list, MATCH_PARENT, WRAP_CONTENT)
            setOnApplyWindowInsetsListener { _, insets ->
                @Suppress("DEPRECATION")
                val top = if (android.os.Build.VERSION.SDK_INT >= 30) insets.getInsets(android.view.WindowInsets.Type.systemBars()).top else insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                val bot = if (android.os.Build.VERSION.SDK_INT >= 30) insets.getInsets(android.view.WindowInsets.Type.systemBars()).bottom else insets.systemWindowInsetBottom
                list.setPadding(dp(20), top + dp(20), dp(20), bot + dp(28))
                insets
            }
        })
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReady)
            Shizuku.addBinderDeadListener(binderDead)
            Shizuku.addRequestPermissionResultListener(shizukuPerm)
        }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onPause() {
        super.onPause()
        savePc?.invoke()
    }

    override fun onDestroy() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReady)
            Shizuku.removeBinderDeadListener(binderDead)
            Shizuku.removeRequestPermissionResultListener(shizukuPerm)
        }
        super.onDestroy()
    }

    private fun tr(en: String, bn: String) = if (prefs.bangla) bn else en

    private fun hasCamera(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun render() {
        list.removeAllViews()

        // Brand Header Row: Original JIM-VR icon + Title + English/বাংলা switch
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val iconView = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
        }
        header.addView(iconView, LinearLayout.LayoutParams(dp(54), dp(54)).apply { rightMargin = dp(14) })
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleCol.addView(label("JIM-VR", 30f, 700, TEXT))
        titleCol.addView(label(tr("4K Spatial XR · VisionOS & Meta Quest Class", "৪কে স্প্যাশাল ভিআর · সিনেমা, হরর ও থ্রিডি গেম"), 13f, 500, ACCENT))
        header.addView(titleCol, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        header.addView(
            pill(if (prefs.bangla) "EN" else "বাংলা", Pill.Tinted, compact = true) {
                prefs.bangla = !prefs.bangla
                render()
            },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
        )
        list.addView(header, params(bottom = 18))

        // Show diagnostic only if a previous run caught an unexpected crash
        lastCrash?.let { err ->
            card(0xFF2B1218.toInt()) {
                addView(label("Last Session Diagnostic", 15f, 700, 0xFFFCA5A5.toInt()))
                addView(body(err.lines().take(3).joinToString("\n"), bottom = 6))
            }
        }

        // 1. Big Instant Launch Card (Start VR Headset Stereo + Single Screen Phone Mode!)
        card(0xFF10192B.toInt()) {
            addView(label(tr("Enter 3D Virtual World", "থ্রিডি ভিআর জগতে প্রবেশ করুন"), 18f, 700, TEXT))
            addView(body(tr(
                "Razor-sharp 4K 360° Worlds with live phone motion tracking, Luxury IMAX Cinema with audience, VR Horror, Roller Coaster, Bowling 3D, Kopa Katana & WebXR Browser.",
                "ফোন ঘোরালেই ৩৬০° ৪কে জগৎ, রিয়েল দর্শকসহ লাক্সারি আইম্যাক্স সিনেমা হল, ভিআর হরর, রোলার কোস্টার, বোলিং ও কাতানা থ্রিডি গেম!",
            ), bottom = 14))

            if (!hasCamera()) {
                addView(pill(tr("1. Allow Camera Permission (Hand Tracking)", "১. ক্যামেরা অনুমতি দিন (হ্যান্ড ট্র্যাকিং)"), Pill.Accent) {
                    cameraPerm.launch(Manifest.permission.CAMERA)
                }, params(bottom = 12))
            } else {
                addView(label(tr("✓ Camera Permission Allowed — Hand Tracking Ready", "✓ ক্যামেরা অনুমতি দেওয়া আছে — হ্যান্ড ট্র্যাকিং প্রস্তুত"), 13f, 600, GREEN).apply {
                    setPadding(0, 0, 0, dp(12))
                })
            }

            addView(pill(tr("Start VR (Headset Stereo)", "ভিআর বক্স চালু করুন (Stereo VR)"), Pill.Primary) { launchVr(stereo = true) })
            addView(pill(tr("Single Screen (Phone Check Mode)", "সিঙ্গেল স্ক্রিন (ফোনে চেক করুন)"), Pill.Secondary) { launchVr(stereo = false) }, params(top = 10))
        }

        // 2. Controls & Hand Tracking Card
        card {
            addView(label(tr("Controls & Immersion", "কন্ট্রোল ও ট্র্যাকিং"), 17f, 700, TEXT))
            addView(body(tr("Use bare hands (MediaPipe), gaze dwell, touch drag in Single Screen, or volume keys / Bluetooth gamepad.", "খালি হাত, তাকিয়ে ক্লিক, ফোনে টাচ ড্র্যাগ অথবা ভলিউম/কন্ট্রোলার দিয়ে চালাতে পারবেন।")))
            addView(divider())
            addView(toggleRow(tr("360° Phone Motion Tracking (Gyro)", "৩৬০° ফোন মোশন ট্র্যাকিং (ঘোরালে ঘুরবে)"), prefs.motionLook) { prefs.motionLook = it })
            addView(divider())
            addView(toggleRow(tr("Hand Tracking (3D Katana & Pinch)", "হ্যান্ড ট্র্যাকিং (কাতানা ও পিন্চ)"), prefs.hands) { checked ->
                if (checked && !hasCamera()) cameraPerm.launch(Manifest.permission.CAMERA)
                else prefs.hands = checked
            })
            addView(divider())
            addView(toggleRow(tr("Gaze to Select (Hands-free)", "তাকিয়ে সিলেক্ট (গেজ ক্লিক)"), prefs.dwell) { prefs.dwell = it })
            addView(divider())
            addView(toggleRow(tr("ARCore 6DoF Room Mode (Optional)", "ARCore 6DoF রুম স্ক্যান (ঐচ্ছিক)"), prefs.room) { checked ->
                if (checked && !hasCamera()) cameraPerm.launch(Manifest.permission.CAMERA)
                prefs.room = checked
            })
            addView(divider())
            addView(toggleRow(tr("Sound Effects & Key Clicks", "গেম ও কীবোর্ড সাউন্ড"), prefs.keySound) { prefs.keySound = it })
            addView(divider())
            addView(toggleRow(tr("Record VR Session (Movies/JIM-VR)", "ভিআর ভিডিও রেকর্ড করুন"), prefs.demo) { prefs.demo = it })
        }

        // 3. Optional Shizuku Phone Apps Card (Zero-Shizuku works for YouTube/Browser/Cinema/Games!)
        card {
            addView(label(tr("Phone Apps inside VR (Optional Shizuku)", "ফোনের অ্যাপ (ঐচ্ছিক Shizuku)"), 17f, 700, TEXT))
            val state = runCatching { ShellClient.state(this@StartActivity) }.getOrDefault(ShellClient.State.NOT_INSTALLED)
            val (msg, btn) = when (state) {
                ShellClient.State.NOT_INSTALLED -> tr(
                    "YouTube, Browser, Cinema, Places & 3D Games work WITHOUT Shizuku. Install Shizuku only if you also want native third-party Android apps as 3D windows.",
                    "ইউটিউব, ব্রাউজার, সিনেমা, প্লেস ও থ্রিডি গেম Shizuku ছাড়াই চলে। অন্য সব ফোন অ্যাপ উইন্ডো হিসেবে চালাতে চাইলে Shizuku ইন্সটল করুন।",
                ) to tr("Install Shizuku (Optional)", "Shizuku ইন্সটল (ঐচ্ছিক)")
                ShellClient.State.NOT_RUNNING -> tr("Shizuku installed. Open it and start via Wireless Debugging.", "Shizuku চালু করুন।") to tr("Open Shizuku", "Shizuku খুলুন")
                ShellClient.State.NO_PERMISSION -> tr("Shizuku running — tap to authorize JIM-VR.", "Shizuku চালু আছে — অনুমতি দিন।") to tr("Grant Shizuku Permission", "অনুমতি দিন")
                ShellClient.State.READY -> tr("✓ Shizuku Connected — All phone apps ready as 3D windows!", "✓ Shizuku যুক্ত — ফোনের সব অ্যাপ থ্রিডি উইন্ডোতে চলবে!") to null
            }
            addView(body(msg, bottom = if (btn != null) 12 else 0))
            if (btn != null) addView(pill(btn, Pill.Tinted) { resolveShizuku(state) })
        }

        // 4. Optional PC Screen Card
        card {
            addView(label(tr("PC Screen Mirror (Wi-Fi / USB)", "পিসি স্ক্রিন মিরর (Wi-Fi / USB)"), 17f, 700, TEXT))
            addView(body(tr("Enter your PC LAN IP (e.g. 192.168.1.20) or 'usb'. Leave empty if not streaming a PC.", "পিসি আইপি বা 'usb' দিন, না লাগলে খালি রাখুন।")))
            val input = EditText(this@StartActivity).apply {
                hint = "192.168.1.20  or  usb"
                setHintTextColor(TEXT_3)
                setTextColor(TEXT)
                textSize = 16f
                isSingleLine = true
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                imeOptions = EditorInfo.IME_ACTION_DONE
                setText(prefs.pcAddress)
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(FIELD) }
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            addView(input, MATCH_PARENT, WRAP_CONTENT)
            fun save() {
                val raw = input.text.toString().trim()
                prefs.pcAddress = when {
                    raw.isEmpty() -> ""
                    raw.equals(PcStreamProtocol.USB_ALIAS, true) -> PcStreamProtocol.USB_ALIAS
                    else -> PcStreamProtocol.parseAddress(raw)?.let { "${it.first}:${it.second}" } ?: prefs.pcAddress
                }
            }
            savePc = ::save
            input.setOnEditorActionListener { _, _, _ -> save(); input.clearFocus(); true }
        }

        list.addView(label("JIM-VR v4.0 · 4K HD Spatial XR · GPL-3.0 Open Source", 12f, 400, TEXT_3).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), 0)
        })
    }

    private fun launchVr(stereo: Boolean) {
        savePc?.invoke()
        prefs.stereo = stereo
        if (!hasCamera()) {
            prefs.room = false
        }
        startActivity(Intent(this, VrActivity::class.java))
    }

    private fun resolveShizuku(state: ShellClient.State) {
        runCatching {
            when (state) {
                ShellClient.State.NOT_INSTALLED ->
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${ShellClient.SHIZUKU}")))
                ShellClient.State.NOT_RUNNING ->
                    startActivity(packageManager.getLaunchIntentForPackage(ShellClient.SHIZUKU)!!)
                ShellClient.State.NO_PERMISSION -> Shizuku.requestPermission(1)
                ShellClient.State.READY -> Unit
            }
        }.onFailure {
            Toast.makeText(this, "Could not open Shizuku", Toast.LENGTH_SHORT).show()
        }
    }

    // ---- Dark VisionOS UI Helpers ----

    private enum class Pill { Primary, Secondary, Tinted, Accent }

    private fun card(bgColor: Int = CARD, build: LinearLayout.() -> Unit) {
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(bgColor)
                setStroke(dp(1), 0x22FFFFFF)
            }
            build()
        }
        list.addView(view, params(bottom = 14))
    }

    private fun body(value: String, bottom: Int = 10) = label(value, 14f, 400, TEXT_2).apply {
        setPadding(0, dp(4), 0, dp(bottom))
        setLineSpacing(0f, 1.18f)
    }

    private fun divider() = View(this).apply {
        setBackgroundColor(SEPARATOR)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, maxOf(1, (resources.displayMetrics.density * 0.6f).toInt()))
    }

    private fun toggleRow(title: String, value: Boolean, change: (Boolean) -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
        }
        row.addView(label(title, 15f, 500, TEXT), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { rightMargin = dp(8) })
        row.addView(IosSwitch(this).apply { contentDescription = title; setChecked(value); onCheckedChange = change })
        return row
    }

    private fun pill(value: String, style: Pill, compact: Boolean = false, action: () -> Unit): View {
        val h = if (compact) 38 else if (style == Pill.Tinted) 44 else 54
        val fg = if (style == Pill.Primary || style == Pill.Accent) 0xFF04131E.toInt() else TEXT
        return label(value, if (compact) 13f else if (style == Pill.Tinted) 15f else 17f, 700, fg).apply {
            gravity = Gravity.CENTER
            minHeight = dp(h)
            if (compact) setPadding(dp(14), 0, dp(14), 0)
            val shape = GradientDrawable().apply {
                cornerRadius = dp(h / 2).toFloat()
                setColor(
                    when (style) {
                        Pill.Primary -> Color.WHITE
                        Pill.Accent -> ACCENT
                        Pill.Secondary -> 0xFF1E293B.toInt()
                        Pill.Tinted -> FIELD
                    },
                )
            }
            background = RippleDrawable(ColorStateList.valueOf(0x28000000), shape, null)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
    }

    private fun label(value: String, size: Float, weight: Int, color: Int) = TextView(this).apply {
        text = value
        textSize = size
        val fontRes = if (value.any { it.code in 0x0980..0x09FF }) R.font.hind_siliguri else R.font.inter
        runCatching { typeface = resources.getFont(fontRes) }
        if (weight >= 650) paint.isFakeBoldText = true
        setTextColor(color)
        setLineSpacing(0f, 1.15f)
    }

    private fun params(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, dp(top), 0, dp(bottom)) }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        val TEXT = 0xFFFFFFFF.toInt()
        val TEXT_2 = 0xFFCBD5E1.toInt()
        val TEXT_3 = 0xFF94A3B8.toInt()
        val ACCENT = 0xFF38BDF8.toInt()
        val GREEN = 0xFF34D399.toInt()
        val CARD = 0xFF111827.toInt()
        val FIELD = 0xFF1F2937.toInt()
        val SEPARATOR = 0xFF283548.toInt()
    }
}
