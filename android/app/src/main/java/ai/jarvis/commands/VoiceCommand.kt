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
    data class SearchWeb(val query: String) : VoiceCommand
    data class NavigateTo(val destination: String) : VoiceCommand
    data class TapText(val text: String) : VoiceCommand
    data class TypeText(val text: String) : VoiceCommand
    data object ScrollDown : VoiceCommand
    data object ScrollUp : VoiceCommand
    data object PressBack : VoiceCommand
    data object PressHome : VoiceCommand
    data object ReadScreen : VoiceCommand
    data object OpenAccessibilitySettings : VoiceCommand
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
        val originalText = raw.trim().replace(", ", " ").replace(",", " ").trim().trimEnd('.', '!', '?')
        val text = originalText.lowercase()
        if (text.isBlank()) return VoiceCommand.None

        // 1) Explicit stop phrase wins over everything.
        if (text == "jarvis stop" || text.contains("jarvis stop") || text == "orion stop" || text.contains("orion stop") || text == "stop") {
            return VoiceCommand.StopAll
        }

        // 2) Torch / flashlight.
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

        // 6) Web search and navigation are explicit hand-offs to the user's browser/maps app.
        extractSearchQuery(originalText)?.let { return VoiceCommand.SearchWeb(it) }
        extractNavigationDestination(originalText)?.let { return VoiceCommand.NavigateTo(it) }

        // 6b) Accessibility phone control (service must be enabled by user).
        if (text.contains("accessibility")) {
            return VoiceCommand.OpenAccessibilitySettings
        }
        if (text.contains("screen par kya") || text.contains("screen read karo") || text == "read screen") {
            return VoiceCommand.ReadScreen
        }
        if (text.contains("scroll")) {
            return if (text.contains("upar") || text.contains("scroll up")) {
                VoiceCommand.ScrollUp
            } else {
                VoiceCommand.ScrollDown
            }
        }
        if (text == "wapas jao" || text == "back karo" || text == "back jao") {
            return VoiceCommand.PressBack
        }
        if (text == "home par jao" || text == "home jao" || text == "home screen") {
            return VoiceCommand.PressHome
        }
        extractTypeText(text)?.let { return VoiceCommand.TypeText(it) }
        extractTapText(text)?.let { return VoiceCommand.TapText(it) }

        // 7) Open app / settings screens.
        if (text.contains("wifi") || text.contains("wi-fi")) {
            return VoiceCommand.OpenApp("wifi settings")
        }
        if (text.contains("bluetooth")) {
            return VoiceCommand.OpenApp("bluetooth settings")
        }
        val openQuery = extractOpenQuery(text)
        if (openQuery != null) return VoiceCommand.OpenApp(openQuery)

        // 8) Time / date / battery questions (answered locally, no AI cost).
        if (text.contains("battery") || text.contains("charge kitna")) {
            return VoiceCommand.TellBattery
        }
        if (text.contains("waqt") ||
            text.contains("what time") ||
            text.contains("current time") ||
            text.contains("tell me the time") ||
            (text.contains("time") && (text.contains("batao") || text.contains("kya")))
        ) {
            return VoiceCommand.TellTime
        }
        if (text.contains("date") ||
            text.contains("what day") ||
            text.contains("today's date") ||
            text.contains("todays date") ||
            text.contains("tarikh") ||
            (text.contains("aaj") && text.contains("din"))
        ) {
            return VoiceCommand.TellDate
        }

        // 9) Generic stop words.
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

    private fun extractTapText(text: String): String? {
        val prefixes = listOf("tap karo ", "tap kar ", "tap ")
        for (prefix in prefixes) {
            if (text.startsWith(prefix)) {
                val rest = text.removePrefix(prefix).trim()
                    .removeSuffix(" par").removeSuffix(" karo").trim()
                return rest.takeIf { it.isNotEmpty() }
            }
        }
        if (text.endsWith(" par tap karo")) {
            val rest = text.removeSuffix(" par tap karo").trim()
            return rest.takeIf { it.isNotEmpty() }
        }
        if (text.endsWith(" pe tap karo")) {
            val rest = text.removeSuffix(" pe tap karo").trim()
            return rest.takeIf { it.isNotEmpty() }
        }
        return null
    }

    private fun extractTypeText(text: String): String? {
        val prefixes = listOf("yeh likho ", "ye likho ", "type karo ", "type kar ", "likho ")
        for (prefix in prefixes) {
            if (text.startsWith(prefix)) {
                val rest = text.removePrefix(prefix).trim()
                return rest.takeIf { it.isNotEmpty() }
            }
        }
        return null
    }

    private fun extractSearchQuery(text: String): String? {
        val prefixes = listOf("search the web for ", "search web for ", "search for ", "google ")
        val prefix = prefixes.firstOrNull { text.startsWith(it, ignoreCase = true) } ?: return null
        return text.substring(prefix.length).trim().ifBlank { null }
    }

    private fun extractNavigationDestination(text: String): String? {
        val prefixes = listOf("navigate to ", "directions to ", "take me to ", "map to ")
        val prefix = prefixes.firstOrNull { text.startsWith(it, ignoreCase = true) } ?: return null
        return text.substring(prefix.length).trim().ifBlank { null }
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
