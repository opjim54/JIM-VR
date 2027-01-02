package com.jimvr.xr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.ceil

class Tex(val id: Int, val width: Int, val height: Int)

enum class Glyph {
    APPS, ENVIRONMENT, SETTINGS, EXIT, CLOSE, BACK, ROTATE, MINUS, PLUS, NEAR, FAR, CORNER,
    CINEMA, ARRANGE, RECENTER, IMMERSE, SCREEN, KEYBOARD, SHIFT, DELETE, MIC, EMOJI,
    PLAY, PAUSE, REWIND, FORWARD, VOLUME_DOWN, VOLUME_UP, RELOAD, HOME_ROOM, GRAB_HAND, MORE
}

enum class DockIcon {
    YOUTUBE, BROWSER, CINEMA, KOPA, APPS, MORE,
    PLACES, GAMES_3D, HORROR, COASTER, BOWLING, WEBXR, PERF,
    NOTES, CALCULATOR, CLOCK, LANG_BN,
    KEYBOARD, RECORD, PC_SCREEN, LENS, ABOUT, MY_ROOM
}

/**
 * Bilingual English + বাংলা OpenGL texture text renderer + glossy VisionOS/Meta Quest/Batash
 * squircle icon generator (100% SIL OFL fonts: Inter + Hind Siliguri; zero proprietary fonts).
 */
class TextPainter(context: Context) {
    private val interFont: Typeface = runCatching { context.resources.getFont(R.font.inter) }.getOrDefault(Typeface.SANS_SERIF)
    private val banglaFont: Typeface = runCatching { context.resources.getFont(R.font.hind_siliguri) }.getOrDefault(Typeface.SANS_SERIF)

    private val cache = object : LinkedHashMap<String, Tex>(96, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, Tex>): Boolean {
            if (size <= 450) return false
            Gl.delete(eldest.value.id)
            return true
        }
    }
    private val glyphs = HashMap<Glyph, Tex>()
    private val dockIcons = HashMap<DockIcon, Tex>()

    private fun hasBangla(s: String): Boolean = s.any { it.code in 0x0980..0x09FF }

    fun text(value: String, weight: Int = 500, maxEm: Float = 40f, sf: Boolean = false): Tex =
        cache.getOrPut("${if (sf) "k" else "u"}$weight|$maxEm|$value") {
            val isBn = hasBangla(value)
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = if (isBn) banglaFont else interFont
                if (!isBn && android.os.Build.VERSION.SDK_INT >= 26) {
                    runCatching { fontVariationSettings = "'wght' $weight" }
                } else if (weight >= 650) {
                    isFakeBoldText = true
                }
                setShadowLayer(if (sf) 4f else 6.5f, 0f, 1.2f, if (sf) 0x88000000.toInt() else 0xE0000000.toInt())
                textSize = PX
                color = Color.WHITE
            }
            val safe = value.ifEmpty { " " }
            val line = TextUtils.ellipsize(safe, paint, maxEm * PX, TextUtils.TruncateAt.END).toString()
            val m = paint.fontMetrics
            val bitmap = Bitmap.createBitmap(
                ceil(paint.measureText(line)).toInt().coerceAtLeast(1) + 18,
                ceil(m.descent - m.ascent).toInt().coerceAtLeast(1) + 6,
                Bitmap.Config.ARGB_8888,
            )
            Canvas(bitmap).drawText(line, 9f, -m.ascent + 2f, paint)
            upload(bitmap)
        }

    /** Generates vibrant glossy squircle icons matching user's reference VisionOS / Batash floating dock & More panel. */
    fun dockIcon(icon: DockIcon): Tex = dockIcons.getOrPut(icon) {
        val sz = 192
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val (topCol, botCol) = when (icon) {
            DockIcon.YOUTUBE -> 0xFFFF2B2B.toInt() to 0xFFC81010.toInt()
            DockIcon.BROWSER -> 0xFF38BDF8.toInt() to 0xFF1D4ED8.toInt()
            DockIcon.CINEMA -> 0xFF8B5CF6.toInt() to 0xFF5B21B6.toInt()
            DockIcon.KOPA -> 0xFFF97316.toInt() to 0xFFDC2626.toInt()
            DockIcon.APPS -> 0xFF22C55E.toInt() to 0xFF15803D.toInt()
            DockIcon.MORE -> 0xFF475569.toInt() to 0xFF1E293B.toInt()
            DockIcon.PLACES -> 0xFF34D399.toInt() to 0xFF059669.toInt()
            DockIcon.GAMES_3D -> 0xFFFB923C.toInt() to 0xFFEA580C.toInt()
            DockIcon.HORROR -> 0xFFDC2626.toInt() to 0xFF450A0A.toInt()
            DockIcon.COASTER -> 0xFF06B6D4.toInt() to 0xFF1D4ED8.toInt()
            DockIcon.BOWLING -> 0xFFA855F7.toInt() to 0xFF4C1D95.toInt()
            DockIcon.WEBXR -> 0xFF14B8A6.toInt() to 0xFF0F766E.toInt()
            DockIcon.PERF -> 0xFF10B981.toInt() to 0xFF065F46.toInt()
            DockIcon.NOTES -> 0xFFFBBF24.toInt() to 0xFFD97706.toInt()
            DockIcon.CALCULATOR -> 0xFFFB923C.toInt() to 0xFFC2410C.toInt()
            DockIcon.CLOCK -> 0xFF334155.toInt() to 0xFF0F172A.toInt()
            DockIcon.LANG_BN -> 0xFFEC4899.toInt() to 0xFFBE185D.toInt()
            DockIcon.KEYBOARD -> 0xFF64748B.toInt() to 0xFF334155.toInt()
            DockIcon.RECORD -> 0xFFEF4444.toInt() to 0xFFB91C1C.toInt()
            DockIcon.PC_SCREEN -> 0xFF3B82F6.toInt() to 0xFF1D4ED8.toInt()
            DockIcon.LENS -> 0xFF6366F1.toInt() to 0xFF4338CA.toInt()
            DockIcon.ABOUT -> 0xFFF43F5E.toInt() to 0xFF9D174D.toInt()
            DockIcon.MY_ROOM -> 0xFF334155.toInt() to 0xFF1E293B.toInt()
        }
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, sz.toFloat(), topCol, botCol, Shader.TileMode.CLAMP)
        }
        val r = sz * 0.24f
        c.drawRoundRect(RectF(6f, 6f, sz - 6f, sz - 6f), r, r, bg)
        // Subtle VisionOS top gloss sheen
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 6f, 0f, sz * 0.55f, 0x45FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(RectF(8f, 8f, sz - 8f, sz * 0.54f), r, r, sheen)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 11f
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 64f; typeface = interFont; textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }

        when (icon) {
            DockIcon.YOUTUBE -> {
                c.drawPath(Path().apply { moveTo(74f, 60f); lineTo(138f, 96f); lineTo(74f, 132f); close() }, fill)
            }
            DockIcon.BROWSER -> {
                c.drawPath(Path().apply { moveTo(142f, 50f); lineTo(50f, 90f); lineTo(90f, 102f); lineTo(102f, 142f); close() }, fill)
            }
            DockIcon.CINEMA -> {
                c.drawRoundRect(42f, 52f, 150f, 140f, 14f, 14f, stroke)
                c.drawPath(Path().apply { moveTo(86f, 76f); lineTo(118f, 96f); lineTo(86f, 116f); close() }, fill)
            }
            DockIcon.KOPA -> {
                // Sleek diagonal katana blade + golden handguard
                val blade = Path().apply { moveTo(146f, 44f); lineTo(156f, 54f); lineTo(86f, 126f); lineTo(74f, 114f); close() }
                c.drawPath(blade, fill)
                c.drawLine(62f, 102f, 96f, 136f, Paint(stroke).apply { color = 0xFFFDE047.toInt(); strokeWidth = 13f })
                c.drawLine(46f, 146f, 76f, 116f, Paint(stroke).apply { strokeWidth = 14f })
            }
            DockIcon.APPS -> {
                for (row in 0..2) for (col in 0..2) c.drawCircle(60f + col * 36f, 60f + row * 36f, 11f, fill)
            }
            DockIcon.MORE -> {
                for (col in 0..2) c.drawCircle(56f + col * 40f, 96f, 12f, fill)
            }
            DockIcon.PLACES -> {
                c.drawPath(Path().apply { moveTo(38f, 138f); lineTo(78f, 72f); lineTo(106f, 110f); lineTo(126f, 84f); lineTo(154f, 138f); close() }, fill)
                c.drawCircle(132f, 58f, 14f, fill)
            }
            DockIcon.GAMES_3D -> {
                c.drawRoundRect(40f, 68f, 152f, 128f, 28f, 28f, stroke)
                c.drawLine(66f, 98f, 92f, 98f, stroke); c.drawLine(79f, 85f, 79f, 111f, stroke)
                c.drawCircle(122f, 90f, 7f, fill); c.drawCircle(134f, 104f, 7f, fill)
            }
            DockIcon.HORROR -> {
                // Spooky glowing ghost / skull silhouette
                c.drawCircle(96f, 86f, 44f, stroke)
                c.drawCircle(78f, 84f, 9f, fill); c.drawCircle(114f, 84f, 9f, fill)
                c.drawLine(78f, 118f, 114f, 118f, stroke)
                c.drawLine(88f, 118f, 88f, 134f, stroke); c.drawLine(104f, 118f, 104f, 134f, stroke)
            }
            DockIcon.COASTER -> {
                // Thrilling roller coaster hills + loop curve
                val p = Path().apply {
                    moveTo(36f, 134f); cubicTo(66f, 52f, 96f, 52f, 112f, 118f)
                    cubicTo(124f, 152f, 144f, 72f, 158f, 92f)
                }
                c.drawPath(p, stroke)
                c.drawCircle(78f, 74f, 11f, fill)
            }
            DockIcon.BOWLING -> {
                // Bowling ball + 3 finger holes!
                c.drawCircle(96f, 98f, 48f, fill)
                val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF4C1D95.toInt(); style = Paint.Style.FILL }
                c.drawCircle(86f, 78f, 8f, hole); c.drawCircle(108f, 76f, 8f, hole); c.drawCircle(98f, 96f, 8f, hole)
            }
            DockIcon.WEBXR -> {
                // Immersive 360° VR Globe
                c.drawCircle(96f, 96f, 48f, stroke)
                c.drawOval(RectF(68f, 48f, 124f, 144f), stroke)
                c.drawLine(48f, 96f, 144f, 96f, stroke)
            }
            DockIcon.PERF -> {
                // Live FPS / GPU Performance Speedometer
                c.drawArc(RectF(46f, 52f, 146f, 152f), 160f, 220f, false, stroke)
                c.drawLine(96f, 104f, 130f, 76f, stroke)
                c.drawCircle(96f, 104f, 9f, fill)
            }
            DockIcon.NOTES -> {
                c.drawRoundRect(52f, 44f, 140f, 148f, 14f, 14f, stroke)
                c.drawLine(72f, 78f, 120f, 78f, stroke); c.drawLine(72f, 102f, 120f, 102f, stroke); c.drawLine(72f, 126f, 104f, 126f, stroke)
            }
            DockIcon.CALCULATOR -> {
                c.drawRoundRect(52f, 42f, 140f, 150f, 14f, 14f, stroke)
                c.drawRect(68f, 58f, 124f, 76f, fill)
                for (r2 in 0..1) for (c2 in 0..2) c.drawCircle(74f + c2 * 22f, 100f + r2 * 24f, 7f, fill)
            }
            DockIcon.CLOCK -> {
                c.drawCircle(96f, 96f, 48f, stroke)
                c.drawLine(96f, 96f, 96f, 64f, stroke); c.drawLine(96f, 96f, 122f, 108f, stroke)
            }
            DockIcon.LANG_BN -> {
                c.drawText("ব/A", 96f, 118f, txt.apply { typeface = banglaFont; textSize = 58f })
            }
            DockIcon.KEYBOARD -> {
                c.drawText("Aa", 96f, 118f, txt.apply { textSize = 72f })
            }
            DockIcon.RECORD -> {
                c.drawCircle(96f, 96f, 46f, stroke)
                c.drawCircle(96f, 96f, 22f, fill)
            }
            DockIcon.PC_SCREEN -> {
                c.drawRoundRect(40f, 52f, 152f, 122f, 12f, 12f, stroke)
                c.drawLine(96f, 122f, 96f, 144f, stroke); c.drawLine(68f, 144f, 124f, 144f, stroke)
            }
            DockIcon.LENS -> {
                c.drawOval(RectF(36f, 62f, 156f, 130f), stroke)
                c.drawCircle(96f, 96f, 18f, fill)
            }
            DockIcon.ABOUT -> {
                c.drawText("✦", 96f, 122f, txt.apply { textSize = 84f })
            }
            DockIcon.MY_ROOM -> {
                c.drawPath(Path().apply { moveTo(96f, 46f); lineTo(150f, 94f); lineTo(136f, 94f); lineTo(136f, 144f); lineTo(56f, 144f); lineTo(56f, 94f); lineTo(42f, 94f); close() }, fill)
            }
        }
        upload(bmp)
    }

    fun glyph(glyph: Glyph): Tex = glyphs.getOrPut(glyph) {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(line).apply { style = Paint.Style.FILL }
        when (glyph) {
            Glyph.APPS -> for (i in 0..8) c.drawCircle(24f + i % 3 * 24, 24f + i / 3 * 24, 8.5f, fill)
            Glyph.ENVIRONMENT -> {
                c.drawPath(Path().apply { moveTo(10f, 76f); lineTo(38f, 32f); lineTo(54f, 56f); lineTo(64f, 44f); lineTo(86f, 76f); close() }, fill)
                c.drawCircle(70f, 26f, 9f, fill)
            }
            Glyph.SETTINGS -> for ((y, x) in listOf(26f to 62f, 48f to 34f, 70f to 56f)) {
                c.drawLine(16f, y, 80f, y, line); c.drawCircle(x, y, 11f, fill)
            }
            Glyph.EXIT -> {
                c.drawPath(Path().apply { moveTo(50f, 18f); lineTo(22f, 18f); lineTo(22f, 78f); lineTo(50f, 78f) }, line)
                c.drawLine(42f, 48f, 80f, 48f, line)
                c.drawPath(Path().apply { moveTo(66f, 33f); lineTo(81f, 48f); lineTo(66f, 63f) }, line)
            }
            Glyph.CLOSE -> { c.drawLine(30f, 30f, 66f, 66f, line); c.drawLine(66f, 30f, 30f, 66f, line) }
            Glyph.BACK -> c.drawPath(Path().apply { moveTo(56f, 26f); lineTo(34f, 48f); lineTo(56f, 70f) }, line)
            Glyph.ROTATE, Glyph.RELOAD -> {
                c.drawArc(24f, 24f, 72f, 72f, -50f, 290f, false, line)
                c.drawPath(Path().apply { moveTo(64f, 14f); lineTo(64f, 31f); lineTo(81f, 31f) }, line)
            }
            Glyph.FAR, Glyph.NEAR -> {
                val up = glyph == Glyph.FAR
                c.drawLine(48f, 26f, 48f, 70f, line)
                val tip = if (up) 26f else 70f
                val back = if (up) 42f else 54f
                c.drawPath(Path().apply { moveTo(32f, back); lineTo(48f, tip); lineTo(64f, back) }, line)
                c.drawLine(if (up) 34f else 24f, if (up) 14f else 82f, if (up) 62f else 72f, if (up) 14f else 82f, line)
            }
            Glyph.CORNER -> c.drawArc(RectF(-34f, -34f, 74f, 74f), 0f, 90f, false, line.apply { strokeWidth = 11f })
            Glyph.MINUS -> c.drawLine(28f, 48f, 68f, 48f, line)
            Glyph.PLUS -> { c.drawLine(28f, 48f, 68f, 48f, line); c.drawLine(48f, 28f, 48f, 68f, line) }
            Glyph.CINEMA -> {
                c.drawRoundRect(10f, 22f, 86f, 66f, 8f, 8f, line)
                c.drawPath(Path().apply { moveTo(41f, 33f); lineTo(41f, 55f); lineTo(59f, 44f); close() }, fill)
                c.drawLine(32f, 79f, 64f, 79f, line)
            }
            Glyph.ARRANGE -> {
                c.drawRoundRect(8f, 34f, 28f, 66f, 5f, 5f, line)
                c.drawRoundRect(36f, 26f, 60f, 62f, 5f, 5f, line)
                c.drawRoundRect(68f, 34f, 88f, 66f, 5f, 5f, line)
            }
            Glyph.RECENTER -> {
                c.drawCircle(48f, 48f, 22f, line); c.drawCircle(48f, 48f, 6f, fill)
                c.drawLine(48f, 8f, 48f, 22f, line); c.drawLine(48f, 74f, 48f, 88f, line)
                c.drawLine(8f, 48f, 22f, 48f, line); c.drawLine(74f, 48f, 88f, 48f, line)
            }
            Glyph.IMMERSE -> {
                c.drawCircle(48f, 48f, 32f, line)
                c.drawArc(RectF(22f, 22f, 74f, 74f), 90f, 180f, true, fill)
            }
            Glyph.SCREEN -> {
                c.drawRoundRect(10f, 18f, 86f, 60f, 8f, 8f, line)
                c.drawLine(48f, 60f, 48f, 79f, line); c.drawLine(30f, 80f, 66f, 80f, line)
            }
            Glyph.KEYBOARD -> {
                c.drawRoundRect(8f, 24f, 88f, 74f, 10f, 10f, line)
                c.drawLine(28f, 62f, 68f, 62f, line)
            }
            Glyph.SHIFT -> c.drawPath(Path().apply {
                moveTo(48f, 18f); lineTo(80f, 52f); lineTo(62f, 52f); lineTo(62f, 76f); lineTo(34f, 76f); lineTo(34f, 52f); lineTo(16f, 52f); close()
            }, line)
            Glyph.DELETE -> {
                c.drawPath(Path().apply { moveTo(30f, 16f); lineTo(82f, 16f); lineTo(82f, 80f); lineTo(30f, 80f); lineTo(10f, 48f); close() }, line)
                c.drawLine(46f, 35f, 66f, 61f, line); c.drawLine(66f, 35f, 46f, 61f, line)
            }
            Glyph.MIC -> {
                c.drawRoundRect(38f, 10f, 58f, 52f, 10f, 10f, fill)
                c.drawArc(RectF(26f, 24f, 70f, 62f), 0f, 180f, false, line)
                c.drawLine(48f, 62f, 48f, 80f, line)
            }
            Glyph.EMOJI -> {
                c.drawCircle(48f, 48f, 33f, fill)
                val cut = Paint(line).apply { style = Paint.Style.FILL; xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
                c.drawCircle(36f, 39f, 5f, cut); c.drawCircle(60f, 39f, 5f, cut)
                c.drawArc(RectF(29f, 42f, 67f, 68f), 0f, 180f, true, cut)
            }
            Glyph.PLAY -> c.drawPath(Path().apply { moveTo(34f, 22f); lineTo(74f, 48f); lineTo(34f, 74f); close() }, fill)
            Glyph.PAUSE -> { c.drawRoundRect(28f, 22f, 42f, 74f, 4f, 4f, fill); c.drawRoundRect(54f, 22f, 68f, 74f, 4f, 4f, fill) }
            Glyph.REWIND -> {
                c.drawPath(Path().apply { moveTo(46f, 26f); lineTo(18f, 48f); lineTo(46f, 70f); close() }, fill)
                c.drawPath(Path().apply { moveTo(76f, 26f); lineTo(48f, 48f); lineTo(76f, 70f); close() }, fill)
            }
            Glyph.FORWARD -> {
                c.drawPath(Path().apply { moveTo(20f, 26f); lineTo(48f, 48f); lineTo(20f, 70f); close() }, fill)
                c.drawPath(Path().apply { moveTo(50f, 26f); lineTo(78f, 48f); lineTo(50f, 70f); close() }, fill)
            }
            Glyph.VOLUME_DOWN -> {
                c.drawPath(Path().apply { moveTo(18f, 38f); lineTo(34f, 38f); lineTo(52f, 22f); lineTo(52f, 74f); lineTo(34f, 58f); lineTo(18f, 58f); close() }, fill)
                c.drawLine(64f, 48f, 78f, 48f, line)
            }
            Glyph.VOLUME_UP -> {
                c.drawPath(Path().apply { moveTo(16f, 38f); lineTo(32f, 38f); lineTo(50f, 22f); lineTo(50f, 74f); lineTo(32f, 58f); lineTo(16f, 58f); close() }, fill)
                c.drawArc(RectF(50f, 28f, 74f, 68f), -50f, 100f, false, line)
                c.drawArc(RectF(58f, 18f, 86f, 78f), -55f, 110f, false, line)
            }
            Glyph.HOME_ROOM -> c.drawPath(Path().apply { moveTo(48f, 16f); lineTo(82f, 48f); lineTo(72f, 48f); lineTo(72f, 78f); lineTo(24f, 78f); lineTo(24f, 48f); lineTo(14f, 48f); close() }, fill)
            Glyph.GRAB_HAND -> {
                c.drawRoundRect(30f, 44f, 66f, 78f, 14f, 14f, fill)
                c.drawLine(36f, 48f, 36f, 24f, line); c.drawLine(48f, 46f, 48f, 18f, line); c.drawLine(60f, 48f, 60f, 26f, line)
            }
            Glyph.MORE -> { c.drawCircle(24f, 48f, 7f, fill); c.drawCircle(48f, 48f, 7f, fill); c.drawCircle(72f, 48f, 7f, fill) }
        }
        upload(bitmap)
    }

    private fun upload(bitmap: Bitmap) = Tex(Gl.texture(bitmap), bitmap.width, bitmap.height).also { bitmap.recycle() }

    companion object {
        const val PX = 56f
    }
}
