package ai.jarvis.voice

import android.media.AudioManager
import android.media.ToneGenerator

/** Small, original system tones; no downloaded music or bundled audio assets. */
enum class SoundCue(
    internal val tone: Int,
    internal val durationMs: Int,
) {
    LISTENING_START(ToneGenerator.TONE_PROP_BEEP, 90),
    RESPONSE_READY(ToneGenerator.TONE_PROP_ACK, 110),
    ERROR(ToneGenerator.TONE_PROP_NACK, 110),
    STOPPED(ToneGenerator.TONE_PROP_PROMPT, 80),
}

/**
 * Lightweight UI sound feedback for voice interactions.
 *
 * The volume is intentionally low and the caller owns this object and must
 * call [release] from its Compose lifecycle cleanup.
 */
class SoundFeedbackController {
    private val generator = runCatching {
        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 28)
    }.getOrNull()

    fun play(cue: SoundCue) {
        runCatching { generator?.startTone(cue.tone, cue.durationMs) }
    }

    fun release() {
        runCatching { generator?.release() }
    }
}
