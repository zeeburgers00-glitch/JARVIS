package ai.jarvis.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

private const val ORION_DEFAULT_LANGUAGE = "en-US"
private const val ORION_COMMANDER_PITCH = 0.82f
private const val ORION_COMMANDER_RATE = 0.94f

/**
 * Android speech adapter. The caller must obtain RECORD_AUDIO at runtime.
 * Audio is handled by Android's selected recognition service.
 */
class VoiceController(
    context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onError: (Int) -> Unit,
    private val onReady: (Boolean) -> Unit = {},
    private val onSpeechReady: (Boolean) -> Unit = {},
    initialLanguageTag: String = ORION_DEFAULT_LANGUAGE,
) : RecognitionListener {

    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    @Volatile private var ttsReady = false
    @Volatile private var pendingSpeech: Pair<String, SpeechMood>? = null
    private var speechLanguageTag: String = initialLanguageTag
    private var listeningLanguageTag: String = initialLanguageTag
    @Volatile private var wakeWordMode = false

    init {
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).also {
                it.setRecognitionListener(this)
            }
        }
        textToSpeech = TextToSpeech(appContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                applySpeechLanguage(speechLanguageTag)
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) = Unit
                    override fun onError(utteranceId: String?) = onSpeechReady(false)
                })
                onSpeechReady(true)
                pendingSpeech?.also {
                    pendingSpeech = null
                    speak(it.first, it.second)
                }
            } else {
                onSpeechReady(false)
            }
        }
    }

    val isRecognitionAvailable: Boolean
        get() = recognizer != null

    val isTextToSpeechReady: Boolean
        get() = ttsReady

    fun setLanguage(languageTag: String) {
        speechLanguageTag = languageTag
        if (ttsReady) applySpeechLanguage(languageTag)
    }

    private fun applySpeechLanguage(languageTag: String) {
        val engine = textToSpeech ?: return
        val locale = Locale.forLanguageTag(languageTag)
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            engine.language = Locale.US
        }
        // A lower pitch and slightly measured pace create ORION's confident,
        // cinematic commander delivery using the phone's installed English TTS.
        engine.setPitch(ORION_COMMANDER_PITCH)
        engine.setSpeechRate(ORION_COMMANDER_RATE)
    }

    fun startListening(languageTag: String = ORION_DEFAULT_LANGUAGE) {
        listeningLanguageTag = languageTag
        val speechRecognizer = recognizer ?: run {
            onError(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        setLanguage(languageTag)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
        }
        try {
            speechRecognizer.startListening(intent)
        } catch (_: RuntimeException) {
            onReady(false)
            onError(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    val isWakeWordMode: Boolean
        get() = wakeWordMode

    /**
     * Wake-word gate (v1): while enabled, only transcripts containing a
     * wake word ("Jarvis"/"ORION") are forwarded, with the wake word
     * stripped. Enabling starts listening immediately; disabling makes
     * the next startListening() a normal direct command capture.
     * True ambient always-on detection needs an on-device wake-word
     * model (openWakeWord/ONNX) — a later slice.
     */
    fun setWakeWordMode(enabled: Boolean) {
        wakeWordMode = enabled
        if (enabled) {
            startListening(listeningLanguageTag)
        }
    }

    fun stopListening() {
        recognizer?.stopListening()
    }

    fun cancelListening() {
        recognizer?.cancel()
        onReady(false)
    }

    fun speak(text: String, mood: SpeechMood = SpeechMood.NEUTRAL) {
        if (text.isBlank()) return
        if (!ttsReady) {
            pendingSpeech = text to mood
            return
        }
        val engine = textToSpeech ?: run {
            onSpeechReady(false)
            return
        }
        // Use the phone's installed TTS voice but vary delivery for a more
        // expressive, measured assistant. Mood is a presentation cue only.
        engine.setPitch(mood.pitch)
        engine.setSpeechRate(mood.rate)
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "orion-utterance")
        onSpeechReady(result == TextToSpeech.SUCCESS)
    }

    fun stopSpeaking() {
        pendingSpeech = null
        textToSpeech?.stop()
    }

    fun shutdown() {
        pendingSpeech = null
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        ttsReady = false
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
        if (!text.isNullOrBlank()) {
            if (wakeWordMode) {
                WakeWordMatcher.extractCommand(text)?.let { command ->
                    onFinalResult(command)
                }
            } else {
                onFinalResult(text)
            }
        }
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

/** Pure matching logic for the wake-word gate (no Android types). */
object WakeWordMatcher {
    private val wakeWords = listOf(
        "hey jarvis",
        "hello jarvis",
        "ok jarvis",
        "hey orion",
        "hello orion",
        "jarvis",
        "orion"
    )

    /**
     * Returns the command text after the wake word, or null when the
     * transcript has no wake word or contains only the wake word.
     */
    fun extractCommand(transcript: String): String? {
        val lower = transcript.lowercase(Locale.ROOT)
        for (wakeWord in wakeWords) {
            val index = lower.indexOf(wakeWord)
            if (index >= 0) {
                val rest = transcript
                    .substring(index + wakeWord.length)
                    .trim()
                    .trimStart(',', '.', ':')
                    .trim()
                return rest.takeIf { it.isNotBlank() }
            }
        }
        return null
    }

    fun containsWakeWord(transcript: String): Boolean {
        val lower = transcript.lowercase(Locale.ROOT)
        return wakeWords.any { wakeWord -> lower.contains(wakeWord) }
    }
}
