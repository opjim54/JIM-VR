package com.jimvr.xr

import android.annotation.SuppressLint
import android.content.AttributionSource
import androidx.annotation.RequiresApi
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.IBinder
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * Run by Shizuku in a separate process with the shell (adb) identity.
 *
 * It does only three things: creates virtual displays, launches apps on them, and sends touch/key input to them.
 * It contains no commands for uninstalling packages, clearing data or changing settings. When the main process
 * dies, Shizuku kills this process too, and the system cleans up the virtual displays on its own.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "BlockedPrivateApi")
class ShellService(base: Context) : IShellService.Stub() {

    private val context = ShellContext(base)
    private val displays = ConcurrentHashMap<Int, VirtualDisplay>()

    // System-keyboard watcher (used by the VR keyboard to replace the phone's own keyboard inside app windows).
    private val imeWatch = AtomicBoolean(false)
    @Volatile private var imeShownDisplay = 0
    @Volatile private var imeThread: Thread? = null

    private val inputManager = service("input", "android.hardware.input.IInputManager")
    private val inject = inputManager.javaClass.getMethod(
        "injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType,
    )
    private val setDisplayId = InputEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)

    override fun destroy() {
        displays.values.forEach { it.release() }
        exitProcess(0)
    }

    @SuppressLint("WrongConstant")
    override fun createDisplay(name: String, width: Int, height: Int, dpi: Int, surface: Surface?): Int {
        val manager = DisplayManager::class.java.getDeclaredConstructor(Context::class.java)
            .apply { isAccessible = true }
            .newInstance(context)
        val display = if (android.os.Build.VERSION.SDK_INT >= 34) {
            // Apps in windows render at 30 fps: enough for video and reading, at half the heat.
            // The headset view itself still renders at 60 Hz, so head motion stays smooth.
            val config = android.hardware.display.VirtualDisplayConfig.Builder(name, width, height, dpi)
                .setFlags(DISPLAY_FLAGS)
                .setSurface(surface)
                .setRequestedRefreshRate(APP_FPS)
                .build()
            runCatching { manager.createVirtualDisplay(config, null, null) }.getOrNull()
                ?: manager.createVirtualDisplay(name, width, height, dpi, surface, DISPLAY_FLAGS)
        } else manager.createVirtualDisplay(name, width, height, dpi, surface, DISPLAY_FLAGS)
        display ?: error("createVirtualDisplay returned null")
        val id = display!!.display.displayId
        displays[id] = display
        useLocalKeyboard(id)
        return id
    }

    override fun resizeDisplay(displayId: Int, width: Int, height: Int, dpi: Int) {
        displays[displayId]?.resize(width, height, dpi)
    }

    override fun setSurface(displayId: Int, surface: Surface?) {
        displays[displayId]?.surface = surface
    }

    override fun releaseDisplay(displayId: Int) {
        displays.remove(displayId)?.release()
    }

    override fun launch(displayId: Int, component: String): String? {
        if (!displays.containsKey(displayId)) return "Display closed"
        // Only a plain "package/activity" name is accepted, so nothing can be smuggled in as an extra `am` option.
        if (!COMPONENT.matches(component)) return "Invalid component"
        // Arguments are passed as an array; no shell interpretation.
        // NEW_TASK | MULTIPLE_TASK: always start a fresh task on the virtual display. With NEW_TASK alone,
        // an app that already has a task (for example open on the phone) is just brought to the front
        // instead of being started here, which leaves the window empty.
        val process = ProcessBuilder(
            "am", "start", "--display", displayId.toString(),
            "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER",
            "-f", "0x18000000", "-n", component,
        ).redirectErrorStream(true).start()
        // Read the output on a helper thread so neither the pipe nor waitFor can stall the single I/O thread.
        val output = StringBuilder()
        val reader = Thread {
            runCatching {
                process.inputStream.bufferedReader().use { r ->
                    r.forEachLine { line -> synchronized(output) { output.appendLine(line) } }
                }
            }
        }.apply { isDaemon = true; start() }
        if (!process.waitFor(10, TimeUnit.SECONDS)) process.destroy()
        reader.join(1000)
        val text = synchronized(output) { output.toString() }
        return text.lineSequence().firstOrNull(::launchFailed)
            ?: if (process.isAlive) "Timed out" else null
    }

    /** `am start` prints problems on stdout with exit code 0, so the text has to be checked. */
    private fun launchFailed(line: String): Boolean =
        line.startsWith("Error") || line.startsWith("Warning: Activity not started") || "Exception" in line

    override fun hasContent(displayId: Int): Int = if (!displays.containsKey(displayId)) -1 else try {
        val atm = Class.forName("android.app.ActivityTaskManager").getMethod("getService").invoke(null)!!
        val tasks = atm.javaClass
            .getMethod("getAllRootTaskInfosOnDisplay", Int::class.javaPrimitiveType)
            .invoke(atm, displayId) as List<*>
        val used = tasks.any { task ->
            Class.forName("android.app.TaskInfo").getField("topActivity").get(task) != null
        }
        if (used) 1 else 0
    } catch (e: Exception) {
        Log.w(TAG, "hasContent", e)
        -1
    }

    override fun touch(displayId: Int, action: Int, x: Float, y: Float, downTime: Long) {
        val props = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_FINGER
        }
        val coords = MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            pressure = if (action == MotionEvent.ACTION_UP) 0f else 1f
            size = 1f
        }
        val event = MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action, 1, arrayOf(props), arrayOf(coords),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
        )
        send(event, displayId)
        event.recycle()
    }

    override fun scroll(displayId: Int, x: Float, y: Float, h: Float, v: Float) {
        val now = SystemClock.uptimeMillis()
        val props = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        }
        val coords = MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            setAxisValue(MotionEvent.AXIS_HSCROLL, h)
            setAxisValue(MotionEvent.AXIS_VSCROLL, v)
        }
        val event = MotionEvent.obtain(
            now, now, MotionEvent.ACTION_SCROLL, 1, arrayOf(props), arrayOf(coords),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
        )
        send(event, displayId)
        event.recycle()
    }

    override fun key(displayId: Int, action: Int, keyCode: Int, metaState: Int) {
        val now = SystemClock.uptimeMillis()
        send(
            KeyEvent(
                now, now, action, keyCode, 0, metaState,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD,
            ),
            displayId,
        )
    }

    override fun watchIme(on: Boolean) {
        imeWatch.set(on)
        if (!on) imeShownDisplay = 0
        if (on && imeThread == null) {
            imeThread = Thread({ watchImeLoop() }, "JIM-VRImeWatch").apply { isDaemon = true; start() }
        }
    }

    override fun takeImeShownDisplay(): Int {
        if (!imeWatch.get()) return 0
        val d = imeShownDisplay
        imeShownDisplay = 0
        return d
    }

    /**
     * Polls "dumpsys input_method" on a helper thread (never on the GL thread) while [imeWatch] is on and
     * caches the virtual display on which the system keyboard is actually showing: mInputShown=true and
     * mImeWindowVis bit 0 (shown) set, on a display this service created. A dumpsys failure just means
     * "not shown" this time; it never touches the displays or the app.
     *
     * Only a fresh show is reported: after the VR side hides the system keyboard with BACK, the system needs
     * a moment to take it down and dumpsys keeps reporting it as shown for a while. Reporting only the change
     * from hidden to shown (edge) means that lingering reading is never mistaken for the keyboard popping up
     * again, so no second BACK is sent that would leave the app or close the field.
     */
    private fun watchImeLoop() {
        var lastShown = 0
        var hiddenPolls = 0
        while (true) {
            try {
                if (!imeWatch.get()) {
                    imeShownDisplay = 0
                    lastShown = 0
                    hiddenPolls = 0
                    Thread.sleep(80)
                    continue
                }
                var vis = 0
                var input = false
                var token = 0
                var target = 0
                val p = ProcessBuilder("dumpsys", "input_method").redirectErrorStream(true).start()
                p.inputStream.bufferedReader().use { r ->
                    while (true) {
                        val line = r.readLine() ?: break
                        val s = line.trim()
                        when {
                            s.startsWith("mImeWindowVis=") -> vis = s.substringAfter('=').trim().toIntOrNull() ?: 0
                            s.startsWith("mInputShown=") -> input = s.endsWith("true")
                            s.startsWith("mCurTokenDisplayId=") -> token = s.substringAfter('=').trim().toIntOrNull() ?: 0
                            s.startsWith("mDisplayIdToShowIme=") -> target = s.substringAfter('=').trim().toIntOrNull() ?: 0
                        }
                    }
                }
                p.waitFor(500, TimeUnit.MILLISECONDS)
                val shownOn = if (input && (vis and 1) != 0) (if (token != 0) token else target) else 0
                if (shownOn != 0) {
                    hiddenPolls = 0
                    if (lastShown == 0 && displays.containsKey(shownOn)) {
                        Log.i(TAG, "ime watch: shown on $shownOn (vis=$vis token=$token target=$target)")
                        imeShownDisplay = shownOn
                    }
                    lastShown = shownOn
                } else {
                    // Re-arm only after two clear "hidden" readings in a row, so a one-poll flicker while the
                    // system keyboard is going away is not taken for a new show.
                    hiddenPolls++
                    if (hiddenPolls >= 2) lastShown = 0
                }
                Thread.sleep(150)
            } catch (e: InterruptedException) {
                return
            } catch (e: Exception) {
                Log.w(TAG, "ime watch", e)
                runCatching { Thread.sleep(250) }
            }
        }
    }

    private fun send(event: InputEvent, displayId: Int) {
        // Never inject input into the main display: only into displays we created.
        if (!displays.containsKey(displayId)) return
        try {
            setDisplayId.invoke(event, displayId)
            inject.invoke(inputManager, event, 0 /* INJECT_INPUT_EVENT_MODE_ASYNC */)
        } catch (e: Exception) {
            Log.w(TAG, "inject", e.cause ?: e)
        }
    }

    /** Show the keyboard in the app's own window, not on the phone's main display. */
    private fun useLocalKeyboard(displayId: Int) {
        try {
            val wm = service("window", "android.view.IWindowManager")
            wm.javaClass
                .getMethod("setDisplayImePolicy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .invoke(wm, displayId, 0 /* DISPLAY_IME_POLICY_LOCAL */)
        } catch (e: Exception) {
            Log.w(TAG, "ime", e.cause ?: e)
        }
    }

    private fun service(name: String, type: String): Any {
        val binder = Class.forName("android.os.ServiceManager")
            .getMethod("getService", String::class.java).invoke(null, name) as IBinder
        return Class.forName("$type\$Stub")
            .getMethod("asInterface", IBinder::class.java).invoke(null, binder)!!
    }

    /** System services require the package name to match the calling uid; for shell that is com.android.shell. */
    private class ShellContext(base: Context) : ContextWrapper(base) {
        override fun getPackageName() = SHELL
        override fun getOpPackageName() = SHELL
        override fun getApplicationContext(): Context = this
        @RequiresApi(31)
        override fun getAttributionSource(): AttributionSource =
            AttributionSource.Builder(Process.myUid()).setPackageName(SHELL).build()
    }

    private companion object {
        const val TAG = "JIM-VRShell"
        const val SHELL = "com.android.shell"
        const val APP_FPS = 30f
        val COMPONENT = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+/[A-Za-z0-9_.$]+")

        const val DISPLAY_FLAGS =
            (1 shl 0) or // PUBLIC
                (1 shl 1) or // PRESENTATION
                (1 shl 3) or // OWN_CONTENT_ONLY
                (1 shl 6) or // SUPPORTS_TOUCH
                (1 shl 8) or // DESTROY_CONTENT_ON_REMOVAL: apps must not jump to the main display on exit
                (1 shl 10) or // TRUSTED
                (1 shl 13) or // TOUCH_FEEDBACK_DISABLED
                (1 shl 14) // OWN_FOCUS (Android 14+)
    }
}
