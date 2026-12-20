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
    @Volatile private var pendingSpeech: String? = null
    private var speechLanguageTag: String = initialLanguageTag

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
                    speak(it)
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

    fun stopListening() {
        recognizer?.stopListening()
    }

    fun cancelListening() {
        recognizer?.cancel()
        onReady(false)
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        if (!ttsReady) {
            pendingSpeech = text
            return
        }
        val engine = textToSpeech ?: run {
            onSpeechReady(false)
            return
        }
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
