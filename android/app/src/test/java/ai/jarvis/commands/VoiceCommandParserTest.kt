package ai.jarvis.commands

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCommandParserTest {
    @Test fun parsesEnglishAndRomanUrduAppLaunch() {
        assertEquals(VoiceCommand.OpenApp("youtube"), VoiceCommandParser.parse("Open YouTube"))
        assertEquals(VoiceCommand.OpenApp("whatsapp"), VoiceCommandParser.parse("WhatsApp kholo"))
    }

    @Test fun parsesTorchAndVolumeCommands() {
        assertEquals(VoiceCommand.TorchOn, VoiceCommandParser.parse("turn the flashlight on"))
        assertEquals(VoiceCommand.TorchOff, VoiceCommandParser.parse("torch band karo"))
        assertEquals(VoiceCommand.Volume(VolumeMode.Full), VoiceCommandParser.parse("volume full"))
        assertEquals(VoiceCommand.Volume(VolumeMode.Down), VoiceCommandParser.parse("awaz kam karo"))
    }

    @Test fun parsesContactDialRequests() {
        assertEquals(VoiceCommand.CallContact("ahmed"), VoiceCommandParser.parse("call Ahmed"))
        assertEquals(VoiceCommand.CallContact("ahmed"), VoiceCommandParser.parse("Ahmed ko call karo"))
    }

    @Test fun parsesAlarmWithAmPm() {
        assertEquals(VoiceCommand.SetAlarm(19, 30), VoiceCommandParser.parse("set alarm 7:30 pm"))
        assertEquals(VoiceCommand.SetAlarm(6, 0), VoiceCommandParser.parse("subah chay baje alarm"))
    }

    @Test fun parsesOptInSystemNavigationCommands() {
        assertEquals(VoiceCommand.NavigateBack, VoiceCommandParser.parse("go back"))
        assertEquals(VoiceCommand.NavigateHome, VoiceCommandParser.parse("home screen"))
        assertEquals(VoiceCommand.NavigateRecents, VoiceCommandParser.parse("recent apps"))
        assertEquals(VoiceCommand.ShowNotifications, VoiceCommandParser.parse("show notifications"))
        assertEquals(VoiceCommand.ShowQuickSettings, VoiceCommandParser.parse("open quick settings"))
    }

    @Test fun parsesLocalInformationAndStopCommands() {
        assertEquals(VoiceCommand.TellBattery, VoiceCommandParser.parse("battery kitni hai"))
        assertEquals(VoiceCommand.TellTime, VoiceCommandParser.parse("time batao"))
        assertEquals(VoiceCommand.TellDate, VoiceCommandParser.parse("aaj ki date"))
        assertEquals(VoiceCommand.StopAll, VoiceCommandParser.parse("Jarvis stop"))
    }
}
