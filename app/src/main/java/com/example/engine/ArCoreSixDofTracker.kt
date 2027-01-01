package com.example.engine

import android.app.Activity
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.google.ar.core.TrackingState

/**
 * Optional genuine 6DoF tracker backed by Google ARCore.
 * Only activates when the device genuinely reports SUPPORTED_INSTALLED;
 * never fakes positional tracking on incompatible hardware.
 */
class ArCoreSixDofTracker(private val headTracker: HeadTrackerEngine) {
    private var session: Session? = null
    private var originX = 0f
    private var originY = 0f
    private var originZ = 0f
    private var hasOrigin = false
    var isRunning: Boolean = false
        private set
    var statusText: String = "Inactive"
        private set

    fun startIfSupported(activity: Activity): Boolean {
        if (isRunning) return true
        val avail = runCatching { ArCoreApk.getInstance().checkAvailability(activity) }
            .getOrDefault(ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE)
        if (avail != ArCoreApk.Availability.SUPPORTED_INSTALLED) {
            statusText = "ARCore unavailable (3DoF mode active)"
            headTracker.updateArCoreSixDof(0f, 0f, 0f, active = false)
            return false
        }
        return runCatching {
            val s = Session(activity)
            val cfg = Config(s).apply {
                updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                focusMode = Config.FocusMode.AUTO
            }
            s.configure(cfg)
            s.resume()
            session = s
            hasOrigin = false
            isRunning = true
            statusText = "6DoF ARCore active"
            true
        }.onFailure { err ->
            statusText = "ARCore start failed: ${err.javaClass.simpleName}"
            headTracker.updateArCoreSixDof(0f, 0f, 0f, active = false)
            isRunning = false
        }.getOrDefault(false)
    }

    fun updateFrame() {
        val s = session ?: return
        runCatching {
            val frame = s.update()
            val cam = frame.camera
            if (cam.trackingState == TrackingState.TRACKING) {
                val pose = cam.pose
                if (!hasOrigin) {
                    originX = pose.tx()
                    originY = pose.ty()
                    originZ = pose.tz()
                    hasOrigin = true
                }
                headTracker.updateArCoreSixDof(
                    tx = (pose.tx() - originX).coerceIn(-4f, 4f),
                    ty = (pose.ty() - originY).coerceIn(-2f, 2f),
                    tz = (pose.tz() - originZ).coerceIn(-4f, 4f),
                    active = true,
                )
            }
        }
    }

    fun recenterOrigin() {
        hasOrigin = false
    }

    fun stop() {
        isRunning = false
        headTracker.updateArCoreSixDof(0f, 0f, 0f, active = false)
        runCatching {
            session?.pause()
            session?.close()
        }
        session = null
        statusText = "Inactive"
    }
}
