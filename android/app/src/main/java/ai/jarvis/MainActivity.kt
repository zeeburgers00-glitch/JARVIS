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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import ai.jarvis.ui.HolographicCoreView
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
import ai.jarvis.data.local.ApiEndpointStore
import ai.jarvis.data.local.ApiTokenStore
import ai.jarvis.data.local.DeviceIdentityStore
import ai.jarvis.data.local.MemoryKeyStore
import ai.jarvis.data.remote.AiChatMessage
import ai.jarvis.data.remote.AiChatRequest
import ai.jarvis.data.remote.DeviceRegistrationRequest
import ai.jarvis.data.remote.DirectAiClient
import ai.jarvis.data.remote.JarvisApi
import ai.jarvis.data.remote.MediaGenerationRequest
import ai.jarvis.data.remote.UpdateChecker
import ai.jarvis.data.remote.UpdateInfo
import ai.jarvis.device.DeviceActionController
import ai.jarvis.device.DeviceControlActivity
import ai.jarvis.device.AccessibilityControlBridge
import ai.jarvis.device.DeviceCapabilitiesProvider
import ai.jarvis.commands.PhoneCommands
import ai.jarvis.commands.VoiceCommand
import ai.jarvis.commands.VoiceCommandParser
import ai.jarvis.voice.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val JARVIS_SYSTEM_PROMPT =
    "You are JARVIS, a capable, warm bilingual assistant. Reply in the language and script the user uses: English in English, Urdu script in Urdu script, and Roman Urdu in Roman Urdu. " +
        "If the user mixes Urdu and English, respond naturally in the same mix. Never force English when the user speaks Urdu. " +
        "Keep voice replies concise, clear, respectful, emotionally aware, and easy to speak aloud. Match the user's emotional tone gently without pretending to feel emotions. " +
        "Do not claim actions you have not performed."

private fun detectVoiceEmotion(text: String): String {
    val words = text.lowercase()
    return when {
        listOf("excited", "awesome", "zabardast", "kamaal", "yay").any(words::contains) -> "excited"
        listOf("happy", "khush", "great", "shukriya", "thanks", "mehrbani").any(words::contains) -> "happy"
        listOf("worried", "pareshan", "tension", "afraid", "mushkil").any(words::contains) -> "concerned"
        listOf("sad", "dukh", "upset", "lonely", "udaas").any(words::contains) -> "sad"
        listOf("angry", "gussa", "frustrated", "naraz").any(words::contains) -> "angry"
        listOf("tired", "thak", "neend", "sleepy").any(words::contains) -> "tired"
        listOf("calm", "relax", "sukoon", "theek").any(words::contains) -> "calm"
        listOf("urgent", "jaldi", "focus", "serious").any(words::contains) -> "focused"
        else -> "neutral"
    }
}

private fun emotionToneInstruction(label: String): String = when (label) {
    "happy", "grateful" -> "Recent emotional context: the user sounded positive or appreciative. Be warm and encouraging."
    "excited" -> "Recent emotional context: the user sounded excited. Match positive energy without exaggerating."
    "concerned" -> "Recent emotional context: the user sounded worried. Be patient, reassuring, and practical."
    "sad" -> "Recent emotional context: the user sounded sad. Be gentle and empathetic; avoid jokes or pressure."
    "angry" -> "Recent emotional context: the user sounded frustrated. Stay calm, respectful, and focus on solving the problem."
    "tired" -> "Recent emotional context: the user sounded tired. Keep answers concise and easy to follow."
    "calm" -> "Recent emotional context: the user sounded calm. Keep a gentle, measured tone."
    "focused" -> "Recent emotional context: the user sounded focused or urgent. Be direct and prioritize actionable steps."
    else -> "Use a natural, neutral, respectful tone."
}

private enum class Screen { Home, Chat, More, Log, Learning, Memory, Media }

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
                val hasSavedAiKey = remember { mutableStateOf(aiKeyStore.readKey() != null) }
                val aiKeyStatus = remember {
                    mutableStateOf(
                        if (hasSavedAiKey.value) "API key is saved" else "No API key saved — paste a key below and save it"
                    )
                }
                val updateStatus = remember { mutableStateOf("") }
                val updateInfoState = remember { mutableStateOf<UpdateInfo?>(null) }
                val chatInput = remember { mutableStateOf("") }
                val chatStatus = remember { mutableStateOf("Type a message to chat with JARVIS. Cloud use is off by default.") }
                val chatMessages = remember { mutableStateListOf<AiChatMessage>() }
                val allowCloudForRequest = remember { mutableStateOf(false) }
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
                val languageTag = remember(context) { mutableStateOf(context.getSharedPreferences("jarvis_voice", 0).getString("language_tag", "en-US") ?: "en-US") }
                val deviceStatus = remember { mutableStateOf("Device controls are ready") }
                val selectedImageUri = remember { mutableStateOf<Uri?>(null) }
                val visionText = remember { mutableStateOf("") }
                val visionStatus = remember { mutableStateOf("Choose an image for on-device text recognition.") }
                val mediaPrompt = remember { mutableStateOf("") }
                val mediaType = remember { mutableStateOf("image") }
                val mediaStatus = remember { mutableStateOf("Connect local ComfyUI to enable free image and video generation.") }
                val mediaPromptId = remember { mutableStateOf("") }
                val mediaOutputs = remember { mutableStateOf("") }
                val isListeningUi = remember { mutableStateOf(false) }
                val isThinking = remember { mutableStateOf(false) }
                val recentEmotionLabel = remember { mutableStateOf("neutral") }
                val recentEmotionTurns = remember { mutableStateOf(0) }
                fun rememberEmotion(text: String) {
                    val detected = detectVoiceEmotion(text)
                    if (detected == "neutral") {
                        recentEmotionTurns.value = (recentEmotionTurns.value - 1).coerceAtLeast(0)
                        if (recentEmotionTurns.value == 0) recentEmotionLabel.value = "neutral"
                    } else {
                        recentEmotionLabel.value = detected
                        recentEmotionTurns.value = 4
                    }
                }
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
                    val key = aiKeyStore.readKey()
                    if (!key.isNullOrBlank()) {
                        val preset = DirectAiClient.presetById(aiKeyStore.readProvider())
                        val systemPrompt = "$JARVIS_SYSTEM_PROMPT ${emotionToneInstruction(recentEmotionLabel.value)}"
                        val messages = listOf(AiChatMessage("system", systemPrompt)) + history.takeLast(16)
                        return withContext(Dispatchers.IO) { DirectAiClient.chat(key, preset, messages) }
                    }
                    val privacyMode = if (allowCloudForRequest.value) "allow_cloud" else "local_only"
                    val systemPrompt = "$JARVIS_SYSTEM_PROMPT ${emotionToneInstruction(recentEmotionLabel.value)}"
                    val messages = listOf(AiChatMessage("system", systemPrompt)) + history.takeLast(19)
                    val request = AiChatRequest(privacy_mode = privacyMode, messages = messages)
                    val response = withContext(Dispatchers.IO) { apiClient.aiChat(request) }
                    return response.content
                }
                val controllerHolder = remember { arrayOfNulls<VoiceController>(1) }
                val activeVoiceJob = remember { arrayOfNulls<Job>(1) }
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
                val accessibilityBridge = remember(context) { AccessibilityControlBridge(context) }
                val accessibilityEnabled = remember(context) { mutableStateOf(accessibilityBridge.isEnabled()) }
                val deviceCapabilities = remember(context) { mutableStateOf(DeviceCapabilitiesProvider(context).read()) }
                val pendingTorch = remember { mutableStateOf<Boolean?>(null) }
                val pendingContactName = remember { mutableStateOf<String?>(null) }
                val torchPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    val requestedState = pendingTorch.value
                    pendingTorch.value = null
                    if (granted && requestedState != null) {
                        val result = PhoneCommands.setTorch(context, requestedState)
                        lastReply.value = result
                        addLog("Local action: $result")
                        controllerHolder[0]?.speak(result, recentEmotionLabel.value, languageTag.value)
                    } else if (!granted) {
                        val result = "CAMERA permission denied; torch was not changed."
                        lastReply.value = result
                        controllerHolder[0]?.speak(result, "neutral", languageTag.value)
                    }
                }
                val contactsPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    val name = pendingContactName.value
                    pendingContactName.value = null
                    val result = if (granted && !name.isNullOrBlank()) {
                        val contact = PhoneCommands.findContact(context, name)
                        if (contact == null) {
                            "Contact $name nahi mila."
                        } else {
                            try {
                                context.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(contact.second)}"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                                "Dialer khol diya hai: ${contact.first}. Call karne se pehle number check kar lo."
                            } catch (exception: Exception) {
                                "Dialer nahi khul saka: ${exception.message?.take(80) ?: "unknown error"}"
                            }
                        }
                    } else {
                        "Contacts permission denied; contact access nahi kiya."
                    }
                    lastReply.value = result
                    addLog("Local action: $result")
                    controllerHolder[0]?.speak(result, recentEmotionLabel.value, languageTag.value)
                }
                val controller = remember(context) {
                    VoiceController(
                        context = context,
                        onPartialResult = { partialTranscript.value = it },
                        onFinalResult = { text ->
                            finalTranscript.value = text
                            rememberEmotion(text)
                            status.value = "Transcript received"
                            addLog("Heard: $text")
                            activeVoiceJob[0] = coroutineScope.launch {
                                isThinking.value = true
                                val command = VoiceCommandParser.parse(text)
                                val localReply: String? = when (command) {
                                    is VoiceCommand.OpenApp -> PhoneCommands.openApp(context, command.query)
                                    is VoiceCommand.SetAlarm -> PhoneCommands.setAlarm(context, command.hour, command.minute)
                                    VoiceCommand.TorchOn -> {
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                            PhoneCommands.setTorch(context, true)
                                        } else {
                                            pendingTorch.value = true
                                            torchPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            "Torch on karne ke liye Android CAMERA permission maangi hai."
                                        }
                                    }
                                    VoiceCommand.TorchOff -> {
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                            PhoneCommands.setTorch(context, false)
                                        } else {
                                            pendingTorch.value = false
                                            torchPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            "Torch off karne ke liye CAMERA permission maangi hai."
                                        }
                                    }
                                    is VoiceCommand.Volume -> PhoneCommands.adjustVolume(context, command.mode)
                                    VoiceCommand.TellTime -> PhoneCommands.currentTimeText()
                                    VoiceCommand.TellDate -> PhoneCommands.currentDateText()
                                    VoiceCommand.TellBattery -> PhoneCommands.batteryText(context)
                                    VoiceCommand.NavigateBack -> {
                                        if (accessibilityBridge.sendNavigationCommand("back")) "Back action bhej diya."
                                        else {
                                            accessibilityBridge.openAccessibilitySettings()
                                            "Android Accessibility settings khol di hain. JARVIS Device Navigation enable karo, phir dobara bolo."
                                        }
                                    }
                                    VoiceCommand.NavigateHome -> {
                                        if (accessibilityBridge.sendNavigationCommand("home")) "Home screen khol di."
                                        else {
                                            accessibilityBridge.openAccessibilitySettings()
                                            "Android Accessibility settings khol di hain. JARVIS Device Navigation enable karo, phir dobara bolo."
                                        }
                                    }
                                    VoiceCommand.NavigateRecents -> {
                                        if (accessibilityBridge.sendNavigationCommand("recents")) "Recent apps khol diye."
                                        else {
                                            accessibilityBridge.openAccessibilitySettings()
                                            "Android Accessibility settings khol di hain. JARVIS Device Navigation enable karo, phir dobara bolo."
                                        }
                                    }
                                    VoiceCommand.ShowNotifications -> {
                                        if (accessibilityBridge.sendNavigationCommand("notifications")) "Notifications panel khol diya."
                                        else {
                                            accessibilityBridge.openAccessibilitySettings()
                                            "Android Accessibility settings khol di hain. JARVIS Device Navigation enable karo, phir dobara bolo."
                                        }
                                    }
                                    VoiceCommand.ShowQuickSettings -> {
                                        if (accessibilityBridge.sendNavigationCommand("quick_settings")) "Quick Settings khol di."
                                        else {
                                            accessibilityBridge.openAccessibilitySettings()
                                            "Android Accessibility settings khol di hain. JARVIS Device Navigation enable karo, phir dobara bolo."
                                        }
                                    }
                                    VoiceCommand.StopAll -> {
                                        controllerHolder[0]?.stopSpeaking()
                                        controllerHolder[0]?.cancelListening()
                                        "Theek hai, main ruk gaya."
                                    }
                                    is VoiceCommand.CallContact -> {
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                                            pendingContactName.value = command.name
                                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                            "Contact dhoondhne ke liye Contacts permission maangi hai."
                                        } else {
                                            val contact = PhoneCommands.findContact(context, command.name)
                                            if (contact == null) {
                                                "Contact ${command.name} nahi mila."
                                            } else {
                                                try {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(contact.second)}"))
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                    "Dialer khol diya hai: ${contact.first}. Call karne se pehle number check kar lo."
                                                } catch (exception: Exception) {
                                                    "Dialer nahi khul saka: ${exception.message?.take(80) ?: "unknown error"}"
                                                }
                                            }
                                        }
                                    }
                                    VoiceCommand.None -> null
                                }
                                val reply = localReply ?: try {
                                    fetchReply(listOf(AiChatMessage("user", text)))
                                } catch (cancelled: CancellationException) {
                                    isThinking.value = false
                                    activeVoiceJob[0] = null
                                    return@launch
                                } catch (exception: Exception) {
                                    "I heard you, but could not get a reply. Add an API key in Settings or check the backend server."
                                }
                                isThinking.value = false
                                activeVoiceJob[0] = null
                                lastReply.value = reply
                                addLog(if (localReply != null) "Local action: ${reply.take(160)}" else "JARVIS: ${reply.take(160)}")
                                controllerHolder[0]?.speak(reply.take(900), recentEmotionLabel.value, languageTag.value)
                            }
                        },
                        onError = { code ->
                            error.value = "Speech recognition error (code $code). Please try again."
                            isListeningUi.value = false
                            addLog("Speech recognition error: $code")
                        },
                        onReady = { listening ->
                            isListeningUi.value = listening
                            status.value = if (listening) "Listening…" else "Not listening"
                        },
                        initialLanguageTag = languageTag.value
                    ).also { controllerHolder[0] = it }
                }
                fun startVoice() {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        error.value = ""
                        controller.startListening(languageTag.value)
                        addLog("Started listening")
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
                // Check releases automatically when JARVIS opens, then refresh every six hours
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
                        addLog("Nayi APK download kholi: ${info.versionLabel}")
                    } catch (exception: Exception) {
                        updateStatus.value = "Could not open browser: ${exception.message?.take(100) ?: "unknown error"}"
                    }
                }
                DisposableEffect(controller, lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_STOP) {
                            activeVoiceJob[0]?.cancel()
                            activeVoiceJob[0] = null
                            isThinking.value = false
                            controller.cancelListening()
                            controller.stopSpeaking()
                            isListeningUi.value = false
                            status.value = "Voice stopped because JARVIS moved to the background"
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        activeVoiceJob[0]?.cancel()
                        activeVoiceJob[0] = null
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
                                    "JARVIS needs microphone permission only to listen after you choose Start listening. " +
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
                                    .background(Brush.radialGradient(
                                        colors = listOf(Color(0xFF142D49), Color(0xFF080F20), Color(0xFF030711))
                                    ))
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("J.A.R.V.I.S", style = MaterialTheme.typography.headlineSmall, color = Color(0xFFF5FAFF), fontWeight = FontWeight.Black)
                                        Text("PERSONAL INTELLIGENCE SYSTEM", style = MaterialTheme.typography.labelSmall, color = JarvisPalette.cyan)
                                    }
                                    TextButton(onClick = { checkForUpdate() }) { Text("SYSTEM UPDATE") }
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(26.dp),
                                    color = Color(0x55102038),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x8875DFFF)),
                                    shadowElevation = 18.dp
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("NEURAL CORE", style = MaterialTheme.typography.labelMedium, color = Color(0xFF8CEBFF), fontWeight = FontWeight.Bold)
                                        JarvisOrb(
                                            active = isListeningUi.value,
                                            thinking = isThinking.value,
                                            pulse = pulseOn.value,
                                            modifier = Modifier.size(224.dp)
                                        )
                                        Text(
                                            when {
                                                isThinking.value -> "PROCESSING REQUEST"
                                                isListeningUi.value -> "VOICE CHANNEL ACTIVE"
                                                else -> "SYSTEM ONLINE · STANDBY"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color(0xFFEAFBFF),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            if (hasSavedAiKey.value) "AI LINK · ${DirectAiClient.presetById(selectedProviderId.value).displayName}"
                                            else "AI LINK · CONFIGURE PROVIDER IN SETTINGS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF9CB9D0)
                                        )
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HudMetric("VOICE", if (isListeningUi.value) "LISTENING" else "IDLE", Modifier.weight(1f))
                                    HudMetric("BRAIN", if (isThinking.value) "ACTIVE" else "READY", Modifier.weight(1f))
                                    HudMetric("MODE", if (allowCloudForRequest.value) "HYBRID" else "LOCAL", Modifier.weight(1f))
                                }
                                if (error.value.isNotBlank()) {
                                    Text(error.value, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                                if (partialTranscript.value.isNotBlank()) {
                                    HudMessage("INCOMING AUDIO", partialTranscript.value)
                                } else if (finalTranscript.value.isNotBlank()) {
                                    HudMessage("YOU", finalTranscript.value)
                                }
                                if (lastReply.value.isNotBlank()) HudMessage("JARVIS", lastReply.value)
                                Surface(
                                    onClick = {
                                        when {
                                            isThinking.value -> {
                                                activeVoiceJob[0]?.cancel()
                                                activeVoiceJob[0] = null
                                                controller.stopSpeaking()
                                                isThinking.value = false
                                                addLog("Stopped current JARVIS response")
                                            }
                                            isListeningUi.value -> {
                                                controller.stopListening()
                                                addLog("Stopped listening")
                                            }
                                            else -> startVoice()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(66.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isListeningUi.value || isThinking.value) Color(0xFF164A65) else Color(0xFF123047),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, JarvisPalette.cyan),
                                    shadowElevation = 12.dp
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                        Text(if (isListeningUi.value || isThinking.value) "DISENGAGE" else "ACTIVATE JARVIS", color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(if (isListeningUi.value) "Tap to stop listening" else "Tap to speak · English / Urdu", color = Color(0xFFB8D7E8), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Text("COMMAND DECK", color = JarvisPalette.cyan, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { screen.value = Screen.Chat }, modifier = Modifier.weight(1f)) { Text("AI CHAT") }
                                    Button(onClick = { screen.value = Screen.More }, modifier = Modifier.weight(1f)) { Text("DEVICE / SETUP") }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { screen.value = Screen.Media }, modifier = Modifier.weight(1f)) { Text("MEDIA LAB") }
                                    Button(onClick = { screen.value = Screen.Learning }, modifier = Modifier.weight(1f)) { Text("LEARNING") }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { screen.value = Screen.Memory }, modifier = Modifier.weight(1f)) { Text("MEMORY") }
                                    Button(onClick = { screen.value = Screen.Log }, modifier = Modifier.weight(1f)) { Text("ACTIVITY LOG") }
                                }
                                if (updateInfoState.value?.updateAvailable == true) {
                                    Button(onClick = { openUpdateDownload() }, modifier = Modifier.fillMaxWidth()) { Text("INSTALL UPDATE · ${updateInfoState.value?.versionLabel}") }
                                }
                                if (updateStatus.value.isNotBlank()) {
                                    Text(updateStatus.value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Screen.Media -> {
                            Column(
                                modifier = Modifier.fillMaxSize()
                                    .background(Brush.linearGradient(listOf(Color(0xFF07101F), Color(0xFF111A31), Color(0xFF090D1A))))
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Back to Home") }
                                    Text("Image & Video Studio", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                }
                                GlassPanel {
                                    Text("Free, local generation", style = MaterialTheme.typography.titleMedium)
                                    Text("JARVIS sends your prompt to your own ComfyUI server. No paid generation API is required. You must install ComfyUI, a compatible model, and configure an API-format workflow on the backend PC.")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { mediaType.value = "image" }, enabled = mediaType.value != "image") { Text("Image") }
                                        Button(onClick = { mediaType.value = "video" }, enabled = mediaType.value != "video") { Text("Video") }
                                    }
                                    OutlinedTextField(
                                        value = mediaPrompt.value,
                                        onValueChange = { mediaPrompt.value = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text(if (mediaType.value == "image") "Describe the image" else "Describe the video") },
                                        placeholder = { Text("Write a detailed creative prompt…") },
                                        minLines = 3,
                                        maxLines = 6
                                    )
                                    Button(
                                        enabled = mediaPrompt.value.isNotBlank(),
                                        onClick = {
                                            mediaStatus.value = "Submitting prompt to local ComfyUI…"
                                            mediaOutputs.value = ""
                                            coroutineScope.launch {
                                                try {
                                                    val result = withContext(Dispatchers.IO) {
                                                        apiClient.generateMedia(MediaGenerationRequest(mediaType.value, mediaPrompt.value.trim()))
                                                    }
                                                    mediaPromptId.value = result.prompt_id
                                                    mediaStatus.value = "Queued on local ComfyUI · ${result.prompt_id}"
                                                    addLog("Local ${mediaType.value} generation queued")
                                                } catch (exception: Exception) {
                                                    mediaStatus.value = "Generation unavailable: ${exception.message?.take(180) ?: "check local ComfyUI setup"}"
                                                }
                                            }
                                        }
                                    ) { Text("Generate ${mediaType.value}") }
                                    Button(
                                        enabled = mediaPromptId.value.isNotBlank(),
                                        onClick = {
                                            mediaStatus.value = "Checking generation status…"
                                            coroutineScope.launch {
                                                try {
                                                    val result = withContext(Dispatchers.IO) {
                                                        apiClient.mediaGenerationStatus(mediaPromptId.value)
                                                    }
                                                    mediaStatus.value = "Generation status: ${result.status}"
                                                    mediaOutputs.value = result.outputs.joinToString("\n") { it.filename }
                                                        .ifBlank { "No output files reported yet." }
                                                } catch (exception: Exception) {
                                                    mediaStatus.value = "Status check failed: ${exception.message?.take(160) ?: "network error"}"
                                                }
                                            }
                                        }
                                    ) { Text("Check generation status") }
                                    Text(mediaStatus.value)
                                    if (mediaOutputs.value.isNotBlank()) {
                                        Text("Output files:")
                                        Text(mediaOutputs.value)
                                    }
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
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Back to Home") }
                                    Text("Chat", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                }
                                GlassPanel {
                                    Text("JARVIS AI", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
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
                                            onCheckedChange = { allowCloudForRequest.value = it }
                                        )
                                    }
                                    OutlinedTextField(
                                        value = chatInput.value,
                                        onValueChange = { chatInput.value = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Message JARVIS") },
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
                                                rememberEmotion(prompt)
                                                chatMessages.add(AiChatMessage(role = "user", content = prompt))
                                                chatInput.value = ""
                                                isSendingChat.value = true
                                                chatStatus.value = "JARVIS is thinking…"
                                                addLog("Chat bheja: ${prompt.take(80)}")
                                                coroutineScope.launch {
                                                    try {
                                                        val reply = fetchReply(chatMessages.toList())
                                                        chatMessages.add(AiChatMessage(role = "assistant", content = reply))
                                                        chatStatus.value = "Reply received"
                                                        addLog("Chat reply: ${reply.take(120)}")
                                                    } catch (exception: Exception) {
                                                        chatStatus.value = "Could not get a reply: ${exception.message?.take(160) ?: "check your network"}"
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
                                                    if (message.role == "user") "YOU" else "JARVIS",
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
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Back to Home") }
                                    Text("Settings", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                }
                                GlassPanel {
                                    Text("AI provider and API key", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Add a provider API key to let JARVIS reply directly without your PC. The key is encrypted on this phone and is never stored in GitHub.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    DirectAiClient.presets.forEach { preset ->
                                        val selected = selectedProviderId.value == preset.id
                                        Button(
                                            onClick = {
                                                selectedProviderId.value = preset.id
                                                aiKeyStore.saveProvider(preset.id)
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
                                                aiKeyStore.saveKey(aiKeyInput.value.trim())
                                                aiKeyInput.value = ""
                                                hasSavedAiKey.value = true
                                                aiKeyStatus.value = "API key saved (${DirectAiClient.presetById(selectedProviderId.value).displayName})"
                                                addLog("API key save ki: ${selectedProviderId.value}")
                                            } catch (exception: Exception) {
                                                aiKeyStatus.value = "Could not save key: ${exception.message ?: "Unknown error"}"
                                            }
                                        }
                                    ) { Text("Save API key") }
                                    Button(
                                        enabled = hasSavedAiKey.value,
                                        onClick = {
                                            aiKeyStore.clearKey()
                                            hasSavedAiKey.value = false
                                            aiKeyStatus.value = "API key cleared"
                                            addLog("API key hata di")
                                        }
                                    ) { Text("Clear API key") }
                                    Text(if (hasSavedAiKey.value) "Key status: saved" else "Key status: not saved")
                                    Text(aiKeyStatus.value)
                                }
                                GlassPanel {
                                    Text("Backend connection", style = MaterialTheme.typography.titleMedium)
                                    Text("Configure an HTTPS backend. HTTP is allowed only for localhost or 127.0.0.1; use HTTPS for a backend running on another device or computer.")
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
                                                addLog("Backend URL save kiya")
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
                                    Text("Images are selected through Android Photo Picker and processed on this device. JARVIS does not upload the image.")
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
                                                        addLog("OCR chalaya")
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
                                    Button(onClick = {
                                        context.startActivity(Intent(context, DeviceControlActivity::class.java))
                                        addLog("Device console opened")
                                    }, modifier = Modifier.fillMaxWidth()) {
                                        Text("OPEN FULL DEVICE CONSOLE")
                                    }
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
                                        deviceStatus.value = if (deviceController.openAppSettings()) "Opened JARVIS app settings" else "Could not open JARVIS app settings"
                                    }, enabled = deviceController.canOpenAppSettings()) { Text("Open JARVIS app settings") }
                                    Button(onClick = {
                                        deviceStatus.value = if (deviceController.openSoundSettings()) "Opened sound settings" else "Could not open sound settings"
                                    }, enabled = deviceController.canOpenSoundSettings()) { Text("Open sound settings") }
                                    Button(onClick = {
                                        deviceStatus.value = if (deviceController.openNotificationSettings()) "Opened JARVIS notification settings" else "Could not open notification settings"
                                    }, enabled = deviceController.canOpenNotificationSettings()) { Text("Open notification settings") }
                                }
                                GlassPanel {
                                    Text("Deep device navigation", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Optional Android Accessibility access. Enable it manually in system settings; JARVIS only sends the navigation action you tap and does not read screen contents.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        if (accessibilityEnabled.value) "ACCESSIBILITY LINK · ENABLED" else "ACCESSIBILITY LINK · DISABLED",
                                        color = if (accessibilityEnabled.value) JarvisPalette.cyan else JarvisPalette.warning,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            accessibilityBridge.openAccessibilitySettings()
                                            deviceStatus.value = "Android Accessibility settings opened. Enable JARVIS Device Navigation there, then return and refresh."
                                        }, modifier = Modifier.weight(1f)) { Text("Enable access") }
                                        Button(onClick = {
                                            accessibilityEnabled.value = accessibilityBridge.isEnabled()
                                            deviceStatus.value = if (accessibilityEnabled.value) "Accessibility navigation is enabled" else "Accessibility navigation is still disabled"
                                        }, modifier = Modifier.weight(1f)) { Text("Refresh") }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            deviceStatus.value = if (accessibilityBridge.sendNavigationCommand("back")) "Back action sent" else "Enable JARVIS Accessibility first"
                                        }, enabled = accessibilityEnabled.value, modifier = Modifier.weight(1f)) { Text("BACK") }
                                        Button(onClick = {
                                            deviceStatus.value = if (accessibilityBridge.sendNavigationCommand("home")) "Home action sent" else "Enable JARVIS Accessibility first"
                                        }, enabled = accessibilityEnabled.value, modifier = Modifier.weight(1f)) { Text("HOME") }
                                        Button(onClick = {
                                            deviceStatus.value = if (accessibilityBridge.sendNavigationCommand("recents")) "Recents action sent" else "Enable JARVIS Accessibility first"
                                        }, enabled = accessibilityEnabled.value, modifier = Modifier.weight(1f)) { Text("RECENTS") }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            deviceStatus.value = if (accessibilityBridge.sendNavigationCommand("notifications")) "Notification shade opened" else "Enable JARVIS Accessibility first"
                                        }, enabled = accessibilityEnabled.value, modifier = Modifier.weight(1f)) { Text("NOTIFICATIONS") }
                                        Button(onClick = {
                                            deviceStatus.value = if (accessibilityBridge.sendNavigationCommand("quick_settings")) "Quick Settings opened" else "Enable JARVIS Accessibility first"
                                        }, enabled = accessibilityEnabled.value, modifier = Modifier.weight(1f)) { Text("QUICK SETTINGS") }
                                    }
                                }
                                GlassPanel {
                                    Text("Speech language · English and Urdu")
                                    Text("Choose the recognition and speaking voice. Replies follow the language and script you use.")
                                    Button(onClick = {
                                        languageTag.value = "en-US"
                                        context.getSharedPreferences("jarvis_voice", 0).edit().putString("language_tag", "en-US").apply()
                                        status.value = if (controller.setSpeechLanguage("en-US")) "English voice selected · ${controller.installedVoiceSummary("en-US")}" else "English TTS voice is not installed"
                                    }) { Text("English (US)") }
                                    Button(onClick = {
                                        languageTag.value = "ur-PK"
                                        context.getSharedPreferences("jarvis_voice", 0).edit().putString("language_tag", "ur-PK").apply()
                                        status.value = if (controller.setSpeechLanguage("ur-PK")) "Urdu voice selected · ${controller.installedVoiceSummary("ur-PK")}" else "Urdu TTS voice is not installed. Install Urdu voice data in Android Text-to-Speech settings."
                                    }) { Text("Urdu (Pakistan)") }
                                    Text("Installed voice: ${controller.installedVoiceSummary(languageTag.value)}")
                                    Text("Expressive speech is enabled. JARVIS gently adjusts pitch and pace for happy, excited, calm, concerned, sad, tired, and focused replies.")
                                    Text("Short-term emotion context: ${recentEmotionLabel.value} · retained for up to four neutral turns.")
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
                                    Text("Microphone privacy: JARVIS requests microphone access only when you tap Start listening. You can deny or revoke this permission in Android settings. Speech may be processed by your selected Android recognition service according to its privacy policy.")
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
                                    Button(onClick = { controller.speak("Hello. I am JARVIS.") }) {
                                        Text("Test voice response")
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
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Back to Home") }
                                    Text("Action Log", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                }
                                GlassPanel {
                                    Text("JARVIS activity is listed here and stored only on this phone.")
                                    Button(onClick = {
                                        actionLogStore.clear()
                                        logEntries.clear()
                                        addLog("Log cleared")
                                    }) { Text("Clear log") }
                                    Spacer(Modifier.height(8.dp))
                                    if (logEntries.isEmpty()) {
                                        Text("No activity yet. Start JARVIS from Home to see activity here.")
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
private fun HudMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0x6613263B),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x6675DFFF))
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Color(0xFF83DFFF), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(value, color = Color(0xFFE8F8FF), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun HudMessage(label: String, message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color(0x6613263B),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x5575DFFF))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = Color(0xFF83DFFF), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(message, color = Color(0xFFE8F8FF), style = MaterialTheme.typography.bodyMedium, maxLines = 5, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun JarvisOrb(active: Boolean, thinking: Boolean, pulse: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier,
        factory = { HolographicCoreView(context).apply { setMode(active, thinking, pulse) } },
        update = { it.setMode(active, thinking, pulse) }
    )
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
