package ai.jarvis.voice

/**
 * Voice delivery styles for ORION's on-device TextToSpeech engine.
 *
 * Mood is inferred only from explicit words in the current transcript. It is
 * a lightweight presentation cue, not a diagnosis or a claim to understand
 * someone's mental state. Unknown text always uses the neutral profile.
 */
enum class SpeechMood(
    val pitch: Float,
    val rate: Float,
) {
    NEUTRAL(0.82f, 0.94f),
    WARM(0.88f, 0.96f),
    ENERGETIC(0.94f, 1.02f),
    CALM(0.78f, 0.88f),
    REASSURING(0.80f, 0.90f),
    FOCUSED(0.82f, 0.92f),
    GENTLE(0.76f, 0.86f);

    companion object {
        private val warmWords = setOf("happy", "khush", "great", "thanks", "shukriya")
        private val energeticWords = setOf("awesome", "zabardast", "excited", "amazing", "wow")
        private val calmWords = setOf("calm", "relax", "sukoon", "theek")
        private val reassuranceWords = setOf("worried", "pareshan", "tension", "afraid", "mushkil")
        private val focusedWords = setOf("urgent", "jaldi", "focus", "serious")
        private val gentleWords = setOf("sad", "upset", "dukh", "lonely", "tired", "thaka", "sleepy")

        fun fromText(text: String): SpeechMood {
            val words = Regex("[\\p{L}\\p{N}']+")
                .findAll(text.lowercase())
                .map { it.value }
                .toSet()

            return when {
                words.any { it in energeticWords } -> ENERGETIC
                words.any { it in reassuranceWords } -> REASSURING
                words.any { it in gentleWords } -> GENTLE
                words.any { it in focusedWords } -> FOCUSED
                words.any { it in calmWords } -> CALM
                words.any { it in warmWords } -> WARM
                else -> NEUTRAL
            }
        }
    }
}
