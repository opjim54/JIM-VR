package com.jimvr.xr

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.core.content.ContextCompat
import java.io.File
import java.util.concurrent.Executor

/**
 * Lightweight Application class with zero eager heavy SDK initialization
 * and crash-capture logging so unexpected errors are visible rather than silent auto-closes.
 */
class JimVrApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val report = "Thread=${thread.name}\n${Log.getStackTraceString(throwable)}"
                File(filesDir, CRASH_LOG_FILE).writeText(report.take(4000))
            }
            prev?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        const val CRASH_LOG_FILE = "last_crash.txt"

        fun readAndClearCrash(context: Context): String? {
            val f = File(context.filesDir, CRASH_LOG_FILE)
            if (!f.isFile) return null
            val txt = runCatching { f.readText() }.getOrNull()
            runCatching { f.delete() }
            return txt?.takeIf { it.isNotBlank() }
        }
    }
}

/** API 26-36 safe helpers replacing API 28/30-only Looms-VR calls. */
object Compat {
    fun mainExecutor(context: Context): Executor = ContextCompat.getMainExecutor(context)

    @Suppress("DEPRECATION")
    fun displayOf(activity: Activity): Display? =
        if (Build.VERSION.SDK_INT >= 30) runCatching { activity.display }.getOrNull()
        else (activity.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay

    fun displayRotation(activity: Activity): Int =
        runCatching { displayOf(activity)?.rotation }.getOrNull() ?: Surface.ROTATION_90

    fun displayId(activity: Activity): Int =
        runCatching { displayOf(activity)?.displayId }.getOrNull() ?: Display.DEFAULT_DISPLAY
}
