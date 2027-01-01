package com.example.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Inet4Address
import java.net.NetworkInterface

sealed interface CompanionPacket {
    data class Move(val dx: Float, val dy: Float) : CompanionPacket
    data class Pinch(val down: Boolean) : CompanionPacket
    data class Button(val name: String) : CompanionPacket
    data class SwordSwing(val normX: Float, val normY: Float, val velocity: Float) : CompanionPacket
}

/**
 * Wi-Fi LAN companion phone controller engine using lightweight UDP packets (port 47821).
 * Allows using a second Android phone as a touchpad, game remote, or motion sword!
 */
class CompanionControllerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var receiverJob: Job? = null
    private var rxSocket: DatagramSocket? = null

    private val _status = MutableStateFlow("Idle")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    fun getLocalIpAddress(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return@runCatching addr.hostAddress ?: "Unknown"
                    }
                }
            }
            "No Wi-Fi IP"
        }.getOrDefault("No Wi-Fi IP")
    }

    fun startHostReceiver(onPacket: (CompanionPacket) -> Unit) {
        stopHostReceiver()
        receiverJob = scope.launch {
            runCatching {
                val sock = DatagramSocket(PORT)
                rxSocket = sock
                _isListening.value = true
                _status.value = "Listening on ${getLocalIpAddress()}:$PORT"
                val buf = ByteArray(256)
                while (isActive) {
                    val pkt = DatagramPacket(buf, buf.size)
                    sock.receive(pkt)
                    val msg = String(pkt.data, pkt.offset, pkt.length, Charsets.UTF_8).trim()
                    parsePacket(msg)?.let(onPacket)
                }
            }.onFailure { err ->
                if (isActive) {
                    _status.value = "Stopped (${err.javaClass.simpleName})"
                }
            }
            _isListening.value = false
        }
    }

    fun stopHostReceiver() {
        receiverJob?.cancel()
        receiverJob = null
        runCatching { rxSocket?.close() }
        rxSocket = null
        _isListening.value = false
        _status.value = "Idle"
    }

    fun sendPacket(hostIp: String, raw: String) {
        val cleanIp = hostIp.trim()
        if (cleanIp.isEmpty()) return
        scope.launch {
            runCatching {
                DatagramSocket().use { sock ->
                    val data = raw.toByteArray(Charsets.UTF_8)
                    val addr = InetAddress.getByName(cleanIp)
                    sock.send(DatagramPacket(data, data.size, addr, PORT))
                }
            }
        }
    }

    fun release() {
        stopHostReceiver()
    }

    companion object {
        const val PORT = 47821

        fun parsePacket(raw: String): CompanionPacket? {
            val parts = raw.split(':')
            if (parts.size < 2) return null
            return when (parts[0].uppercase()) {
                "MOVE" -> {
                    val nums = parts[1].split(',')
                    val dx = nums.getOrNull(0)?.toFloatOrNull() ?: return null
                    val dy = nums.getOrNull(1)?.toFloatOrNull() ?: return null
                    CompanionPacket.Move(dx.coerceIn(-0.4f, 0.4f), dy.coerceIn(-0.4f, 0.4f))
                }
                "PINCH" -> CompanionPacket.Pinch(parts[1] == "1")
                "BTN" -> CompanionPacket.Button(parts[1].uppercase())
                "SWORD" -> {
                    val nums = parts[1].split(',')
                    val x = nums.getOrNull(0)?.toFloatOrNull() ?: return null
                    val y = nums.getOrNull(1)?.toFloatOrNull() ?: return null
                    val v = nums.getOrNull(2)?.toFloatOrNull() ?: 2f
                    CompanionPacket.SwordSwing(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), v.coerceIn(0f, 10f))
                }
                else -> null
            }
        }
    }
}
