package com.example.engine

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

enum class ControllerKind(val labelEn: String, val labelBn: String) {
    XBOX("Xbox Gamepad", "Xbox গেমপ্যাড"),
    PLAYSTATION("PlayStation Pad", "PlayStation প্যাড"),
    NINTENDO("Nintendo Controller", "Nintendo কন্ট্রোলার"),
    VR_REMOTE("VR Bluetooth Remote", "VR ব্লুটুথ রিমোট"),
    GAMEPAD("Bluetooth Gamepad", "ব্লুটুথ গেমপ্যাড"),
    KEYBOARD_MOUSE("Keyboard / Mouse", "কীবোর্ড / মাউস"),
}

enum class ControllerAction(val key: String, val labelEn: String, val labelBn: String) {
    SELECT("SELECT", "Select / Click", "সিলেক্ট / ক্লিক"),
    BACK("BACK", "Back", "পেছনে"),
    MENU("MENU", "Universal Menu", "ইউনিভার্সাল মেনু"),
    RECENTER("RECENTER", "Recenter View", "ভিউ সেন্টার"),
    SCROLL_UP("SCROLL_UP", "Scroll Up", "উপরে স্ক্রল"),
    SCROLL_DOWN("SCROLL_DOWN", "Scroll Down", "নিচে স্ক্রল"),
    TOGGLE_SBS("TOGGLE_SBS", "Toggle SBS VR", "SBS VR টগল"),
    RECORD("RECORD", "Start/Stop Record", "রেকর্ড টগল"),
}

@Immutable
data class ConnectedControllerInfo(
    val id: Int,
    val name: String,
    val kind: ControllerKind,
    val vendorId: Int,
    val productId: Int,
)

/**
 * Classifies connected gamepads, cheap VR Box HID Bluetooth remotes, keyboards, and mice,
 * and translates key/axis events into customizable VR actions & pointer movement.
 */
class ControllerInputManager(
    context: Context,
    private val onAction: (ControllerAction) -> Unit,
    private val onCursorDelta: (dx: Float, dy: Float, pinching: Boolean) -> Unit,
) : InputManager.InputDeviceListener {

    private val inputManager = context.applicationContext.getSystemService(InputManager::class.java)
    private val _devices = MutableStateFlow<List<ConnectedControllerInfo>>(emptyList())
    val devices: StateFlow<List<ConnectedControllerInfo>> = _devices.asStateFlow()

    private var bindings: Map<Int, ControllerAction> = parseBindings(DEFAULT_BINDINGS_CSV)
    private var cursorSensitivity = 0.025f

    fun start() {
        refreshDevices()
        inputManager?.registerInputDeviceListener(this, null)
    }

    fun stop() {
        inputManager?.unregisterInputDeviceListener(this)
    }

    fun setBindingsCsv(csv: String) {
        bindings = parseBindings(csv)
    }

    fun hasExternalController(): Boolean = _devices.value.isNotEmpty()

    fun refreshDevices() {
        val list = mutableListOf<ConnectedControllerInfo>()
        for (id in InputDevice.getDeviceIds()) {
            val dev = InputDevice.getDevice(id) ?: continue
            if (dev.isVirtual) continue
            val sources = dev.sources
            val isPad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            val isMouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
            val isExtKb = dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC && dev.isExternal
            val kind = classifyDevice(
                name = dev.name.orEmpty(),
                vendorId = dev.vendorId,
                isGamepadOrJoystick = isPad,
                isMouse = isMouse,
                isExternalKeyboard = isExtKb,
            ) ?: continue
            list.add(ConnectedControllerInfo(id, dev.name ?: "Controller", kind, dev.vendorId, dev.productId))
        }
        _devices.value = list
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val mapped = bindings[event.keyCode] ?: when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> ControllerAction.SELECT
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> ControllerAction.BACK
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> ControllerAction.MENU
            KeyEvent.KEYCODE_BUTTON_L1 -> ControllerAction.RECENTER
            else -> null
        }
        return if (mapped != null) {
            onAction(mapped)
            true
        } else {
            false
        }
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        val isMouse = (event.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
        if (!isJoystick && !isMouse) return false

        val lx = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_X), 0.14f)
        val ly = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_Y), 0.14f)
        val trigger = event.getAxisValue(MotionEvent.AXIS_RTRIGGER) > 0.5f ||
            event.getAxisValue(MotionEvent.AXIS_GAS) > 0.5f
        if (abs(lx) > 0.01f || abs(ly) > 0.01f || trigger) {
            onCursorDelta(lx * cursorSensitivity, ly * cursorSensitivity, trigger)
            return true
        }
        return false
    }

    override fun onInputDeviceAdded(deviceId: Int) = refreshDevices()
    override fun onInputDeviceRemoved(deviceId: Int) = refreshDevices()
    override fun onInputDeviceChanged(deviceId: Int) = refreshDevices()

    private fun applyDeadzone(value: Float, zone: Float): Float =
        if (abs(value) < zone) 0f else value

    companion object {
        const val DEFAULT_BINDINGS_CSV =
            "SELECT:96,BACK:97,MENU:108,RECENTER:102,SCROLL_UP:19,SCROLL_DOWN:20,TOGGLE_SBS:100,RECORD:99"

        fun parseBindings(csv: String): Map<Int, ControllerAction> {
            val out = mutableMapOf<Int, ControllerAction>()
            csv.split(',').forEach { entry ->
                val parts = entry.split(':')
                if (parts.size == 2) {
                    val act = ControllerAction.entries.firstOrNull { it.key == parts[0].trim() }
                    val code = parts[1].trim().toIntOrNull()
                    if (act != null && code != null) out[code] = act
                }
            }
            return out
        }

        fun serializeBindings(map: Map<ControllerAction, Int>): String =
            map.entries.joinToString(",") { "${it.key.key}:${it.value}" }

        /** Pure JVM-testable device classifier. */
        fun classifyDevice(
            name: String,
            vendorId: Int,
            isGamepadOrJoystick: Boolean,
            isMouse: Boolean,
            isExternalKeyboard: Boolean,
        ): ControllerKind? {
            val lower = name.lowercase()
            val remoteHint = listOf("vr box", "vrbox", "vr park", "vr remote", "shutter", "magicsee", "mocute", "gamepad")
                .any { it in lower }
            return when {
                vendorId == 0x045E || "xbox" in lower -> ControllerKind.XBOX
                vendorId == 0x054C || "dualshock" in lower || "dualsense" in lower -> ControllerKind.PLAYSTATION
                vendorId == 0x057E || "joy-con" in lower || "joycon" in lower || "nintendo" in lower -> ControllerKind.NINTENDO
                remoteHint -> ControllerKind.VR_REMOTE
                isGamepadOrJoystick -> ControllerKind.GAMEPAD
                isMouse || isExternalKeyboard -> ControllerKind.KEYBOARD_MOUSE
                else -> null
            }
        }
    }
}
