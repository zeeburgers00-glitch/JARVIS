package ai.jarvis.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Android speech adapter using the recognition and TTS engines installed on the device. */
class VoiceController(
    context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onError: (Int) -> Unit,
    private val onReady: (Boolean) -> Unit = {},
    initialLanguageTag: String = "en-US",
) : RecognitionListener {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var activeLanguageTag = initialLanguageTag
    // Android initializes TextToSpeech asynchronously. Keep the newest reply until
    // the engine is ready instead of silently dropping the first assistant response.
    private var pendingUtterance: Triple<String, String, String>? = null

    init {
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).also {
                it.setRecognitionListener(this)
            }
        }
        textToSpeech = TextToSpeech(appContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                setSpeechLanguage(activeLanguageTag)
                val pending = pendingUtterance
                pendingUtterance = null
                if (pending != null) speak(pending.first, pending.second, pending.third)
            } else {
                pendingUtterance = null
            }
        }
    }

    val isRecognitionAvailable: Boolean
        get() = recognizer != null

    fun startListening(languageTag: String = activeLanguageTag) {
        val speechRecognizer = recognizer ?: run {
            onError(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        activeLanguageTag = languageTag
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            speechRecognizer.startListening(intent)
        } catch (_: SecurityException) {
            onReady(false)
            onError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
        } catch (_: IllegalStateException) {
            onReady(false)
            onError(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    /** Prefer an installed offline voice for the selected language where available. */
    fun setSpeechLanguage(languageTag: String): Boolean {
        activeLanguageTag = languageTag
        val tts = textToSpeech ?: return false
        if (!ttsReady) return false
        val locale = Locale.forLanguageTag(languageTag)
        val result = tts.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            return false
        }
        val matchingVoice = tts.voices
            ?.filter { it.locale.language == locale.language && !it.isNetworkConnectionRequired }
            ?.maxByOrNull { it.quality }
        if (matchingVoice != null) tts.voice = matchingVoice
        return true
    }

    fun installedVoiceSummary(languageTag: String = activeLanguageTag): String {
        val locale = Locale.forLanguageTag(languageTag)
        val voices = textToSpeech?.voices.orEmpty()
            .filter { it.locale.language == locale.language }
        if (voices.isEmpty()) return "No installed ${locale.displayLanguage} voice found"
        val offline = voices.count { !it.isNetworkConnectionRequired }
        val best = voices.maxOfOrNull { it.quality } ?: 0
        return "${voices.size} ${locale.displayLanguage} voice(s) · ${offline} offline · quality level ${best}"
    }

    fun stopListening() { recognizer?.stopListening() }
    fun cancelListening() { recognizer?.cancel() }

    /** A gentle prosody hint; it does not alter text or infer a clinical state. */
    fun speak(text: String, emotion: String = "neutral", languageTag: String = activeLanguageTag) {
        if (text.isBlank()) return
        if (!ttsReady) {
            pendingUtterance = Triple(text, emotion, languageTag)
            return
        }
        pendingUtterance = null
        setSpeechLanguage(languageTag)
        val (pitch, rate) = when (emotion.lowercase()) {
            "excited" -> 1.10f to 1.04f
            "happy", "grateful" -> 1.05f to 1.01f
            "calm" -> 0.96f to 0.94f
            "concerned" -> 0.98f to 0.96f
            "sad" -> 0.93f to 0.92f
            "tired" -> 0.92f to 0.90f
            "angry" -> 0.97f to 0.96f
            "focused" -> 1.00f to 0.98f
            else -> 1.00f to 1.00f
        }
        textToSpeech?.setPitch(pitch)
        textToSpeech?.setSpeechRate(rate)
        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis-utterance")
    }

    fun stopSpeaking() {
        pendingUtterance = null
        textToSpeech?.stop()
    }

    fun shutdown() {
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        pendingUtterance = null
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
    }

    override fun onReadyForSpeech(params: Bundle?) = onReady(true)
    override fun onEndOfSpeech() = onReady(false)
    override fun onError(error: Int) {
        onReady(false)
        this.onError.invoke(error)
    }
    override fun onResults(results: Bundle?) {
        onReady(false)
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!text.isNullOrBlank()) onFinalResult(text)
    }
    override fun onPartialResults(partialResults: Bundle?) {
        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!text.isNullOrBlank()) onPartialResult(text)
    }
    override fun onBeginningOfSpeech() = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEvent(eventType: Int, params: Bundle?) = Unit
}
