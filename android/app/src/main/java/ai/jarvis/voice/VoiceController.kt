package ai.jarvis.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Android platform speech adapter. The caller must obtain RECORD_AUDIO at runtime
 * before calling startListening. Audio is handled by Android's selected recognition
 * service; this class does not upload or persist recordings itself.
 */
class VoiceController(
    context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onError: (Int) -> Unit,
    private val onReady: (Boolean) -> Unit = {},
    private val onTtsReady: (List<String>) -> Unit = {},
) : RecognitionListener {

    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var preferredVoiceGender = "neutral"

    init {
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).also {
                it.setRecognitionListener(this)
            }
        }
        textToSpeech = TextToSpeech(appContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                textToSpeech?.language = Locale.getDefault()
                applyPreferredVoice()
                onTtsReady(availableVoiceIds())
            }
        }
    }

    val isRecognitionAvailable: Boolean
        get() = recognizer != null

    fun startListening(languageTag: String = Locale.getDefault().toLanguageTag()) {
        val speechRecognizer = recognizer ?: run {
            onError(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        speechRecognizer.startListening(intent)
    }

    fun stopListening() {
        recognizer?.stopListening()
    }

    fun cancelListening() {
        recognizer?.cancel()
    }

    /** Select a matching installed Android TTS voice when the engine exposes gender in its voice name. */
    fun setVoiceGender(gender: String): Boolean {
        preferredVoiceGender = gender.lowercase(Locale.ROOT)
        return if (ttsReady) applyPreferredVoice() else true
    }

    fun availableVoiceIds(): List<String> = textToSpeech?.voices
        ?.filter { it.locale.language == Locale.getDefault().language }
        ?.map { it.name }
        ?.distinct()
        ?.sorted()
        .orEmpty()

    fun setVoiceId(voiceId: String): Boolean {
        if (voiceId == "default") {
            preferredVoiceGender = "neutral"
            textToSpeech?.language = Locale.getDefault()
            return true
        }
        val voice = textToSpeech?.voices?.firstOrNull { it.name == voiceId } ?: return false
        textToSpeech?.voice = voice
        return true
    }

    fun previewVoice() {
        speak("Hello. I am JARVIS. Voice system is ready.")
    }

    private fun applyPreferredVoice(): Boolean {
        val engine = textToSpeech ?: return false
        if (preferredVoiceGender == "neutral") {
            engine.language = Locale.getDefault()
            return true
        }
        val match = engine.voices?.firstOrNull { voice ->
            val name = voice.name.lowercase(Locale.ROOT)
            voice.locale.language == Locale.getDefault().language && when (preferredVoiceGender) {
                "female" -> name.contains("female") || name.contains("fem")
                "male" -> name.contains("male") && !name.contains("female")
                else -> false
            }
        } ?: return false
        engine.voice = match
        return true
    }

    fun speak(text: String) {
        if (ttsReady && text.isNotBlank()) {
            textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis-utterance")
        }
    }

    fun stopSpeaking() {
        textToSpeech?.stop()
    }

    fun shutdown() {
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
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
