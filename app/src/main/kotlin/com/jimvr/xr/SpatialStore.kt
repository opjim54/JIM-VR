package com.jimvr.xr

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A window placement as stored: position in the saved room's frame (metres), orientation and size. */
class PlacedWindow(
    /** 0 = app window, 1 = PC screen. */
    val kind: Int,
    /** App component ("package/activity"); empty for the PC screen. */
    val component: String,
    val x: Float, val y: Float, val z: Float,
    val yaw: Float, val pitch: Float, val scale: Float,
    val distance: Float, val size: Float,
    val pixelW: Int, val pixelH: Int,
) {
    companion object {
        const val APP = 0
        const val PC = 1
    }
}

/**
 * Persistent spatial memory in the app's private storage: the room map (room.txt: surfaces + 3D points) and
 * where each window was left (layout.txt, in the saved room's coordinate frame). A backup bundles both into one
 * text file that the user exports and restores from the start screen; nothing is sent anywhere.
 *
 *     loomis-layout 1
 *     A <component> <pxW> <pxH> x y z yaw pitch scale distance size
 *     P <pxW> <pxH> x y z yaw pitch scale distance size
 */
object SpatialStore {
    const val MAP_FILE = Room.MAP_FILE
    const val LAYOUT_FILE = "layout.txt"
    /** Copy of the map before the last overwrite, so a rescan can be undone. */
    const val PREVIOUS_FILE = "room-previous.txt"
    const val LAYOUT_VERSION = 1
    const val BACKUP_VERSION = 1
    /** Safety limits for imported files (far above any real room). */
    private const val MAX_CHARS = 64 * 1024 * 1024
    private const val BACKUP_ROOM = "#room"
    private const val BACKUP_LAYOUT = "#layout"
    private const val BACKUP_END = "#end"

    private fun file(context: Context, name: String) = File(context.applicationContext.filesDir, name)

    fun readMap(context: Context): String? = runCatching { file(context, MAP_FILE).takeIf { it.isFile }?.readText() }.getOrNull()
    fun readLayout(context: Context): String? = runCatching { file(context, LAYOUT_FILE).takeIf { it.isFile }?.readText() }.getOrNull()
    fun hasPrevious(context: Context): Boolean = runCatching {
        val f = file(context, PREVIOUS_FILE)
        f.isFile && RoomMap.parse(f.readText()) != null
    }.getOrDefault(false)

    /** Saves a newly scanned map. The map that was there before is kept as [PREVIOUS_FILE] so it can be recovered. */
    fun writeMap(context: Context, text: String) {
        runCatching {
            val f = file(context, MAP_FILE)
            val old = f.takeIf { it.isFile }?.readText()
            if (old != null && old != text && RoomMap.parse(old) != null) file(context, PREVIOUS_FILE).writeText(old)
            f.writeText(text)
        }
    }

    /** Saves the window layout; null removes it (nothing placed / room frame changed). */
    fun writeLayout(context: Context, text: String?) {
        runCatching {
            val f = file(context, LAYOUT_FILE)
            if (text == null || text.isEmpty()) f.delete() else f.writeText(text)
        }
    }

    /** Puts the map from before the last rescan back and forgets the window layout that belonged to the newer map. */
    fun restorePrevious(context: Context): Boolean = runCatching {
        val prev = file(context, PREVIOUS_FILE).takeIf { it.isFile }?.readText() ?: return false
        if (RoomMap.parse(prev) == null) return false
        file(context, MAP_FILE).writeText(prev)
        file(context, PREVIOUS_FILE).delete()
        file(context, LAYOUT_FILE).delete()
        true
    }.getOrDefault(false)

    // ---------------------------------------------------------------- window layout

    fun formatLayout(list: List<PlacedWindow>): String {
        val sb = StringBuilder("JIM-VR-layout $LAYOUT_VERSION\n")
        for (w in list) {
            if (w.kind == PlacedWindow.PC) sb.append("P")
            else sb.append("A ").append(w.component.replace(' ', '_'))
            sb.append(' ').append(w.pixelW).append(' ').append(w.pixelH)
            for (v in floatArrayOf(w.x, w.y, w.z, w.yaw, w.pitch, w.scale, w.distance, w.size)) sb.append(' ').append(v)
            sb.append('\n')
        }
        return sb.toString()
    }

    /** null if the text is not a layout this version understands (an empty layout is an empty list). */
    fun parseLayout(text: String?): List<PlacedWindow>? {
        if (text.isNullOrBlank()) return emptyList()
        if (text.length > MAX_CHARS) return null
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty() || lines[0] != "JIM-VR-layout $LAYOUT_VERSION") return null
        val out = ArrayList<PlacedWindow>()
        for (line in lines.drop(1)) {
            val p = line.split(' ').filter { it.isNotEmpty() }
            val kind = when (p.getOrNull(0)) { "A" -> PlacedWindow.APP; "P" -> PlacedWindow.PC; else -> return null }
            val at = if (kind == PlacedWindow.APP) 2 else 1
            // Check the field count before reading the component, so a cut-off line ("A") is rejected instead of crashing.
            if (p.size != at + 10) return null
            val component = if (kind == PlacedWindow.APP) p[1] else ""
            val pxW = p[at].toIntOrNull() ?: return null
            val pxH = p[at + 1].toIntOrNull() ?: return null
            val f = FloatArray(8)
            for (i in f.indices) {
                val v = p[at + 2 + i].toFloatOrNull() ?: return null
                if (!v.isFinite()) return null
                f[i] = v
            }
            if (pxW !in 100..8000 || pxH !in 100..8000) return null
            out += PlacedWindow(kind, component, f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], pxW, pxH)
        }
        return out
    }

    // ---------------------------------------------------------------- backup bundle

    /** null if there is no saved room to export. */
    fun backupText(context: Context): String? {
        val room = readMap(context)?.takeIf { RoomMap.parse(it) != null } ?: return null
        val layout = readLayout(context).orEmpty().let { if (parseLayout(it) != null) it else "" }
        val sb = StringBuilder("JIM-VR-backup $BACKUP_VERSION\n")
        sb.append(BACKUP_ROOM).append('\n').append(room.trimEnd()).append('\n')
        sb.append(BACKUP_LAYOUT).append('\n')
        if (layout.isNotEmpty()) sb.append(layout.trimEnd()).append('\n')
        sb.append(BACKUP_END).append('\n')
        return sb.toString()
    }

    fun backupName(): String = "JIM-VR-backup-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".txt"

    /**
     * Restores room and window layout from a backup text. Returns a short status line; throws
     * IllegalArgumentException with a readable reason if the text isn't a usable Loomis backup (nothing is changed then).
     */
    fun restoreBackup(context: Context, text: String): String {
        if (text.length > MAX_CHARS) throw IllegalArgumentException("That file is too big to be a Loomis backup")
        val lines = text.replace("\r\n", "\n").split('\n')
        if (lines.firstOrNull()?.trim() != "JIM-VR-backup $BACKUP_VERSION") throw IllegalArgumentException("That isn't a Loomis backup file")
        val roomStart = lines.indexOfFirst { it.trim() == BACKUP_ROOM }
        val layoutStart = lines.indexOfFirst { it.trim() == BACKUP_LAYOUT }
        val end = lines.indexOfFirst { it.trim() == BACKUP_END }
        if (roomStart < 0 || layoutStart < 0 || end < 0 || layoutStart < roomStart || end < layoutStart)
            throw IllegalArgumentException("The backup file is incomplete")
        val room = lines.subList(roomStart + 1, layoutStart).joinToString("\n").trim()
        val layout = lines.subList(layoutStart + 1, end).joinToString("\n").trim()
        val map = RoomMap.parse(room) ?: throw IllegalArgumentException("The room data in this backup can't be read")
        val places = parseLayout(layout) ?: throw IllegalArgumentException("The window data in this backup can't be read")
        writeMap(context, room)
        // The backup's layout belongs to the backup's room frame; never mix it with a different older layout.
        writeLayout(context, if (layout.isEmpty()) null else layout)
        val w = places.size
        return "Restored: ${map.walls.size} surfaces, ${map.points.size} points" + (if (w > 0) ", $w windows" else "")
    }

    /** One line for the start screen: what spatial memory is stored on the phone right now. */
    fun summary(context: Context): String {
        val room = readMap(context)?.let { RoomMap.parse(it) } ?: return "No room saved yet. Start VR to scan your room."
        val places = parseLayout(readLayout(context)) ?: emptyList()
        val parts = ArrayList<String>()
        parts += room.walls.size.toString() + " surfaces"
        parts += String.format(Locale.US, "%,d", room.points.size) + " 3D points"
        if (places.isNotEmpty()) parts += places.size.toString() + (if (places.size == 1) " window" else " windows")
        return "Saved on this phone: " + parts.joinToString(", ") + "."
    }
}
