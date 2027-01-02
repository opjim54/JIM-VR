package com.jimvr.core.spatial

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class WorkspaceLayoutPreset {
    SINGLE,
    DUAL,
    TRIPLE,
    STACKED,
    CINEMA,
    CUSTOM
}

@Serializable
enum class WindowAnchorMode {
    WORLD_PINNED,
    SURFACE_WALL,
    SURFACE_DESK,
    HEAD_FOLLOW
}

@Serializable
enum class SpatialAppKind {
    BROWSER,
    YOUTUBE_WEB,
    MEDIA_PLAYER,
    GALLERY,
    FILE_MANAGER,
    NOTES,
    CALCULATOR,
    CALENDAR,
    CLOCK,
    CAMERA_OCR,
    DRAWING_STUDIO,
    MUSIC_PLAYER,
    PHONE_LINK,
    SHIZUKU_APP,
    SYSTEM_MONITOR,
    DOWNLOADS,
    SETTINGS_MINI
}

@Serializable
data class SpatialWindow(
    val id: String,
    val appKind: SpatialAppKind,
    val title: String,
    val targetPackage: String? = null,
    val targetUrl: String? = null,
    val xMeters: Float = 0f,
    val yMeters: Float = 0f,
    val distanceMeters: Float = 1.85f,
    val yawDeg: Float = 0f,
    val widthMeters: Float = 1.25f,
    val heightMeters: Float = 0.78f,
    val curved: Boolean = false,
    val minimized: Boolean = false,
    val maximized: Boolean = false,
    val anchorMode: WindowAnchorMode = WindowAnchorMode.WORLD_PINNED,
    val zOrder: Int = 0
)

@Serializable
data class WorkspaceSnapshot(
    val layout: WorkspaceLayoutPreset = WorkspaceLayoutPreset.SINGLE,
    val windows: List<SpatialWindow> = emptyList(),
    val activeWindowId: String? = null,
    val hiddenAll: Boolean = false
)

/**
 * Pure-JVM Spatial Window Manager supporting Single, Dual, Triple, Stacked, Cinema, and Custom
 * arrangements, full move/resize/min/max/close/pin/surface/head-follow controls, and safe JSON persistence.
 */
class SpatialWindowManager(initial: WorkspaceSnapshot = WorkspaceSnapshot()) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    var snapshot: WorkspaceSnapshot = initial
        private set

    private var nextZ = (initial.windows.maxOfOrNull { it.zOrder } ?: 0) + 1

    fun openWindow(
        id: String,
        appKind: SpatialAppKind,
        title: String,
        targetPackage: String? = null,
        targetUrl: String? = null
    ): WorkspaceSnapshot {
        val existing = snapshot.windows.firstOrNull { it.id == id }
        if (existing != null) {
            return focusWindow(id).let {
                updateWindow(id) { w -> w.copy(minimized = false) }
            }
        }
        val offsetIndex = snapshot.windows.size
        val defaultX = when (offsetIndex % 3) {
            0 -> 0f
            1 -> -1.15f
            else -> 1.15f
        }
        val defaultYaw = when (offsetIndex % 3) {
            0 -> 0f
            1 -> 18f
            else -> -18f
        }
        val created = SpatialWindow(
            id = id,
            appKind = appKind,
            title = title,
            targetPackage = targetPackage,
            targetUrl = targetUrl,
            xMeters = defaultX,
            yMeters = 0.04f,
            distanceMeters = 1.85f,
            yawDeg = defaultYaw,
            zOrder = nextZ++
        )
        snapshot = snapshot.copy(
            windows = snapshot.windows + created,
            activeWindowId = created.id,
            hiddenAll = false
        )
        return snapshot
    }

    fun closeWindow(id: String): WorkspaceSnapshot {
        val remaining = snapshot.windows.filterNot { it.id == id }
        val nextActive = if (snapshot.activeWindowId == id) remaining.maxByOrNull { it.zOrder }?.id else snapshot.activeWindowId
        snapshot = snapshot.copy(windows = remaining, activeWindowId = nextActive)
        return snapshot
    }

    fun focusWindow(id: String): WorkspaceSnapshot {
        if (snapshot.windows.none { it.id == id }) return snapshot
        return updateWindow(id) { it.copy(zOrder = nextZ++, minimized = false) }.also {
            snapshot = snapshot.copy(activeWindowId = id, hiddenAll = false)
        }
    }

    fun moveWindow(id: String, deltaX: Float, deltaY: Float, deltaDistance: Float = 0f): WorkspaceSnapshot {
        return updateWindow(id) { w ->
            w.copy(
                xMeters = (w.xMeters + deltaX).coerceIn(-2.8f, 2.8f),
                yMeters = (w.yMeters + deltaY).coerceIn(-1.2f, 1.4f),
                distanceMeters = (w.distanceMeters + deltaDistance).coerceIn(0.65f, 6.0f)
            )
        }.also {
            snapshot = snapshot.copy(layout = WorkspaceLayoutPreset.CUSTOM)
        }
    }

    fun resizeWindow(id: String, scaleFactor: Float): WorkspaceSnapshot {
        val s = scaleFactor.coerceIn(0.5f, 2.0f)
        return updateWindow(id) { w ->
            w.copy(
                widthMeters = (w.widthMeters * s).coerceIn(0.55f, 3.2f),
                heightMeters = (w.heightMeters * s).coerceIn(0.40f, 2.1f),
                maximized = false
            )
        }.also {
            snapshot = snapshot.copy(layout = WorkspaceLayoutPreset.CUSTOM)
        }
    }

    fun toggleMinimize(id: String): WorkspaceSnapshot =
        updateWindow(id) { it.copy(minimized = !it.minimized, maximized = false) }

    fun toggleMaximize(id: String): WorkspaceSnapshot =
        updateWindow(id) { w ->
            if (!w.maximized) {
                w.copy(maximized = true, minimized = false, xMeters = 0f, yMeters = 0.05f, widthMeters = 2.2f, heightMeters = 1.32f, curved = true)
            } else {
                w.copy(maximized = false, widthMeters = 1.25f, heightMeters = 0.78f, curved = false)
            }
        }

    fun setAnchorMode(id: String, mode: WindowAnchorMode): WorkspaceSnapshot =
        updateWindow(id) { w ->
            when (mode) {
                WindowAnchorMode.SURFACE_WALL -> w.copy(anchorMode = mode, distanceMeters = 2.3f, yMeters = 0.12f)
                WindowAnchorMode.SURFACE_DESK -> w.copy(anchorMode = mode, distanceMeters = 1.15f, yMeters = -0.22f)
                else -> w.copy(anchorMode = mode)
            }
        }

    fun toggleHideAll(): WorkspaceSnapshot {
        snapshot = snapshot.copy(hiddenAll = !snapshot.hiddenAll)
        return snapshot
    }

    fun applyLayout(preset: WorkspaceLayoutPreset): WorkspaceSnapshot {
        val ordered = snapshot.windows.sortedByDescending { it.zOrder }
        val updated = when (preset) {
            WorkspaceLayoutPreset.SINGLE -> ordered.mapIndexed { idx, w ->
                w.copy(
                    xMeters = 0f, yMeters = 0.04f, distanceMeters = 1.80f, yawDeg = 0f,
                    widthMeters = 1.48f, heightMeters = 0.90f, minimized = idx > 0, maximized = false, curved = false
                )
            }
            WorkspaceLayoutPreset.DUAL -> ordered.mapIndexed { idx, w ->
                when (idx) {
                    0 -> w.copy(xMeters = -0.78f, yMeters = 0.04f, distanceMeters = 1.90f, yawDeg = 14f, widthMeters = 1.28f, heightMeters = 0.82f, minimized = false, maximized = false, curved = false)
                    1 -> w.copy(xMeters = 0.78f, yMeters = 0.04f, distanceMeters = 1.90f, yawDeg = -14f, widthMeters = 1.28f, heightMeters = 0.82f, minimized = false, maximized = false, curved = false)
                    else -> w.copy(minimized = true)
                }
            }
            WorkspaceLayoutPreset.TRIPLE -> ordered.mapIndexed { idx, w ->
                when (idx) {
                    0 -> w.copy(xMeters = 0f, yMeters = 0.04f, distanceMeters = 2.05f, yawDeg = 0f, widthMeters = 1.16f, heightMeters = 0.76f, minimized = false, maximized = false, curved = false)
                    1 -> w.copy(xMeters = -1.26f, yMeters = 0.04f, distanceMeters = 1.95f, yawDeg = 24f, widthMeters = 1.05f, heightMeters = 0.72f, minimized = false, maximized = false, curved = false)
                    2 -> w.copy(xMeters = 1.26f, yMeters = 0.04f, distanceMeters = 1.95f, yawDeg = -24f, widthMeters = 1.05f, heightMeters = 0.72f, minimized = false, maximized = false, curved = false)
                    else -> w.copy(minimized = true)
                }
            }
            WorkspaceLayoutPreset.STACKED -> ordered.mapIndexed { idx, w ->
                w.copy(
                    xMeters = idx * 0.06f,
                    yMeters = 0.04f + idx * 0.08f,
                    distanceMeters = 1.75f + idx * 0.22f,
                    yawDeg = 0f,
                    widthMeters = 1.32f,
                    heightMeters = 0.82f,
                    minimized = false,
                    maximized = false,
                    curved = false
                )
            }
            WorkspaceLayoutPreset.CINEMA -> ordered.mapIndexed { idx, w ->
                w.copy(
                    xMeters = 0f, yMeters = 0.12f, distanceMeters = 3.2f, yawDeg = 0f,
                    widthMeters = 3.0f, heightMeters = 1.68f, minimized = idx > 0, maximized = idx == 0, curved = true
                )
            }
            WorkspaceLayoutPreset.CUSTOM -> ordered
        }
        snapshot = snapshot.copy(layout = preset, windows = updated, hiddenAll = false)
        return snapshot
    }

    fun serialize(): String = json.encodeToString(snapshot)

    fun restore(serialized: String): Boolean {
        return runCatching {
            val parsed = json.decodeFromString<WorkspaceSnapshot>(serialized)
            snapshot = parsed
            nextZ = (parsed.windows.maxOfOrNull { it.zOrder } ?: 0) + 1
            true
        }.getOrDefault(false)
    }

    private fun updateWindow(id: String, transform: (SpatialWindow) -> SpatialWindow): WorkspaceSnapshot {
        snapshot = snapshot.copy(
            windows = snapshot.windows.map { if (it.id == id) transform(it) else it }
        )
        return snapshot
    }
}
