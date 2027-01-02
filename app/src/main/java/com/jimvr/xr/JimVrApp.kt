package com.jimvr.xr

import android.app.Application
import com.jimvr.core.device.DeviceCapabilitiesSnapshot
import com.jimvr.core.spatial.SpatialWindowManager
import com.jimvr.xr.apps.InstalledAppsScanner
import com.jimvr.xr.apps.OnubadOcrEngine
import com.jimvr.xr.apps.PhoneLinkReceiver
import com.jimvr.xr.apps.ShizukuBridgeManager
import com.jimvr.xr.audio.SpatialAudioMixer
import com.jimvr.xr.data.JimVrLocalDb
import com.jimvr.xr.data.JimVrSettingsStore
import com.jimvr.xr.data.RecordingRepository
import com.jimvr.xr.tracking.AndroidDeviceProbe
import com.jimvr.xr.tracking.AndroidHeadTracker
import com.jimvr.xr.tracking.AndroidThermalMonitor
import com.jimvr.xr.tracking.ControllerHub
import com.jimvr.xr.tracking.MediaPipeLiveHandTracker

/**
 * Clean-slate application-scoped dependency container (zero God-ViewModel, zero leaked per-composable scopes).
 */
class JimVrContainer(app: Application) {
    val settingsStore = JimVrSettingsStore(app)
    val localDb = JimVrLocalDb(app)
    val recordingRepo = RecordingRepository(app)
    val audioMixer = SpatialAudioMixer(app)
    val thermalMonitor = AndroidThermalMonitor(app)
    val headTracker = AndroidHeadTracker(app)
    val handTracker = MediaPipeLiveHandTracker(app, headTracker)
    val controllerHub = ControllerHub()
    val installedAppsScanner = InstalledAppsScanner(app)
    val shizukuBridge = ShizukuBridgeManager(app)
    val phoneLinkReceiver = PhoneLinkReceiver()
    val ocrEngine = OnubadOcrEngine()
    val windowManager = SpatialWindowManager()

    val capabilities: DeviceCapabilitiesSnapshot by lazy { AndroidDeviceProbe.scan(app) }
}

class JimVrApp : Application() {
    lateinit var container: JimVrContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = JimVrContainer(this)
    }
}
