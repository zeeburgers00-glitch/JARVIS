package ai.jarvis

import ai.jarvis.ui.theme.JarvisDimensions
import ai.jarvis.ui.theme.JarvisPalette

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import ai.jarvis.data.local.ActionLogStore
import ai.jarvis.data.local.AiApiKeyStore
import ai.jarvis.data.local.ProviderApiConsentStore
import ai.jarvis.data.local.ApiEndpointStore
import ai.jarvis.data.local.ApiTokenStore
import ai.jarvis.data.local.DeviceIdentityStore
import ai.jarvis.data.local.MemoryKeyStore
import ai.jarvis.data.remote.AiChatMessage
import ai.jarvis.data.remote.AiChatRequest
import ai.jarvis.data.remote.DeviceRegistrationRequest
import ai.jarvis.data.remote.DirectAiClient
import ai.jarvis.data.remote.JarvisApi
import ai.jarvis.data.remote.UpdateChecker
import ai.jarvis.data.remote.UpdateInfo
import ai.jarvis.device.DeviceActionController
import ai.jarvis.device.DeviceCapabilitiesProvider
import ai.jarvis.commands.PhoneCommands
import ai.jarvis.commands.VoiceCommand
import ai.jarvis.commands.VoiceCommandParser
import ai.jarvis.voice.VoiceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin
import java.util.Locale

private const val JARVIS_SYSTEM_PROMPT =
    "You are ORION AI, a precise, confident personal assistant powered by the JARVIS engine. " +
        "Understand English, Urdu, and Roman Urdu input, but ALWAYS reply in natural English only. " +
        "Use a calm, deep-voiced commander persona: confident, composed, respectful, and concise. " +
        "Keep spoken replies to one or two short sentences. Never ramble, invent facts, or claim an action succeeded unless it really did. " +
        "When a request is unclear, ask one direct question in English. " +
        "For phone-control requests, explain the real action or permission needed without pretending."

private enum class Screen { Home, Chat, More, Log, Learning, Memory, Editor, Agents }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = JarvisPalette.cyan, onPrimary = JarvisPalette.cyanInk, secondary = JarvisPalette.violet, onSecondary = JarvisPalette.violetInk, background = JarvisPalette.background, onBackground = JarvisPalette.foreground, surface = JarvisPalette.surface, onSurface = Color(0xFFF1F5FF), surfaceVariant = JarvisPalette.surfaceVariant, onSurfaceVariant = JarvisPalette.mutedForeground, error = JarvisPalette.error)) {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val screen = remember { mutableStateOf(Screen.Home) }
                val apiTokenStore = remember(context) { ApiTokenStore(context) }
                val aiKeyStore = remember(context) { AiApiKeyStore(context) }
                val providerApiConsentStore = remember(context) { ProviderApiConsentStore(context) }
                val actionLogStore = remember(context) { ActionLogStore(context) }
                val apiEndpointStore = remember(context) { ApiEndpointStore(context) }
                val deviceIdentityStore = remember(context) { DeviceIdentityStore(context) }
                val memoryKeyStore = remember(context) { MemoryKeyStore(context) }
                val logEntries = remember(actionLogStore) {
                    mutableStateListOf<String>().apply { addAll(actionLogStore.load().reversed()) }
                }
                fun addLog(message: String) {
                    val stamped = actionLogStore.append(message)
                    logEntries.add(0, stamped)
                    while (logEntries.size > 150) logEntries.removeAt(logEntries.lastIndex)
                }
                val deviceRegistrationStatus = remember { mutableStateOf("This app installation is not registered with the backend") }
                val defaultApiBaseUrl = BuildConfig.JARVIS_API_BASE_URL
                val apiBaseUrl = remember(apiEndpointStore) {
                    mutableStateOf(apiEndpointStore.readEndpoint(defaultApiBaseUrl))
                }
                val apiEndpointInput = remember(apiBaseUrl.value) { mutableStateOf(apiBaseUrl.value) }
                val apiEndpointStatus = remember { mutableStateOf("Using configured backend URL") }
                val apiTokenInput = remember { mutableStateOf("") }
                val hasSavedApiToken = remember { mutableStateOf(apiTokenStore.readToken() != null) }
                val apiTokenStatus = remember { mutableStateOf("No backend token saved") }
                val apiConnectionStatus = remember { mutableStateOf("Backend connection not tested") }
                val aiKeyInput = remember { mutableStateOf("") }
                val selectedProviderId = remember { mutableStateOf(aiKeyStore.readProvider()) }
                val hasSavedAiKey = remember { mutableStateOf(aiKeyStore.readKey(selectedProviderId.value) != null) }
                val aiKeyStatus = remember {
                    mutableStateOf(
                        if (hasSavedAiKey.value) "API key is saved" else "No provider API key saved. Add one in Settings or configure the backend."
                    )
                }
                val providerConnectionStatus = remember { mutableStateOf("Provider connection has not been tested") }
                val updateStatus = remember { mutableStateOf("") }
                val updateInfoState = remember { mutableStateOf<UpdateInfo?>(null) }
                val chatInput = remember { mutableStateOf("") }
                val chatStatus = remember { mutableStateOf("Type a message to chat with ORION AI. Cloud access is off by default.") }
                val chatMessages = remember { mutableStateListOf<AiChatMessage>() }
                // Cloud access stays OFF until the user explicitly enables it; remember consent across restarts.
                val allowCloudForRequest = remember(providerApiConsentStore) {
                    mutableStateOf(providerApiConsentStore.isEnabled())
                }
                val wakeWordEnabled = remember { mutableStateOf(false) }
                val isSendingChat = remember { mutableStateOf(false) }
                val apiClient = remember(apiBaseUrl.value, apiTokenStore) {
                    JarvisApi.create(apiBaseUrl.value, apiTokenStore)
                }
                val coroutineScope = rememberCoroutineScope()
                val partialTranscript = remember { mutableStateOf("") }
                val finalTranscript = remember { mutableStateOf("") }
                val status = remember { mutableStateOf("Voice is off") }
                val error = remember { mutableStateOf("") }
                val showMicrophoneRationale = remember { mutableStateOf(false) }
                val languageTag = remember { mutableStateOf("en-US") }
                val languageName = remember { mutableStateOf("English (US)") }
                val deviceStatus = remember { mutableStateOf("Device controls are ready") }
                val selectedImageUri = remember { mutableStateOf<Uri?>(null) }
                val visionText = remember { mutableStateOf("") }
                val visionStatus = remember { mutableStateOf("Choose an image for on-device text recognition.") }
                val isListeningUi = remember { mutableStateOf(false) }
                val isThinking = remember { mutableStateOf(false) }
                val lastReply = remember { mutableStateOf("") }
                val pulseOn = remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    while (true) {
                        pulseOn.value = !pulseOn.value
                        delay(850)
                    }
                }
                // One brain for voice + chat: direct provider key first (personal
                // API mode), otherwise the configured backend server.
                suspend fun fetchReply(history: List<AiChatMessage>): String {
                    val preset = DirectAiClient.presetById(selectedProviderId.value)
                    val key = aiKeyStore.readKey(selectedProviderId.value)
                    if (allowCloudForRequest.value) {
                        val providerKey = key ?: throw IllegalStateException(
                            "No API key saved for ${preset.displayName}. Open Settings, save its key, then try again."
                        )
                        val messages = listOf(AiChatMessage("system", JARVIS_SYSTEM_PROMPT)) + history.takeLast(16)
                        return withContext(Dispatchers.IO) { DirectAiClient.chat(providerKey, preset, messages) }
                    }
                    if (!isConfiguredBackendUrl(apiBaseUrl.value)) {
                        val setupHint = if (!key.isNullOrBlank()) {
                            "Your provider API key is saved. Turn on 'Use provider API for voice and chat' on the home screen."
                        } else {
                            "No AI connection is configured. Open Settings, choose Groq Cloud, save your provider API key, then enable 'Use provider API for voice and chat'. You can also configure a reachable backend URL."
                        }
                        throw IllegalStateException(setupHint)
                    }
                    val privacyMode = if (allowCloudForRequest.value) "allow_cloud" else "local_only"
                    val messages = listOf(AiChatMessage("system", JARVIS_SYSTEM_PROMPT)) + history.takeLast(19)
                    val request = AiChatRequest(privacy_mode = privacyMode, messages = messages)
                    val response = withContext(Dispatchers.IO) { apiClient.aiChat(request) }
                    return response.content
                }
                LaunchedEffect(apiClient) {
                    apiConnectionStatus.value = "Checking backend connection…"
                    try {
                        val response = withContext(Dispatchers.IO) { apiClient.health() }
                        apiConnectionStatus.value = "Connected · ${response.status}"
                    } catch (exception: Exception) {
                        apiConnectionStatus.value = "Not connected · ${exception.message?.take(140) ?: "check backend URL and network"}"
                    }
                }
                val controllerHolder = remember { arrayOfNulls<VoiceController>(1) }
                val textRecognizer = remember(context) {
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                }
                val imagePicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    selectedImageUri.value = uri
                    visionText.value = ""
                    visionStatus.value = if (uri == null) "No image selected" else "Image selected on device"
                }
                val deviceController = remember(context) { DeviceActionController(context) }
                val deviceCapabilities = remember(context) { mutableStateOf(DeviceCapabilitiesProvider(context).read()) }
                fun handleDeviceVoiceCommand(command: String): String? {
                    val normalized = command.lowercase(Locale.ROOT)
                    val action = when {
                        normalized.contains("open wifi") || normalized.contains("open wi-fi") -> "wifi"
                        normalized.contains("open bluetooth") -> "bluetooth"
                        normalized.contains("open display settings") -> "display"
                        normalized.contains("open sound settings") || normalized.contains("open volume settings") -> "sound"
                        normalized.contains("open notification settings") -> "notifications"
                        normalized.contains("open app settings") || normalized.contains("open orion settings") -> "app"
                        else -> return null
                    }
                    val opened = when (action) {
                        "wifi" -> deviceController.openWifiSettings()
                        "bluetooth" -> deviceController.openBluetoothSettings()
                        "display" -> deviceController.openDisplaySettings()
                        "sound" -> deviceController.openSoundSettings()
                        "notifications" -> deviceController.openNotificationSettings()
                        else -> deviceController.openAppSettings()
                    }
                    val label = when (action) {
                        "wifi" -> "Wi-Fi settings"
                        "bluetooth" -> "Bluetooth settings"
                        "display" -> "Display settings"
                        "sound" -> "Sound settings"
                        "notifications" -> "Notification settings"
                        else -> "ORION AI app settings"
                    }
                    deviceStatus.value = if (opened) "Opened $label" else "Could not open $label on this device"
                    addLog(deviceStatus.value)
                    return deviceStatus.value
                }
                fun handleInAppNavigation(query: String): String? {
                    return when (query.trim().lowercase(Locale.ROOT)) {
                        "agent hub", "agents", "orion agent hub" -> {
                            screen.value = Screen.Agents
                            "Opening ORION Agent Hub"
                        }
                        "3d editor", "scene editor", "3d scene editor" -> {
                            screen.value = Screen.Editor
                            "Opening the 3D Scene Editor"
                        }
                        "memory", "private memory" -> {
                            screen.value = Screen.Memory
                            "Opening Private Memory"
                        }
                        "learning", "learn", "learning lab" -> {
                            screen.value = Screen.Learning
                            "Opening Learning Lab"
                        }
                        "chat" -> {
                            screen.value = Screen.Chat
                            "Opening ORION chat"
                        }
                        "settings", "orion settings" -> {
                            screen.value = Screen.More
                            "Opening ORION settings"
                        }
                        else -> null
                    }
                }
                fun executeLocalVoiceCommand(transcript: String): String? {
                    return when (val command = VoiceCommandParser.parse(transcript)) {
                        is VoiceCommand.OpenApp -> handleInAppNavigation(command.query)
                            ?: handleDeviceVoiceCommand(transcript) ?: try {
                                PhoneCommands.openApp(context, command.query)
                            } catch (exception: Exception) {
                                "Could not open ${command.query}: ${exception.message?.take(100) ?: "unknown error"}"
                            }
                        is VoiceCommand.SetAlarm -> PhoneCommands.setAlarm(context, command.hour, command.minute)
                        is VoiceCommand.Volume -> PhoneCommands.adjustVolume(context, command.mode)
                        VoiceCommand.TellTime -> PhoneCommands.currentTimeText()
                        VoiceCommand.TellDate -> PhoneCommands.currentDateText()
                        VoiceCommand.TellBattery -> PhoneCommands.batteryText(context)
                        is VoiceCommand.SearchWeb -> PhoneCommands.searchWeb(context, command.query)
                        is VoiceCommand.NavigateTo -> PhoneCommands.navigateTo(context, command.destination)
                        is VoiceCommand.TapText -> PhoneCommands.tapText(context, command.text)
                        is VoiceCommand.TypeText -> PhoneCommands.typeText(context, command.text)
                        VoiceCommand.ScrollDown -> PhoneCommands.scrollPhone(context, down = true)
                        VoiceCommand.ScrollUp -> PhoneCommands.scrollPhone(context, down = false)
                        VoiceCommand.PressBack -> PhoneCommands.pressBack(context)
                        VoiceCommand.PressHome -> PhoneCommands.pressHome(context)
                        VoiceCommand.ReadScreen -> PhoneCommands.readScreen(context)
                        VoiceCommand.OpenAccessibilitySettings ->
                            PhoneCommands.openAccessibilitySettings(context)
                        VoiceCommand.StopAll -> {
                            controllerHolder[0]?.cancelListening()
                            controllerHolder[0]?.stopSpeaking()
                            "Voice output and listening stopped."
                        }
                        is VoiceCommand.CallContact ->
                            "Calling is not automatic. Open the Phone app and confirm the contact and call yourself."
                        VoiceCommand.TorchOn, VoiceCommand.TorchOff ->
                            "Flashlight voice control is not enabled in this build."
                        VoiceCommand.None -> handleDeviceVoiceCommand(transcript)
                    }
                }
                val controller = remember(context) {
                    VoiceController(
                        context = context,
                        onPartialResult = { partialTranscript.value = it },
                        onFinalResult = { text ->
                            finalTranscript.value = text
                            status.value = "Transcript received"
                            addLog("Heard: $text")
                            coroutineScope.launch {
                                isThinking.value = true
                                val reply = try {
                                    executeLocalVoiceCommand(text)
                                        ?: fetchReply(listOf(AiChatMessage("user", text)))
                                } catch (exception: Exception) {
                                    "I heard you, but the request failed: ${exception.message?.take(180) ?: "unknown error"}. Check the API connection and model configuration in Settings."
                                }
                                isThinking.value = false
                                lastReply.value = reply
                                addLog("ORION AI: ${reply.take(160)}")
                                controllerHolder[0]?.speak(reply.take(900))
                            }
                        },
                        onError = { code ->
                            error.value = when (code) {
                                android.speech.SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Check your microphone and try again."
                                android.speech.SpeechRecognizer.ERROR_CLIENT -> "Speech service could not start. Restart voice input and try again."
                                android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required. Enable it in Android settings."
                                android.speech.SpeechRecognizer.ERROR_NETWORK,
                                android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition network error. Check your internet connection."
                                android.speech.SpeechRecognizer.ERROR_NO_MATCH -> "No speech was recognized. Speak clearly and try again."
                                android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech service is busy. Wait a moment and try again."
                                android.speech.SpeechRecognizer.ERROR_SERVER -> "The speech recognition service returned an error."
                                android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap ON and speak."
                                else -> "Speech recognition failed (code $code). Check microphone permission and speech services."
                            }
                            isListeningUi.value = false
                            addLog("Speech recognition error: $code")
                        },
                        onReady = { listening ->
                            isListeningUi.value = listening
                            status.value = if (listening) "Listening…" else "Not listening"
                        },
                        initialLanguageTag = "en-US"
                    ).also { controllerHolder[0] = it }
                }
                fun startVoice() {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        error.value = ""
                        if (wakeWordEnabled.value) {
                            controller.setWakeWordMode(true)
                            addLog("Wake-word listening started (say Jarvis first)")
                        } else {
                            controller.setWakeWordMode(false)
                            controller.startListening(languageTag.value)
                            addLog("Voice listening started")
                        }
                    } else {
                        showMicrophoneRationale.value = true
                    }
                }
                fun checkForUpdate() {
                    updateStatus.value = "Checking for updates…"
                    coroutineScope.launch {
                        try {
                            val info = withContext(Dispatchers.IO) { UpdateChecker(context).check() }
                            updateInfoState.value = info
                            updateStatus.value = info.message
                            addLog("Update check: ${info.message}")
                        } catch (exception: Exception) {
                            updateStatus.value = "Update check fail: ${exception.message?.take(120) ?: "network error"}"
                        }
                    }
                }
                // Check releases automatically when ORION AI opens, then refresh every six hours
                // while the app is alive. The existing update card presents the install action.
                LaunchedEffect(Unit) {
                    checkForUpdate()
                    while (true) {
                        delay(6 * 60 * 60 * 1000L)
                        checkForUpdate()
                    }
                }
                fun openUpdateDownload() {
                    val info = updateInfoState.value ?: return
                    val url = info.downloadUrl ?: return
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                        UpdateChecker(context).markSeen(info.assetId)
                        addLog("Opened APK download: ${info.versionLabel}")
                    } catch (exception: Exception) {
                        updateStatus.value = "Could not open browser: ${exception.message?.take(100) ?: "unknown error"}"
                    }
                }
                DisposableEffect(controller, lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_STOP) {
                            controller.cancelListening()
                            controller.stopSpeaking()
                            isListeningUi.value = false
                            status.value = "Voice stopped because ORION AI moved to the background"
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        controller.shutdown()
                    }
                }
                DisposableEffect(textRecognizer) {
                    onDispose { textRecognizer.close() }
                }
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        error.value = ""
                        controller.startListening(languageTag.value)
                        addLog("Microphone permission granted; listening started")
                    } else {
                        status.value = "Microphone permission denied"
                    }
                }
                BackHandler(enabled = screen.value != Screen.Home) {
                    screen.value = Screen.Home
                }

                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF070B16)) {
                    if (showMicrophoneRationale.value) {
                        AlertDialog(
                            onDismissRequest = { showMicrophoneRationale.value = false },
                            title = { Text("Allow microphone access?") },
                            text = {
                                Text(
                                    "ORION AI needs microphone permission only to listen after you choose Start listening. " +
                                        "Your Android speech-recognition service may process audio under its own privacy policy. " +
                                        "You can deny access now or revoke it later in Android settings."
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    showMicrophoneRationale.value = false
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }) { Text("Continue") }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    showMicrophoneRationale.value = false
                                    status.value = "Microphone access not requested"
                                }) { Text("Not now") }
                            }
                        )
                    }
                    when (screen.value) {
                        Screen.Home -> {
                            Column(
                                modifier = Modifier.fillMaxSize()
                                    .background(Brush.linearGradient(listOf(Color(0xFF160712), Color(0xFF1B1025), Color(0xFF050A14))))
                                    .border(1.dp, Color(0x33FF3D62), RoundedCornerShape(26.dp))
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("ORION // COMMAND DECK", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF), fontWeight = FontWeight.Black)
                                        Text("AUTONOMOUS ASSISTANT SYSTEM", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8CEBFF))
                                    }
                                    TextButton(onClick = { checkForUpdate() }) { Text("SYNC / UPDATE") }
                                }
                                Text("CRIMSON SENTINEL  //  SYSTEM MONITOR", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF7186), fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OrionHudReadout(
                                        "VOICE",
                                        when { isListeningUi.value -> "LISTENING"; isThinking.value -> "PROCESSING"; else -> "STANDBY" },
                                        Color(0xFFFF4568),
                                        Modifier.weight(1f)
                                    )
                                    OrionHudReadout(
                                        "AI LINK",
                                        when {
                                            hasSavedAiKey.value && allowCloudForRequest.value -> "API ON"
                                            hasSavedAiKey.value -> "API READY"
                                            apiConnectionStatus.value.startsWith("Connected") -> "BACKEND UP"
                                            isConfiguredBackendUrl(apiBaseUrl.value) -> "BACKEND"
                                            else -> "OFFLINE"
                                        },
                                        Color(0xFF8CEBFF),
                                        Modifier.weight(1f)
                                    )
                                    OrionHudReadout("AGENT CORE", "25 PROFILES", Color(0xFFB99AFF), Modifier.weight(1f))
                                }
                                Spacer(Modifier.height(12.dp))
                                OrionGuardianCore(
                                    active = isListeningUi.value,
                                    thinking = isThinking.value,
                                    pulse = pulseOn.value,
                                    modifier = Modifier.size(220.dp)
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    when {
                                        isThinking.value -> "Thinking…"
                                        isListeningUi.value -> "Listening… speak now"
                                        else -> "Ready — tap ON and speak"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFF5FAFF)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    when {
                                        hasSavedAiKey.value && allowCloudForRequest.value ->
                                            "Provider API active · ${DirectAiClient.presetById(selectedProviderId.value).displayName}"
                                        hasSavedAiKey.value ->
                                            "API key saved. Enable provider API below to use it for voice replies."
                                        !isConfiguredBackendUrl(apiBaseUrl.value) ->
                                            "No live backend URL or provider API key is configured yet."
                                        else -> "Voice replies use your configured backend."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Use provider API for voice and chat")
                                        Text(
                                            "Only sends requests to the selected provider while enabled.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = allowCloudForRequest.value,
                                        enabled = hasSavedAiKey.value,
                                        onCheckedChange = {
                                            allowCloudForRequest.value = it
                                            providerApiConsentStore.setEnabled(it)
                                        }
                                    )
                                }
                                if (!hasSavedAiKey.value && !isConfiguredBackendUrl(apiBaseUrl.value)) {
                                    TextButton(onClick = { screen.value = Screen.More }) {
                                        Text("Set up AI API connection")
                                    }
                                }
                                if (error.value.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(error.value, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(12.dp))
                                if (partialTranscript.value.isNotBlank()) {
                                    Text("…${partialTranscript.value}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF8CEBFF))
                                } else if (finalTranscript.value.isNotBlank()) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color(0x55417B9D),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x337ED7F4))
                                    ) {
                                        Text("You: ${finalTranscript.value}", modifier = Modifier.padding(12.dp), maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (lastReply.value.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color(0x443E4B70),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x337ED7F4))
                                    ) {
                                        Text("ORION AI: ${lastReply.value}", modifier = Modifier.padding(12.dp), maxLines = 7, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Surface(
                                    onClick = {
                                        when {
                                            isThinking.value -> controller.stopSpeaking()
                                            isListeningUi.value -> {
                                                controller.stopListening()
                                                addLog("Stopped listening")
                                            }
                                            else -> startVoice()
                                        }
                                    },
                                    modifier = Modifier.size(132.dp),
                                    shape = CircleShape,
                                    color = Color(0xCC17243A),
                                    border = androidx.compose.foundation.BorderStroke(
                                        2.dp,
                                        if (isListeningUi.value || isThinking.value) Color(0xFF8CEBFF) else Color(0x667ED7F4)
                                    ),
                                    shadowElevation = JarvisDimensions.panelElevation
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            if (isListeningUi.value || isThinking.value) "STOP" else "ON",
                                            fontSize = 30.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFF2FAFF)
                                        )
                                        Text(
                                            if (isListeningUi.value) "Stop listening" else if (isThinking.value) "Stop speaking" else "Speak",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFC4D0E3)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(18.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OrionHudAction("CHAT CORE", "Talk to ORION", "01 / CHAT", Color(0xFF8CEBFF), Modifier.weight(1f)) { screen.value = Screen.Chat }
                                    OrionHudAction("AGENT HUB", "Deploy role agents", "02 / AGENTS", Color(0xFFFF4568), Modifier.weight(1f)) { screen.value = Screen.Agents }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OrionHudAction("MEMORY BANK", "Private knowledge", "03 / MEMORY", Color(0xFFB99AFF), Modifier.weight(1f)) { screen.value = Screen.Memory }
                                    OrionHudAction("3D WORKSHOP", "Create 3D assets", "04 / VISUAL", Color(0xFFFFB86B), Modifier.weight(1f)) { screen.value = Screen.Editor }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OrionHudAction("SYSTEM CONFIG", "Providers & controls", "05 / SETTINGS", Color(0xFF8CEBFF), Modifier.weight(1f)) { screen.value = Screen.More }
                                    OrionHudAction("ACTIVITY LOG", "Recent operations", "06 / HISTORY", Color(0xFF9FE3B2), Modifier.weight(1f)) { screen.value = Screen.Log }
                                }
                                OrionHudAction("LEARNING LAB", "Improve the assistant", "07 / TRAINING", Color(0xFFB99AFF), Modifier.fillMaxWidth()) { screen.value = Screen.Learning }
                                if (updateInfoState.value?.updateAvailable == true) {
                                    Spacer(Modifier.height(10.dp))
                                    Button(onClick = { openUpdateDownload() }) { Text("Download update (${updateInfoState.value?.versionLabel})") }
                                }
                                if (updateStatus.value.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(updateStatus.value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Screen.Learning -> {
                            LearningLabScreen(api = apiClient) { screen.value = Screen.Home }
                        }
                        Screen.Memory -> {
                            JarvisMemoryScreen(api = apiClient, keyStore = memoryKeyStore) {
                                screen.value = Screen.Home
                            }
                        }
                        Screen.Editor -> {
                            Orion3DEditorScreen { screen.value = Screen.Home }
                        }
                        Screen.Agents -> {
                            AgentHubScreen(api = apiClient) { screen.value = Screen.Home }
                        }
                        Screen.Chat -> {
                            Column(
                                modifier = Modifier.fillMaxSize()
                                    .background(Brush.linearGradient(listOf(Color(0xFF07101F), Color(0xFF111A31), Color(0xFF090D1A))))
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(JarvisDimensions.panelVerticalSpacing)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Home") }
                                    Text("Chat", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                }
                                GlassPanel {
                                    Text("ORION AI", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                    Text("Your private assistant · Model router", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Allow cloud for this request")
                                            Text("Off = local-only privacy mode (backend)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(
                                            checked = allowCloudForRequest.value,
                                            enabled = hasSavedAiKey.value,
                                            onCheckedChange = {
                                                allowCloudForRequest.value = it
                                                providerApiConsentStore.setEnabled(it)
                                            }
                                        )
                                    }
                                    OutlinedTextField(
                                        value = chatInput.value,
                                        onValueChange = { chatInput.value = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Message ORION AI") },
                                        placeholder = { Text("Type your question…") },
                                        minLines = 2,
                                        maxLines = 4,
                                        shape = RoundedCornerShape(JarvisDimensions.buttonRadius),
                                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color(0xFF8CEBFF),
                                            unfocusedBorderColor = Color(0x668CEBFF),
                                            focusedContainerColor = Color(0x33101B2C),
                                            unfocusedContainerColor = Color(0x33101B2C),
                                            focusedTextColor = Color(0xFFF1F5FF),
                                            unfocusedTextColor = Color(0xFFF1F5FF)
                                        )
                                    )
                                    Button(
                                        enabled = chatInput.value.isNotBlank() && !isSendingChat.value,
                                        onClick = {
                                            val prompt = chatInput.value.trim()
                                            if (prompt.isNotEmpty() && !isSendingChat.value) {
                                                chatMessages.add(AiChatMessage(role = "user", content = prompt))
                                                chatInput.value = ""
                                                isSendingChat.value = true
                                                chatStatus.value = "ORION AI is thinking…"
                                                addLog("Sent chat message: ${prompt.take(80)}")
                                                coroutineScope.launch {
                                                    try {
                                                        val reply = fetchReply(chatMessages.toList())
                                                        chatMessages.add(AiChatMessage(role = "assistant", content = reply))
                                                        chatStatus.value = "Response received"
                                                        addLog("Received chat response: ${reply.take(120)}")
                                                    } catch (exception: Exception) {
                                                        chatStatus.value = "No response: ${exception.message?.take(160) ?: "check your network"}"
                                                    } finally {
                                                        isSendingChat.value = false
                                                    }
                                                }
                                            }
                                        }
                                    ) { Text(if (isSendingChat.value) "Thinking…" else "Send message") }
                                    chatMessages.takeLast(10).forEach { message ->
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (message.role == "user") Color(0x55417B9D) else Color(0x443E4B70),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x337ED7F4))
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    if (message.role == "user") "YOU" else "ORION AI",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF8CEBFF)
                                                )
                                                Text(message.content)
                                            }
                                        }
                                    }
                                    Text(chatStatus.value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Screen.More -> {
                            Column(
                                modifier = Modifier.fillMaxSize()
                                    .background(Brush.linearGradient(listOf(Color(0xFF07101F), Color(0xFF111A31), Color(0xFF090D1A))))
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Home") }
                                    Text("Settings & More", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                }
                                GlassPanel {
                                    Text("AI Provider API", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Quick setup: choose Groq Cloud, add your own provider API key, save it, then enable Use provider API for voice and chat in Home or here in Settings. The key is encrypted on this phone and is never committed to the repository.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            context.startActivity(
                                                Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse(DirectAiClient.presetById(selectedProviderId.value).keyPortalUrl)
                                                )
                                            )
                                        }
                                    ) { Text("Get ${DirectAiClient.presetById(selectedProviderId.value).displayName} API key") }
                                    DirectAiClient.presets.forEach { preset ->
                                        val selected = selectedProviderId.value == preset.id
                                        Button(
                                            onClick = {
                                                selectedProviderId.value = preset.id
                                                aiKeyStore.saveProvider(preset.id)
                                                hasSavedAiKey.value = aiKeyStore.readKey(preset.id) != null
                                                aiKeyStatus.value = if (hasSavedAiKey.value) {
                                                    "Encrypted API key ready for ${preset.displayName}"
                                                } else {
                                                    "No API key saved for ${preset.displayName} yet"
                                                }
                                                providerConnectionStatus.value = "Provider connection has not been tested"
                                            },
                                            enabled = !selected
                                        ) {
                                            Text((if (selected) "✓ " else "") + "${preset.displayName} · ${preset.model}")
                                        }
                                    }
                                    OutlinedTextField(
                                        value = aiKeyInput.value,
                                        onValueChange = { aiKeyInput.value = it },
                                        label = { Text("Provider API key") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        enabled = aiKeyInput.value.isNotBlank(),
                                        onClick = {
                                            try {
                                                aiKeyStore.saveKey(aiKeyInput.value.trim(), selectedProviderId.value)
                                                aiKeyInput.value = ""
                                                hasSavedAiKey.value = true
                                                aiKeyStatus.value = "API key saved (${DirectAiClient.presetById(selectedProviderId.value).displayName}). Test the connection below."
                                                providerConnectionStatus.value = "Provider connection has not been tested"
                                                addLog("Saved provider API key: ${selectedProviderId.value}")
                                            } catch (exception: Exception) {
                                                aiKeyStatus.value = "Could not save API key: ${exception.message ?: "Unknown error"}"
                                            }
                                        }
                                    ) { Text("Save API key") }
                                    Button(
                                        enabled = hasSavedAiKey.value,
                                        onClick = {
                                            aiKeyStore.clearKey(selectedProviderId.value)
                                            hasSavedAiKey.value = false
                                            aiKeyStatus.value = "API key removed"
                                            providerConnectionStatus.value = "No provider API key saved"
                                            addLog("Removed provider API key")
                                        }
                                    ) { Text("Clear API key") }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Use provider API for voice and chat")
                                            Text(
                                                "ON sends requests to the selected provider using your saved key. OFF keeps this phone from using that provider.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = allowCloudForRequest.value,
                                            enabled = hasSavedAiKey.value,
                                            onCheckedChange = { enabled ->
                                                allowCloudForRequest.value = enabled
                                                providerApiConsentStore.setEnabled(enabled)
                                            }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Wake word gate")
                                            Text(
                                                "ON = command sirf 'Jarvis'/'ORION' ke saath chalegi. OFF = seedhi command.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = wakeWordEnabled.value,
                                            onCheckedChange = { enabled ->
                                                wakeWordEnabled.value = enabled
                                                controller.setWakeWordMode(enabled)
                                            }
                                        )
                                    }
                                    Button(
                                        enabled = hasSavedAiKey.value && providerConnectionStatus.value != "Testing provider connection…",
                                        onClick = {
                                            providerConnectionStatus.value = "Testing provider connection…"
                                            coroutineScope.launch {
                                                try {
                                                    val key = aiKeyStore.readKey(selectedProviderId.value)
                                                        ?: throw IllegalStateException("No API key is saved for ${DirectAiClient.presetById(selectedProviderId.value).displayName}")
                                                    val preset = DirectAiClient.presetById(selectedProviderId.value)
                                                    val response = withContext(Dispatchers.IO) {
                                                        DirectAiClient.chat(
                                                            key,
                                                            preset,
                                                            listOf(
                                                                AiChatMessage("user", "Reply with exactly OK to confirm the API connection.")
                                                            )
                                                        )
                                                    }
                                                    providerConnectionStatus.value =
                                                        if (response.isNotBlank()) {
                                                            "Connected · ${preset.displayName} · ${preset.model}. Turn on Use provider API for voice and chat to route ORION requests here."
                                                        } else {
                                                            "Connection failed: provider returned an empty response"
                                                        }
                                                } catch (exception: Exception) {
                                                    providerConnectionStatus.value =
                                                        "Connection failed: ${exception.message?.take(180) ?: "check the key and network"}"
                                                }
                                            }
                                        }
                                    ) { Text("Test provider connection") }
                                    Text(providerConnectionStatus.value)
                                    Text(if (hasSavedAiKey.value) "Key status: saved" else "Key status: not saved")
                                    Text(aiKeyStatus.value)
                                }
                                GlassPanel {
                                    Text("Backend connection", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (!isConfiguredBackendUrl(apiBaseUrl.value)) {
                                            "Not configured: this APK contains a placeholder URL (localhost.invalid), not a live API server. Use the provider API above or enter your real HTTPS backend URL."
                                        } else {
                                            "Configure an HTTPS backend. HTTP is allowed only for localhost or 127.0.0.1; use HTTPS for a backend running on another device or computer."
                                        }
                                    )
                                    OutlinedTextField(
                                        value = apiEndpointInput.value,
                                        onValueChange = { apiEndpointInput.value = it },
                                        label = { Text("Backend base URL") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(JarvisDimensions.buttonRadius),
                                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color(0xFF8CEBFF),
                                            unfocusedBorderColor = Color(0x668CEBFF),
                                            focusedContainerColor = Color(0x33101B2C),
                                            unfocusedContainerColor = Color(0x33101B2C),
                                            focusedTextColor = Color(0xFFF1F5FF),
                                            unfocusedTextColor = Color(0xFFF1F5FF)
                                        )
                                    )
                                    Button(
                                        onClick = {
                                            try {
                                                apiEndpointStore.saveEndpoint(apiEndpointInput.value)
                                                apiBaseUrl.value = apiEndpointStore.readEndpoint(defaultApiBaseUrl)
                                                apiEndpointInput.value = apiBaseUrl.value
                                                apiEndpointStatus.value = "Backend URL saved"
                                                apiConnectionStatus.value = "Connection not tested"
                                                addLog("Saved backend URL")
                                            } catch (exception: IllegalArgumentException) {
                                                apiEndpointStatus.value = exception.message ?: "Invalid backend URL"
                                            } catch (exception: Exception) {
                                                apiEndpointStatus.value = exception.message ?: "Could not save backend URL"
                                            }
                                        },
                                        enabled = apiEndpointInput.value.isNotBlank()
                                    ) { Text("Save backend URL") }
                                    Button(onClick = {
                                        apiEndpointStore.clearEndpoint()
                                        apiBaseUrl.value = defaultApiBaseUrl
                                        apiEndpointInput.value = defaultApiBaseUrl
                                        apiEndpointStatus.value = "Restored default backend URL"
                                        apiConnectionStatus.value = "Connection not tested"
                                    }) { Text("Reset backend URL") }
                                    Text(apiEndpointStatus.value)
                                }
                                GlassPanel {
                                    Text("Backend security", style = MaterialTheme.typography.titleMedium)
                                    Text("Owner API token is encrypted with Android Keystore and is never shown again after saving.")
                                    OutlinedTextField(
                                        value = apiTokenInput.value,
                                        onValueChange = { apiTokenInput.value = it },
                                        label = { Text("Owner API token") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true
                                    )
                                    Button(
                                        enabled = apiTokenInput.value.isNotBlank(),
                                        onClick = {
                                            try {
                                                apiTokenStore.saveToken(apiTokenInput.value.trim())
                                                apiTokenInput.value = ""
                                                hasSavedApiToken.value = true
                                                apiTokenStatus.value = "Owner token saved securely on this device"
                                            } catch (exception: Exception) {
                                                apiTokenStatus.value = "Could not save token: ${exception.message ?: "Unknown error"}"
                                            }
                                        }
                                    ) { Text("Save token securely") }
                                    Button(
                                        enabled = hasSavedApiToken.value,
                                        onClick = {
                                            apiTokenStore.clearToken()
                                            hasSavedApiToken.value = false
                                            apiTokenInput.value = ""
                                            apiTokenStatus.value = "Saved owner token cleared from this device"
                                        }
                                    ) { Text("Clear saved token") }
                                    Text(if (hasSavedApiToken.value) "Token status: saved" else "Token status: not saved")
                                    Text(apiTokenStatus.value)
                                    Button(onClick = {
                                        apiConnectionStatus.value = "Connecting…"
                                        coroutineScope.launch {
                                            try {
                                                val response = withContext(Dispatchers.IO) { apiClient.health() }
                                                apiConnectionStatus.value = "Backend response: ${response.status}"
                                            } catch (exception: Exception) {
                                                apiConnectionStatus.value = "Connection failed: ${exception.message ?: "Check backend URL and network"}"
                                            }
                                        }
                                    }) { Text("Test backend connection") }
                                    Text("Backend URL: ${apiBaseUrl.value}")
                                    Text(apiConnectionStatus.value)
                                }
                                GlassPanel {
                                    Text("Device registration", style = MaterialTheme.typography.titleMedium)
                                    Text("Registration sends a random app-install ID, device label, Android API level, and app version only after you tap the button. It does not send hardware identifiers.")
                                    Button(onClick = {
                                        deviceRegistrationStatus.value = "Registering this app installation…"
                                        val request = DeviceRegistrationRequest(
                                            device_id = deviceIdentityStore.getOrCreateId(),
                                            device_label = "${Build.MANUFACTURER} ${Build.MODEL}".take(80),
                                            android_api_level = Build.VERSION.SDK_INT,
                                            app_version = BuildConfig.VERSION_NAME
                                        )
                                        coroutineScope.launch {
                                            try {
                                                val response = withContext(Dispatchers.IO) {
                                                    apiClient.registerDevice(request)
                                                }
                                                deviceRegistrationStatus.value =
                                                    "Registered: ${response.device_label} · ${response.device_id}"
                                                addLog("Device registered")
                                            } catch (exception: Exception) {
                                                deviceRegistrationStatus.value =
                                                    "Registration failed: ${exception.message ?: "Check backend URL and owner token"}"
                                            }
                                        }
                                    }) { Text("Register this device") }
                                    Text(deviceRegistrationStatus.value)
                                }
                                GlassPanel {
                                    Text("Vision · On-device OCR", style = MaterialTheme.typography.titleMedium)
                                    Text("Images are selected through Android Photo Picker and processed on this device. ORION AI does not upload the image.")
                                    Button(onClick = {
                                        imagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }) {
                                        Text("Choose image")
                                    }
                                    Button(
                                        enabled = selectedImageUri.value != null,
                                        onClick = {
                                            val uri = selectedImageUri.value ?: return@Button
                                            visionStatus.value = "Reading image on this device…"
                                            visionText.value = ""
                                            try {
                                                val image = InputImage.fromFilePath(context, uri)
                                                textRecognizer.process(image)
                                                    .addOnSuccessListener { result ->
                                                        visionText.value = result.text
                                                        visionStatus.value = if (result.text.isBlank()) {
                                                            "No readable text found in this image"
                                                        } else {
                                                            "On-device text recognition complete"
                                                        }
                                                        addLog("Ran on-device OCR")
                                                    }
                                                    .addOnFailureListener { exception ->
                                                        visionStatus.value = "Image analysis failed: ${exception.message ?: "Unknown error"}"
                                                    }
                                            } catch (exception: Exception) {
                                                visionStatus.value = "Could not open image: ${exception.message ?: "Unknown error"}"
                                            }
                                        }
                                    ) {
                                        Text("Analyze image")
                                    }
                                    Text(visionStatus.value)
                                    if (visionText.value.isNotBlank()) {
                                        Text("Recognized text:")
                                        Text(visionText.value)
                                    }
                                }
                                GlassPanel {
                                    Text("Device controls", style = MaterialTheme.typography.titleMedium)
                                    Text(deviceStatus.value)
                                    Button(onClick = {
                                        deviceCapabilities.value = DeviceCapabilitiesProvider(context).read()
                                        deviceStatus.value = "Device information refreshed"
                                    }) {
                                        Text("Refresh device status")
                                    }
                                    Text("Device: ${deviceCapabilities.value.manufacturer} ${deviceCapabilities.value.model} · Android API ${deviceCapabilities.value.androidApiLevel}")
                                    Text("RAM: ${deviceCapabilities.value.totalRamBytes / (1024L * 1024L)} MB · CPU ABI: ${deviceCapabilities.value.supportedAbis.firstOrNull() ?: "Unknown"}")
                                    Text("Available storage: ${deviceCapabilities.value.availableStorageBytes / (1024 * 1024)} MB")
                                    Text("Battery: ${deviceCapabilities.value.batteryPercent?.let { "$it%" } ?: "Unavailable"} · ${when (deviceCapabilities.value.isCharging) { true -> "Charging"; false -> "Not charging"; null -> "Power status unavailable" }}")
                                    Button(onClick = {
                                        deviceStatus.value = if (deviceController.openWifiSettings()) "Opened Wi-Fi settings" else "Could not open Wi-Fi settings"
                                    }, enabled = deviceController.canOpenWifiSettings()) { Text("Open Wi-Fi settings") }
                                    Button(onClick = {
                                        deviceStatus.value = if (deviceController.openBluetoothSettings()) "Opened Bluetooth settings" else "Could not open Bluetooth settings"
                                    }, enabled = deviceController.canOpenBluetoothSettings()) { Text("Open Bluetooth settings") }
                                    Button(onClick = {
                                        deviceStatus.value = if (deviceController.openDisplaySettings()) "Opened display settings" else "Could not open display settings"
                                    }, enabled = deviceController.canOpenDisplaySettings()) { Text("Open Display settings") }
                                    Button(onClick = {
                                        deviceStatus.value = if (deviceController.openAppSettings()) "Opened ORION AI app settings" else "Could not open ORION AI app settings"
                                    }, enabled = deviceController.canOpenAppSettings()) { Text("Open ORION AI app settings") }
                                    Button(onClick = {
                                        deviceStatus.value = if (deviceController.openSoundSettings()) "Opened sound settings" else "Could not open sound settings"
                                    }, enabled = deviceController.canOpenSoundSettings()) { Text("Open sound settings") }
                                    Button(onClick = {
                                        deviceStatus.value = if (deviceController.openNotificationSettings()) "Opened ORION AI notification settings" else "Could not open notification settings"
                                    }, enabled = deviceController.canOpenNotificationSettings()) { Text("Open notification settings") }
                                }
                                GlassPanel {
                                    Text("Speech language: English (US)")
                                    Text("Voice profile: ORION Commander · Deep, clear and measured")
                                    Button(onClick = {
                                        languageTag.value = "en-US"
                                        languageName.value = "English (US)"
                                        controller.setLanguage("en-US")
                                        status.value = "English commander voice enabled"
                                    }) {
                                        Text("Enable English commander voice")
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(status.value)
                                    if (partialTranscript.value.isNotBlank()) {
                                        Spacer(Modifier.height(12.dp))
                                        Text("Hearing: ${partialTranscript.value}")
                                    }
                                    if (finalTranscript.value.isNotBlank()) {
                                        Spacer(Modifier.height(12.dp))
                                        Text("You said: ${finalTranscript.value}")
                                    }
                                    if (error.value.isNotBlank()) {
                                        Spacer(Modifier.height(12.dp))
                                        Text(error.value, color = MaterialTheme.colorScheme.error)
                                    }
                                    Spacer(Modifier.height(20.dp))
                                    Text("Microphone privacy: ORION AI requests microphone access only when you tap Start listening. You can deny or revoke this permission in Android settings. Speech may be processed by your selected Android recognition service according to its privacy policy.")
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        enabled = controller.isRecognitionAvailable,
                                        onClick = { startVoice() }
                                    ) {
                                        Text("Start listening")
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = { controller.stopListening() }) {
                                        Text("Stop listening")
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = { controller.cancelListening() }) {
                                        Text("Cancel")
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = { controller.speak("ORION online. I am ready. State your command.") }) {
                                        Text("Test ORION commander voice")
                                    }
                                    if (!controller.isRecognitionAvailable) {
                                        Spacer(Modifier.height(12.dp))
                                        Text("Speech recognition is not available on this device.")
                                    }
                                }
                            }
                        }
                        Screen.Log -> {
                            Column(
                                modifier = Modifier.fillMaxSize()
                                    .background(Brush.linearGradient(listOf(Color(0xFF07101F), Color(0xFF111A31), Color(0xFF090D1A))))
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Home") }
                                    Text("Action Log", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                }
                                GlassPanel {
                                    Text("Activity performed by ORION AI is recorded here. Logs are stored on this device only.")
                                    Button(onClick = {
                                        actionLogStore.clear()
                                        logEntries.clear()
                                        addLog("Cleared activity log")
                                    }) { Text("Clear log") }
                                    Spacer(Modifier.height(8.dp))
                                    if (logEntries.isEmpty()) {
                                        Text("No activity yet. Tap ON on the Home screen to start using ORION AI.")
                                    } else {
                                        logEntries.forEach { entry ->
                                            Text(entry, style = MaterialTheme.typography.bodySmall)
                                            Spacer(Modifier.height(4.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun OrionHudReadout(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0x99101828),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelMedium, color = Color(0xFFF4F7FF), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun OrionHudAction(
    title: String,
    subtitle: String,
    index: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(88.dp),
        color = Color(0xCC101827),
        shape = RoundedCornerShape(15.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.62f)),
        shadowElevation = 5.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(index, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(6.dp).background(accent, CircleShape))
            }
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color(0xFFF5FAFF), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFFA8B6CC), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun OrionGuardianCore(
    active: Boolean,
    thinking: Boolean,
    pulse: Boolean,
    modifier: Modifier = Modifier
) {
    // A lightweight, original sci-fi sentinel silhouette. The existing moving
    // crimson core stays layered in front; no game assets or heavy 3D runtime.
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        OrionGuardianAvatar(active, thinking, pulse, Modifier.fillMaxSize())
        OrionCrimsonOrb(
            active = active,
            thinking = thinking,
            pulse = pulse,
            modifier = Modifier.size(104.dp).offset(y = 34.dp)
        )
    }
}

@Composable
private fun OrionGuardianAvatar(
    active: Boolean,
    thinking: Boolean,
    pulse: Boolean,
    modifier: Modifier = Modifier
) {
    val glow = when {
        thinking -> 1f
        active -> 0.92f
        pulse -> 0.72f
        else -> 0.56f
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val haloCenter = Offset(cx, h * 0.48f)
        val unit = w.coerceAtMost(h)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x66FF244F).copy(alpha = glow),
                    Color(0x229A1738).copy(alpha = glow),
                    Color.Transparent
                ),
                center = haloCenter,
                radius = unit * 0.49f
            ),
            radius = unit * 0.49f,
            center = haloCenter
        )

        // Long shoulder mantle and back armor.
        val mantle = Path().apply {
            moveTo(cx - w * 0.15f, h * 0.39f)
            lineTo(cx - w * 0.31f, h * 0.43f)
            cubicTo(w * 0.10f, h * 0.55f, w * 0.12f, h * 0.83f, w * 0.22f, h * 0.96f)
            lineTo(cx, h * 0.84f)
            lineTo(cx + w * 0.22f, h * 0.96f)
            cubicTo(w * 0.88f, h * 0.83f, w * 0.90f, h * 0.55f, cx + w * 0.31f, h * 0.43f)
            lineTo(cx + w * 0.15f, h * 0.39f)
            close()
        }
        drawPath(
            mantle,
            Brush.linearGradient(
                colors = listOf(Color(0xFF4B1023), Color(0xFF130D1B), Color(0xFF3B0D20)),
                start = Offset(0f, h * 0.42f),
                end = Offset(w, h)
            )
        )

        // Chest armor.
        val torso = Path().apply {
            moveTo(cx - w * 0.15f, h * 0.40f)
            lineTo(cx + w * 0.15f, h * 0.40f)
            lineTo(cx + w * 0.27f, h * 0.57f)
            lineTo(cx + w * 0.20f, h * 0.91f)
            lineTo(cx, h * 0.99f)
            lineTo(cx - w * 0.20f, h * 0.91f)
            lineTo(cx - w * 0.27f, h * 0.57f)
            close()
        }
        drawPath(
            torso,
            Brush.linearGradient(
                colors = listOf(Color(0xFF6E1830), Color(0xFF25101F), Color(0xFF090C18)),
                start = Offset(cx - w * 0.22f, h * 0.42f),
                end = Offset(cx + w * 0.15f, h)
            )
        )

        // Angular shoulder plates with hot crimson outer edges.
        val leftPlate = Path().apply {
            moveTo(cx - w * 0.17f, h * 0.44f)
            lineTo(cx - w * 0.31f, h * 0.42f)
            lineTo(w * 0.11f, h * 0.59f)
            lineTo(w * 0.19f, h * 0.78f)
            lineTo(cx - w * 0.12f, h * 0.70f)
            close()
        }
        val rightPlate = Path().apply {
            moveTo(cx + w * 0.17f, h * 0.44f)
            lineTo(cx + w * 0.31f, h * 0.42f)
            lineTo(w * 0.89f, h * 0.59f)
            lineTo(w * 0.81f, h * 0.78f)
            lineTo(cx + w * 0.12f, h * 0.70f)
            close()
        }
        val armorBrush = Brush.linearGradient(
            listOf(Color(0xFFFF536F), Color(0xFF561329), Color(0xFF170D1A)),
            start = Offset(0f, h * 0.42f),
            end = Offset(w, h * 0.76f)
        )
        drawPath(leftPlate, armorBrush)
        drawPath(rightPlate, armorBrush)
        drawLine(Color(0xFFFF6B83).copy(alpha = glow), Offset(w * 0.12f, h * 0.59f), Offset(cx - w * 0.12f, h * 0.68f), 2.4.dp.toPx())
        drawLine(Color(0xFFFF6B83).copy(alpha = glow), Offset(w * 0.88f, h * 0.59f), Offset(cx + w * 0.12f, h * 0.68f), 2.4.dp.toPx())

        // Spiked crimson crest: original futuristic silhouette, not game artwork.
        val crest = Path().apply {
            moveTo(cx - w * 0.18f, h * 0.32f)
            lineTo(cx - w * 0.23f, h * 0.13f)
            lineTo(cx - w * 0.08f, h * 0.21f)
            lineTo(cx, h * 0.055f)
            lineTo(cx + w * 0.07f, h * 0.21f)
            lineTo(cx + w * 0.22f, h * 0.12f)
            lineTo(cx + w * 0.17f, h * 0.34f)
            close()
        }
        drawPath(
            crest,
            Brush.linearGradient(
                listOf(Color(0xFFFFB0BC), Color(0xFFFF315B), Color(0xFF681029)),
                start = Offset(cx, h * 0.06f),
                end = Offset(cx, h * 0.37f)
            )
        )

        // Helmet shell and cheek guards.
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF5B1A35), Color(0xFF190E1C), Color(0xFF080A13)),
                center = Offset(cx - w * 0.05f, h * 0.23f),
                radius = w * 0.24f
            ),
            topLeft = Offset(cx - w * 0.19f, h * 0.17f),
            size = Size(w * 0.38f, h * 0.31f)
        )
        val visor = Path().apply {
            moveTo(cx - w * 0.16f, h * 0.27f)
            lineTo(cx + w * 0.16f, h * 0.27f)
            lineTo(cx + w * 0.12f, h * 0.37f)
            lineTo(cx, h * 0.41f)
            lineTo(cx - w * 0.12f, h * 0.37f)
            close()
        }
        drawPath(visor, Brush.linearGradient(listOf(Color(0xFF100B16), Color(0xFF3A1025), Color(0xFF0B0D17))))
        drawLine(Color(0xFFFFD8DE).copy(alpha = glow), Offset(cx - w * 0.115f, h * 0.315f), Offset(cx - w * 0.045f, h * 0.305f), 2.4.dp.toPx())
        drawLine(Color(0xFFFFD8DE).copy(alpha = glow), Offset(cx + w * 0.045f, h * 0.305f), Offset(cx + w * 0.115f, h * 0.315f), 2.4.dp.toPx())
        drawLine(Color(0xFFFF345F).copy(alpha = glow), Offset(cx, h * 0.34f), Offset(cx, h * 0.39f), 1.8.dp.toPx())

        // Red power conduits and the central reactor mount below the helmet.
        drawLine(Color(0xFFFF4B69).copy(alpha = glow), Offset(cx - w * 0.11f, h * 0.49f), Offset(cx - w * 0.18f, h * 0.62f), 2.dp.toPx())
        drawLine(Color(0xFFFF4B69).copy(alpha = glow), Offset(cx + w * 0.11f, h * 0.49f), Offset(cx + w * 0.18f, h * 0.62f), 2.dp.toPx())
        drawCircle(
            color = Color(0xFFFF4968).copy(alpha = 0.24f * glow),
            radius = w * 0.18f,
            center = Offset(cx, h * 0.68f)
        )
        drawCircle(
            color = Color(0xFFFFA5B2).copy(alpha = 0.78f * glow),
            radius = w * 0.09f,
            center = Offset(cx, h * 0.68f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.7.dp.toPx())
        )
    }
}

@Composable
private fun OrionCrimsonOrb(
    active: Boolean,
    thinking: Boolean,
    pulse: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "orion-crimson-energy")
    val spin = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    thinking -> 950
                    active -> 1500
                    else -> 4200
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "energy-spin"
    ).value
    val counterSpin = transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    thinking -> 1450
                    active -> 2200
                    else -> 5600
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "energy-counter-spin"
    ).value
    val floatY = transition.animateFloat(
        initialValue = -4.5f,
        targetValue = 4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active || thinking) 1050 else 2350),
            repeatMode = RepeatMode.Reverse
        ),
        label = "energy-float"
    ).value
    val breathe = transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active || thinking) 780 else 1700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "energy-breathe"
    ).value

    Canvas(modifier = modifier) {
        val c = center.copy(y = center.y + floatY.dp.toPx())
        val radius = size.minDimension * 0.335f
        val intensity = when {
            thinking -> 1f
            active -> 0.88f
            else -> 0.62f
        }
        val scale = breathe * if (pulse && (active || thinking)) 1.035f else 1f

        // Crimson aura behind the sphere, with a soft radial falloff.
        drawCircle(
            color = Color(0xFFFF1744),
            radius = radius * 1.52f * scale,
            center = c,
            alpha = 0.09f * intensity
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFF3158).copy(alpha = 0.62f * intensity),
                    Color(0xFF9B102B).copy(alpha = 0.24f * intensity),
                    Color.Transparent
                ),
                center = c,
                radius = radius * 1.52f * scale
            ),
            radius = radius * 1.52f * scale,
            center = c
        )

        // Two tilted orbit bands create a continuously moving 3D energy cage.
        drawArc(
            color = Color(0xFFFF536C).copy(alpha = 0.88f * intensity),
            startAngle = spin,
            sweepAngle = 218f,
            useCenter = false,
            topLeft = Offset(c.x - radius * 1.48f, c.y - radius * 0.48f),
            size = Size(radius * 2.96f, radius * 0.96f),
            style = Stroke(width = 3.2.dp.toPx())
        )
        drawArc(
            color = Color(0xFFFFB1B9).copy(alpha = 0.72f * intensity),
            startAngle = counterSpin,
            sweepAngle = 142f,
            useCenter = false,
            topLeft = Offset(c.x - radius * 1.33f, c.y - radius * 0.35f),
            size = Size(radius * 2.66f, radius * 0.70f),
            style = Stroke(width = 1.8.dp.toPx())
        )
        drawArc(
            color = Color(0xFFB51C3C).copy(alpha = 0.82f * intensity),
            startAngle = spin + 155f,
            sweepAngle = 118f,
            useCenter = false,
            topLeft = Offset(c.x - radius * 1.42f, c.y - radius * 0.62f),
            size = Size(radius * 2.84f, radius * 1.24f),
            style = Stroke(width = 2.4.dp.toPx())
        )

        // Orbiting particles follow the energy bands.
        for (index in 0 until 9) {
            val angle = Math.toRadians((spin + index * 40f).toDouble())
            val particleX = c.x + cos(angle).toFloat() * radius * 1.37f
            val particleY = c.y + sin(angle).toFloat() * radius * 0.52f
            val particleRadius = if (index % 3 == 0) 3.2.dp.toPx() else 1.9.dp.toPx()
            drawCircle(
                color = if (index % 2 == 0) Color(0xFFFFD7DC) else Color(0xFFFF294F),
                radius = particleRadius,
                center = Offset(particleX, particleY),
                alpha = intensity
            )
        }

        // Deep red sphere with a dark core and hot specular highlight.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFF8999),
                    Color(0xFFFF294F),
                    Color(0xFFC20E32),
                    Color(0xFF390713),
                    Color(0xFF12040A)
                ),
                center = Offset(c.x - radius * 0.30f, c.y - radius * 0.36f),
                radius = radius * 1.62f
            ),
            radius = radius,
            center = c
        )
        drawCircle(
            color = Color(0xFFFF7186).copy(alpha = 0.88f * intensity),
            radius = radius,
            center = c,
            style = Stroke(width = 2.6.dp.toPx())
        )
        drawArc(
            color = Color(0xFFFFC3CA).copy(alpha = 0.58f * intensity),
            startAngle = counterSpin * 0.82f,
            sweepAngle = 92f,
            useCenter = false,
            topLeft = Offset(c.x - radius * 0.76f, c.y - radius * 0.76f),
            size = Size(radius * 1.52f, radius * 1.52f),
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.86f), Color(0xFFFFC6CF).copy(alpha = 0.16f), Color.Transparent),
                center = Offset(c.x - radius * 0.34f, c.y - radius * 0.40f),
                radius = radius * 0.48f
            ),
            radius = radius * 0.48f,
            center = Offset(c.x - radius * 0.34f, c.y - radius * 0.40f)
        )
        drawCircle(
            color = Color(0xFFFFE9EC).copy(alpha = 0.85f * intensity),
            radius = radius * 0.055f,
            center = Offset(c.x - radius * 0.36f, c.y - radius * 0.43f)
        )
    }
}

@Composable
private fun Button(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    MaterialButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(JarvisDimensions.buttonRadius),
        border = androidx.compose.foundation.BorderStroke(1.dp, JarvisPalette.cyan.copy(alpha = 0.47f)),
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = JarvisPalette.glassButton,
            contentColor = Color(0xFFF2FAFF),
            disabledContainerColor = JarvisPalette.disabledSurface,
            disabledContentColor = JarvisPalette.disabledForeground
        ),
        elevation = androidx.compose.material3.ButtonDefaults.buttonElevation(
            defaultElevation = 3.dp,
            pressedElevation = 1.dp
        ),
        content = content
    )
}

@Composable
private fun GlassPanel(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            .border(androidx.compose.foundation.BorderStroke(1.dp, JarvisPalette.glassBorder), RoundedCornerShape(JarvisDimensions.panelRadius)),
        shape = RoundedCornerShape(JarvisDimensions.panelRadius),
        color = JarvisPalette.surface,
        shadowElevation = 12.dp,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.background(Brush.linearGradient(listOf(Color(0x553E5D80), Color(0x221D3150), Color(0x443D2D69)))).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) { content() }
    }
}
