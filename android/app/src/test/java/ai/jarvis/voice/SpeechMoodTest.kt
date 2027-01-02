package ai.jarvis.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechMoodTest {
    @Test
    fun mapsRomanUrduConcernToReassuringDelivery() {
        assertEquals(SpeechMood.REASSURING, SpeechMood.fromText("Main pareshan hoon"))
    }

    @Test
    fun mapsExcitementToEnergeticDelivery() {
        assertEquals(SpeechMood.ENERGETIC, SpeechMood.fromText("This is zabardast!"))
    }

    @Test
    fun unknownOrBlankTextUsesNeutralDelivery() {
        assertEquals(SpeechMood.NEUTRAL, SpeechMood.fromText(""))
        assertEquals(SpeechMood.NEUTRAL, SpeechMood.fromText("Please open settings"))
    }
}
