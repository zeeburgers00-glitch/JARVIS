package ai.jarvis.commands

enum class VolumeMode { Up, Down, Mute, Full }

/**
 * A local (no-AI) voice command understood by the Phase 2 command parser.
 * Anything that does not match becomes [None] and is handed to the AI brain.
 */
sealed interface VoiceCommand {
    data class OpenApp(val query: String) : VoiceCommand
    data class CallContact(val name: String) : VoiceCommand
    data class SetAlarm(val hour: Int, val minute: Int) : VoiceCommand
    data object TorchOn : VoiceCommand
    data object TorchOff : VoiceCommand
    data class Volume(val mode: VolumeMode) : VoiceCommand
    data object TellTime : VoiceCommand
    data object TellDate : VoiceCommand
    data object TellBattery : VoiceCommand
    data object NavigateBack : VoiceCommand
    data object NavigateHome : VoiceCommand
    data object NavigateRecents : VoiceCommand
    data object ShowNotifications : VoiceCommand
    data object ShowQuickSettings : VoiceCommand
    data object StopAll : VoiceCommand
    data object None : VoiceCommand
}

/**
 * Parses English / Roman-Urdu voice transcripts into local commands.
 * Pure Kotlin (no Android types) so the rules stay easy to test and extend.
 */
object VoiceCommandParser {
    private val hourWords = mapOf(
        "ek" to 1, "one" to 1,
        "do" to 2, "two" to 2,
        "teen" to 3, "three" to 3,
        "chaar" to 4, "four" to 4,
        "paanch" to 5, "five" to 5,
        "chay" to 6, "chh" to 6, "six" to 6,
        "saat" to 7, "seven" to 7,
        "aath" to 8, "eight" to 8,
        "nau" to 9, "nine" to 9,
        "das" to 10, "ten" to 10,
        "gyarah" to 11, "eleven" to 11,
        "barah" to 12, "twelve" to 12
    )

    fun parse(raw: String): VoiceCommand {
        val text = raw.trim().lowercase().trimEnd('.', '!', '?', ',')
        if (text.isBlank()) return VoiceCommand.None

        // 1) Explicit stop phrase wins over everything.
        if (text == "jarvis stop" || text.contains("jarvis stop") || text == "stop") {
            return VoiceCommand.StopAll
        }

        // 2) Explicit system navigation via the opt-in Accessibility service.
        if (text.contains("quick settings") || text.contains("quick panel")) {
            return VoiceCommand.ShowQuickSettings
        }
        if (text.contains("notification shade") || text.contains("notifications") || text.contains("notification panel")) {
            return VoiceCommand.ShowNotifications
        }
        if (text.contains("recent apps") || text.contains("open recents") || text.contains("recent dikhao")) {
            return VoiceCommand.NavigateRecents
        }
        if (text == "back" || text.contains("go back") || text.contains("peeche jao") || text.contains("wapis jao")) {
            return VoiceCommand.NavigateBack
        }
        if (text.contains("home screen") || text == "go home" || text == "home" || text.contains("ghar jao")) {
            return VoiceCommand.NavigateHome
        }

        // 3) Torch / flashlight.
        if (text.contains("torch") || text.contains("flashlight") || text.contains("tarch")) {
            return when {
                text.contains("band") || text.contains("off") || text.contains("bujhao") ->
                    VoiceCommand.TorchOff
                else -> VoiceCommand.TorchOn
            }
        }

        // 3) Volume.
        if (text.contains("volume") || text.contains("awaz")) {
            val mode = when {
                text.contains("mute") || text.contains("khamosh") || text.contains("awaz band") ->
                    VolumeMode.Mute
                text.contains("full") || text.contains("poora") || text.contains("max") ->
                    VolumeMode.Full
                text.contains("kam") || text.contains("down") || text.contains("ghatao") ->
                    VolumeMode.Down
                else -> VolumeMode.Up
            }
            return VoiceCommand.Volume(mode)
        }

        // 4) Alarm.
        if (text.contains("alarm")) {
            parseAlarm(text)?.let { return it }
            return VoiceCommand.None
        }

        // 5) Call a contact: "call Ahmed", "Ahmed ko call karo", "phone lagao Ahmed"...
        extractCallName(text)?.let { return VoiceCommand.CallContact(it) }

        // 6) Open app / settings screens.
        if (text.contains("wifi") || text.contains("wi-fi")) {
            return VoiceCommand.OpenApp("wifi settings")
        }
        if (text.contains("bluetooth")) {
            return VoiceCommand.OpenApp("bluetooth settings")
        }
        val openQuery = extractOpenQuery(text)
        if (openQuery != null) return VoiceCommand.OpenApp(openQuery)

        // 7) Time / date / battery questions (answered locally, no AI cost).
        if (text.contains("battery") || text.contains("charge kitna")) {
            return VoiceCommand.TellBattery
        }
        if (text.contains("waqt") || (text.contains("time") && (text.contains("batao") || text.contains("kya")))) {
            return VoiceCommand.TellTime
        }
        if (text.contains("date") || text.contains("tarikh") || (text.contains("aaj") && text.contains("din"))) {
            return VoiceCommand.TellDate
        }

        // 8) Generic stop words.
        if (text == "band karo" || text == "band kar do" || text == "ruk jao" || text == "stop karo") {
            return VoiceCommand.StopAll
        }

        return VoiceCommand.None
    }

    private fun parseAlarm(text: String): VoiceCommand.SetAlarm? {
        val isPm = text.contains("pm") || text.contains("shaam") || text.contains("raat ko")
        val isAm = text.contains("am") || text.contains("subah")
        val digitMatch = Regex("""(\d{1,2})(?:[:.](\d{2}))?""").find(text)
        var hour: Int
        var minute = 0
        if (digitMatch != null) {
            hour = digitMatch.groupValues[1].toIntOrNull() ?: return null
            minute = digitMatch.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        } else {
            val word = hourWords.entries.firstOrNull { (word, _) ->
                Regex("""\b$word\b""").containsMatchIn(text)
            } ?: return null
            hour = word.value
        }
        when {
            isPm && hour < 12 -> hour += 12
            isAm && hour == 12 -> hour = 0
        }
        if (hour !in 0..23 || minute !in 0..59) return null
        return VoiceCommand.SetAlarm(hour, minute)
    }

    private fun extractCallName(text: String): String? {
        var rest = text
        val suffixes = listOf(" ko phone lagao", " ko call karo", " ko call kar", " ko phone karo")
        for (suffix in suffixes) {
            if (rest.endsWith(suffix)) {
                rest = rest.removeSuffix(suffix).trim()
                return rest.ifBlank { null }
            }
        }
        val prefixes = listOf(
            "call karo ", "call kar ", "call ", "phone lagao ", "phone karo ", "phone mila "
        )
        for (prefix in prefixes) {
            if (rest.startsWith(prefix)) {
                rest = rest.removePrefix(prefix).trim().removeSuffix(" ko").trim()
                return rest.ifBlank { null }
            }
        }
        return null
    }

    private fun extractOpenQuery(text: String): String? {
        var query: String? = null
        when {
            text.startsWith("open ") -> query = text.removePrefix("open ").trim()
            text.startsWith("launch ") -> query = text.removePrefix("launch ").trim()
            text.endsWith(" kholo") -> query = text.removeSuffix(" kholo").trim()
            text.endsWith(" khol do") -> query = text.removeSuffix(" khol do").trim()
            text.endsWith(" chalu karo") && text.contains("app") ->
                query = text.removeSuffix(" chalu karo").removeSuffix(" app").trim()
        }
        return query?.trim()?.ifBlank { null }
    }
}
