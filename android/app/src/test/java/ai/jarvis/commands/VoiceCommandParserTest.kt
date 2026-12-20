package ai.jarvis.commands

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCommandParserTest {
    @Test
    fun parsesEnglishAppLaunch() {
        assertEquals(VoiceCommand.OpenApp("youtube"), VoiceCommandParser.parse("Open YouTube"))
    }

    @Test
    fun parsesTimeQuestion() {
        assertEquals(VoiceCommand.TellTime, VoiceCommandParser.parse("What time is it?"))
    }

    @Test
    fun parsesDateQuestion() {
        assertEquals(VoiceCommand.TellDate, VoiceCommandParser.parse("What is today's date?"))
    }

    @Test
    fun parsesBatteryQuestion() {
        assertEquals(VoiceCommand.TellBattery, VoiceCommandParser.parse("What is my battery level?"))
    }

    @Test
    fun parsesVolumeDown() {
        assertEquals(
            VoiceCommand.Volume(VolumeMode.Down),
            VoiceCommandParser.parse("Turn the volume down")
        )
    }

    @Test
    fun parsesPmAlarmAndMinutes() {
        assertEquals(
            VoiceCommand.SetAlarm(hour = 19, minute = 30),
            VoiceCommandParser.parse("Set an alarm for 7:30 pm")
        )
    }

    @Test
    fun explicitStopTakesPriority() {
        assertEquals(VoiceCommand.StopAll, VoiceCommandParser.parse("ORION, stop!"))
    }

    @Test
    fun parsesWebSearch() {
        assertEquals(
            VoiceCommand.SearchWeb("latest AI news"),
            VoiceCommandParser.parse("Search the web for latest AI news")
        )
    }

    @Test
    fun parsesNavigationDestination() {
        assertEquals(
            VoiceCommand.NavigateTo("Lahore airport"),
            VoiceCommandParser.parse("Navigate to Lahore airport")
        )
    }


    @Test
    fun parsesInAppNavigationShortcuts() {
        assertEquals(
            VoiceCommand.OpenApp("agent hub"),
            VoiceCommandParser.parse("Open Agent Hub")
        )
        assertEquals(
            VoiceCommand.OpenApp("3d editor"),
            VoiceCommandParser.parse("Open 3D Editor")
        )
    }

    @Test
    fun unknownPhraseFallsBackToAi() {
        assertEquals(VoiceCommand.None, VoiceCommandParser.parse("Explain quantum computing"))
    }
}
