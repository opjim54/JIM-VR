package com.example.engine

import com.example.core.AppLanguage
import com.example.core.VrDestination
import com.example.core.VrEnvironment

sealed interface VoiceAction {
    data class OpenDestination(val destination: VrDestination) : VoiceAction
    data class OpenGame(val gameId: String) : VoiceAction
    data class SetEnvironment(val environment: VrEnvironment) : VoiceAction
    data class SetLanguage(val language: AppLanguage) : VoiceAction
    data object ToggleSbs : VoiceAction
    data object ToggleSpatialAudio : VoiceAction
    data object ToggleRecording : VoiceAction
    data object Recenter : VoiceAction
    data class Unknown(val rawText: String) : VoiceAction
}

/**
 * Local bilingual (English + বাংলা + Banglish) voice command parser inspired by JimXRold.
 * Runs 100% offline with zero cloud API calls.
 */
object VoiceCommandParser {
    fun parse(input: String): VoiceAction {
        val raw = input.trim()
        val text = raw.lowercase()
        return when {
            text.contains("bangla") || text.contains("bengali") || text.contains("বাংলা") -> VoiceAction.SetLanguage(AppLanguage.BN)
            text.contains("english") || text.contains("ইংরেজি") -> VoiceAction.SetLanguage(AppLanguage.EN)
            text.contains("recenter") || text.contains("center") || text.contains("সেন্টার") -> VoiceAction.Recenter
            text.contains("record") || text.contains("রেকর্ড") -> VoiceAction.ToggleRecording
            text.contains("sbs") || text.contains("stereo") || text.contains("headset") -> VoiceAction.ToggleSbs
            text.contains("3d audio") || text.contains("spatial") || text.contains("reverb") -> VoiceAction.ToggleSpatialAudio
            text.contains("cinema") || text.contains("movie") || text.contains("সিনেমা") -> VoiceAction.OpenDestination(VrDestination.CINEMA)
            text.contains("kopa") || text.contains("কোপা") -> VoiceAction.OpenDestination(VrDestination.KOPA_GAME)
            text.contains("draw") || text.contains("paint") || text.contains("sketch") || text.contains("আঁক") -> VoiceAction.OpenDestination(VrDestination.AIR_DRAW)
            text.contains("mission") || text.contains("xp") || text.contains("achievement") || text.contains("মিশন") -> VoiceAction.OpenDestination(VrDestination.MISSIONS)
            text.contains("game") || text.contains("arcade") || text.contains("গেম") -> VoiceAction.OpenDestination(VrDestination.VR_ARCADE)
            text.contains("room") || text.contains("multitask") || text.contains("রুম") -> VoiceAction.OpenDestination(VrDestination.FLOATING_ROOM)
            text.contains("translate") || text.contains("onubad") || text.contains("অনুবাদ") -> VoiceAction.OpenDestination(VrDestination.ONUBAD)
            text.contains("youtube") || text.contains("ইউটিউব") -> VoiceAction.OpenDestination(VrDestination.YOUTUBE)
            text.contains("browser") || text.contains("web") || text.contains("ব্রাউজার") -> VoiceAction.OpenDestination(VrDestination.BROWSER)
            text.contains("note") || text.contains("নোট") -> VoiceAction.OpenDestination(VrDestination.NOTES)
            text.contains("calc") || text.contains("হিসাব") -> VoiceAction.OpenDestination(VrDestination.CALCULATOR)
            text.contains("photo") || text.contains("gallery") || text.contains("ছবি") -> VoiceAction.OpenDestination(VrDestination.PHOTOS)
            text.contains("prompter") || text.contains("script") -> VoiceAction.OpenDestination(VrDestination.TELEPROMPTER)
            text.contains("hand") || text.contains("gesture") || text.contains("হাত") -> VoiceAction.OpenDestination(VrDestination.HAND_GUIDE)
            text.contains("setting") || text.contains("lens") || text.contains("সেটিংস") -> VoiceAction.OpenDestination(VrDestination.SETTINGS)
            text.contains("aurora") -> VoiceAction.SetEnvironment(VrEnvironment.AURORA)
            text.contains("river") || text.contains("নদী") -> VoiceAction.SetEnvironment(VrEnvironment.RIVER)
            text.contains("night") || text.contains("রাত") -> VoiceAction.SetEnvironment(VrEnvironment.NIGHT_STREET)
            text.contains("plaza") || text.contains("future") -> VoiceAction.SetEnvironment(VrEnvironment.FUTURE_PLAZA)
            text.contains("sunset") || text.contains("penthouse") -> VoiceAction.SetEnvironment(VrEnvironment.SUNSET_PENTHOUSE)
            text.contains("rhythm") || text.contains("saber") -> VoiceAction.OpenGame("rhythm")
            text.contains("fruit") -> VoiceAction.OpenGame("fruit")
            text.contains("tetris") || text.contains("falling") -> VoiceAction.OpenGame("fallingblocks")
            text.contains("archery") || text.contains("bow") -> VoiceAction.OpenGame("archery")
            text.contains("golf") -> VoiceAction.OpenGame("golf")
            text.contains("home") || text.contains("launcher") || text.contains("হোম") -> VoiceAction.OpenDestination(VrDestination.LAUNCHER)
            else -> VoiceAction.Unknown(raw)
        }
    }
}
