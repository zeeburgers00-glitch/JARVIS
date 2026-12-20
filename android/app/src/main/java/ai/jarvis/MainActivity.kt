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
import androidx.compose.material3.Slider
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
import ai.jarvis.data.remote.UpdateChecker
import ai.jarvis.data.remote.UpdateInfo
import ai.jarvis.device.DeviceActionController
import ai.jarvis.device.DeviceCapabilitiesProvider
import ai.jarvis.voice.VoiceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val JARVIS_SYSTEM_PROMPT =
    "You are JARVIS, a friendly voice assistant living on the user's own Android phone. " +
        "Reply in the same language the user used (Urdu, Roman Urdu, Punjabi-accented Urdu, or English). " +
        "Keep replies short, warm and easy to speak aloud: one to three sentences. " +
        "If the user asks you to control the phone, tell them simply what you understood."

private enum class Screen { Home, Chat, More, Log, Learning, Memory }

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
                        if (hasSavedAiKey.value) "API key lagi hui hai" else "API key nahi lagi — neeche key paste karke Save karo"
                    )
                }
                val updateStatus = remember { mutableStateOf("") }
                val updateInfoState = remember { mutableStateOf<UpdateInfo?>(null) }
                val chatInput = remember { mutableStateOf("") }
                val chatStatus = remember { mutableStateOf("Yahan likh kar JARVIS se baat karo. Cloud use default band hai.") }
                val chatMessages = remember { mutableStateListOf<AiChatMessage>() }
                val allowCloudForRequest = remember { mutableStateOf(false) }
                val isSendingChat = remember { mutableStateOf(false) }
                val apiClient = remember(apiBaseUrl.value, apiTokenStore) {
                    JarvisApi.create(apiBaseUrl.value, apiTokenStore)
                }
                val coroutineScope = rememberCoroutineScope()
                val assistantVoiceGender = remember { mutableStateOf("female") }
                val assistantVoiceId = remember { mutableStateOf("default") }
                val availableVoiceIds = remember { mutableStateListOf<String>() }
                val assistantEmotionStyle = remember { mutableStateOf("natural") }
                val assistantResponseWarmth = remember { mutableStateOf(70f) }
                val assistantNaturalEmotion = remember { mutableStateOf(true) }
                val assistantSettingsStatus = remember { mutableStateOf("Assistant style settings nahi load huin") }
                val isSavingAssistantSettings = remember { mutableStateOf(false) }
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
                    val key = aiKeyStore.readKey()
                    if (!key.isNullOrBlank()) {
                        val preset = DirectAiClient.presetById(aiKeyStore.readProvider())
                        val messages = listOf(AiChatMessage("system", JARVIS_SYSTEM_PROMPT)) + history.takeLast(16)
                        return withContext(Dispatchers.IO) { DirectAiClient.chat(key, preset, messages) }
                    }
                    val privacyMode = if (allowCloudForRequest.value) "allow_cloud" else "local_only"
                    val request = AiChatRequest(privacy_mode = privacyMode, messages = history.takeLast(20))
                    val response = withContext(Dispatchers.IO) { apiClient.aiChat(request) }
                    return response.content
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
                val controller = remember(context) {
                    VoiceController(
                        context = context,
                        onPartialResult = { partialTranscript.value = it },
                        onFinalResult = { text ->
                            finalTranscript.value = text
                            status.value = "Transcript received"
                            addLog("Suna: $text")
                            coroutineScope.launch {
                                isThinking.value = true
                                val reply = try {
                                    fetchReply(listOf(AiChatMessage("user", text)))
                                } catch (exception: Exception) {
                                    "Maine sun liya, lekin jawab nahi mila. Pehle Settings me API key lagao ya backend server check karo."
                                }
                                isThinking.value = false
                                lastReply.value = reply
                                addLog("JARVIS: ${reply.take(160)}")
                                controllerHolder[0]?.speak(reply.take(900))
                            }
                        },
                        onError = { code ->
                            error.value = "Sunne me masla (code $code) — dobara try karo"
                            isListeningUi.value = false
                            addLog("Sunne me error: $code")
                        },
                        onReady = { listening ->
                            isListeningUi.value = listening
                            status.value = if (listening) "Listening…" else "Not listening"
                        },
                        onTtsReady = { voices ->
                            availableVoiceIds.clear()
                            availableVoiceIds.addAll(voices)
                        }
                    ).also { controllerHolder[0] = it }
                }
                LaunchedEffect(screen.value, apiClient) {
                    if (screen.value == Screen.More) {
                        assistantSettingsStatus.value = "Assistant settings load ho rahi hain…"
                        try {
                            val saved = withContext(Dispatchers.IO) { apiClient.getAssistantPersona() }
                            assistantVoiceGender.value = saved.voice_gender
                            assistantVoiceId.value = saved.voice_id
                            assistantEmotionStyle.value = saved.emotion_style
                            assistantResponseWarmth.value = saved.response_warmth.toFloat()
                            assistantNaturalEmotion.value = saved.use_natural_emotion
                            val voiceApplied = if (saved.voice_id != "default") controller.setVoiceId(saved.voice_id) else controller.setVoiceGender(saved.voice_gender)
                            assistantSettingsStatus.value = if (voiceApplied) {
                                "Assistant settings backend se load ho gayi hain"
                            } else {
                                "Settings load ho gayi; installed TTS engine mein ${saved.voice_gender} voice nahi mili, system default use hoga"
                            }
                        } catch (exception: Exception) {
                            assistantSettingsStatus.value = "Settings load nahi huin: ${exception.message?.take(120) ?: "backend check karo"}"
                        }
                    }
                }
                fun startVoice() {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        error.value = ""
                        controller.startListening(languageTag.value)
                        addLog("Sunna shuru kiya")
                    } else {
                        showMicrophoneRationale.value = true
                    }
                }
                fun checkForUpdate() {
                    updateStatus.value = "Update check ho raha hai…"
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
                        updateStatus.value = "Browser nahi khula: ${exception.message?.take(100) ?: "unknown error"}"
                    }
                }
                DisposableEffect(controller, lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_STOP) {
                            controller.cancelListening()
                            controller.stopSpeaking()
                            isListeningUi.value = false
                            status.value = "Voice stopped because JARVIS moved to the background"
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
                        addLog("Mic permission mili, sunna shuru")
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
                                    .background(Brush.linearGradient(listOf(Color(0xFF07101F), Color(0xFF111A31), Color(0xFF090D1A))))
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .padding(horizontal = 20.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("JARVIS", style = MaterialTheme.typography.headlineSmall, color = Color(0xFFF5FAFF), fontWeight = FontWeight.Bold)
                                    TextButton(onClick = { checkForUpdate() }) { Text("Update check") }
                                }
                                Text("PERSONAL AI · ON DABAO AUR BOLO", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8CEBFF))
                                Spacer(Modifier.height(18.dp))
                                JarvisOrb(
                                    active = isListeningUi.value,
                                    thinking = isThinking.value,
                                    pulse = pulseOn.value,
                                    modifier = Modifier.size(190.dp)
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    when {
                                        isThinking.value -> "Soch raha hoon…"
                                        isListeningUi.value -> "Sun raha hoon… bolo"
                                        else -> "Ready hoon — ON dabao aur bolo"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFF5FAFF)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (hasSavedAiKey.value) {
                                        "API lagi hui hai (${DirectAiClient.presetById(selectedProviderId.value).displayName})"
                                    } else {
                                        "API key nahi lagi — Settings me free key lagao, warna jawab server se aayega"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                                        Text("Aap: ${finalTranscript.value}", modifier = Modifier.padding(12.dp), maxLines = 4, overflow = TextOverflow.Ellipsis)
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
                                        Text("JARVIS: ${lastReply.value}", modifier = Modifier.padding(12.dp), maxLines = 7, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Surface(
                                    onClick = {
                                        when {
                                            isThinking.value -> controller.stopSpeaking()
                                            isListeningUi.value -> {
                                                controller.stopListening()
                                                addLog("Sunna band kiya")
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
                                            if (isListeningUi.value) "band karo" else if (isThinking.value) "rok do" else "baat karo",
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
                                    Button(onClick = { screen.value = Screen.Chat }, modifier = Modifier.weight(1f)) { Text("Chat") }
                                    Button(onClick = { screen.value = Screen.More }, modifier = Modifier.weight(1f)) { Text("Settings") }
                                    Button(onClick = { screen.value = Screen.Log }, modifier = Modifier.weight(1f)) { Text("Log") }
                                    Button(onClick = { screen.value = Screen.Learning }, modifier = Modifier.weight(1f)) { Text("Learn") }
                                }
                                Button(onClick = { screen.value = Screen.Memory }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Private Memory")
                                }
                                if (updateInfoState.value?.updateAvailable == true) {
                                    Spacer(Modifier.height(10.dp))
                                    Button(onClick = { openUpdateDownload() }) { Text("Nayi APK download karo (${updateInfoState.value?.versionLabel})") }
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
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Wapas Home") }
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
                                                chatMessages.add(AiChatMessage(role = "user", content = prompt))
                                                chatInput.value = ""
                                                isSendingChat.value = true
                                                chatStatus.value = "JARVIS soch raha hai…"
                                                addLog("Chat bheja: ${prompt.take(80)}")
                                                coroutineScope.launch {
                                                    try {
                                                        val reply = fetchReply(chatMessages.toList())
                                                        chatMessages.add(AiChatMessage(role = "assistant", content = reply))
                                                        chatStatus.value = "Jawab aa gaya"
                                                        addLog("Chat jawab: ${reply.take(120)}")
                                                    } catch (exception: Exception) {
                                                        chatStatus.value = "Jawab nahi mila: ${exception.message?.take(160) ?: "network check karo"}"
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
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Wapas Home") }
                                    Text("Settings & More", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                }
                                GlassPanel {
                                    Text("JARVIS voice & personality", style = MaterialTheme.typography.titleMedium)
                                    Text("Voice gender installed Android speech engine ki available voices se select hota hai. Emotion style AI ke jawab ka tone badalta hai.")
                                    Text("Installed device voices")
                                    Button(
                                        onClick = { assistantVoiceId.value = "default" },
                                        enabled = assistantVoiceId.value != "default",
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("System default / use gender preference") }
                                    if (availableVoiceIds.isEmpty()) {
                                        Text("TTS voices load ho rahi hain ya installed engine ne voice list expose nahi ki. Default voice available rahegi.")
                                    } else {
                                        availableVoiceIds.take(12).forEach { voiceId ->
                                            Button(
                                                onClick = { assistantVoiceId.value = voiceId },
                                                enabled = assistantVoiceId.value != voiceId,
                                                modifier = Modifier.fillMaxWidth()
                                            ) { Text(voiceId) }
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            if (assistantVoiceId.value != "default") controller.setVoiceId(assistantVoiceId.value)
                                            else controller.setVoiceGender(assistantVoiceGender.value)
                                            controller.previewVoice()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Preview selected voice") }
                                    Text("Voice gender preference")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("male", "female", "neutral").forEach { gender ->
                                            Button(
                                                onClick = {
                                                    assistantVoiceGender.value = gender
                                                    assistantVoiceId.value = "default"
                                                    controller.setVoiceGender(gender)
                                                },
                                                enabled = assistantVoiceGender.value != gender,
                                                modifier = Modifier.weight(1f)
                                            ) { Text(gender.replaceFirstChar { it.uppercase() }) }
                                        }
                                    }
                                    Text("Emotional style")
                                    listOf("natural", "friendly", "empathetic", "calm", "confident", "playful", "professional").forEach { style ->
                                        Button(
                                            onClick = { assistantEmotionStyle.value = style },
                                            enabled = assistantEmotionStyle.value != style,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text(style.replaceFirstChar { it.uppercase() }) }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Natural emotional expression", modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = assistantNaturalEmotion.value,
                                            onCheckedChange = { assistantNaturalEmotion.value = it }
                                        )
                                    }
                                    Text("Response warmth: ${assistantResponseWarmth.value.toInt()}/100")
                                    Slider(
                                        value = assistantResponseWarmth.value,
                                        onValueChange = { assistantResponseWarmth.value = it },
                                        valueRange = 0f..100f
                                    )
                                    Button(
                                        enabled = !isSavingAssistantSettings.value,
                                        onClick = {
                                            isSavingAssistantSettings.value = true
                                            assistantSettingsStatus.value = "Settings save ho rahi hain…"
                                            coroutineScope.launch {
                                                try {
                                                    val saved = withContext(Dispatchers.IO) {
                                                        apiClient.updateAssistantPersona(
                                                            ai.jarvis.data.remote.AssistantPersonaRequest(
                                                                voice_gender = assistantVoiceGender.value,
                                                                voice_id = assistantVoiceId.value,
                                                                emotion_style = assistantEmotionStyle.value,
                                                                response_warmth = assistantResponseWarmth.value.toInt(),
                                                                use_natural_emotion = assistantNaturalEmotion.value
                                                            )
                                                        )
                                                    }
                                                    val voiceApplied = if (saved.voice_id != "default") controller.setVoiceId(saved.voice_id) else controller.setVoiceGender(saved.voice_gender)
                                                    assistantSettingsStatus.value = if (voiceApplied) {
                                                        "Assistant voice aur personality settings save ho gayi hain"
                                                    } else {
                                                        "Settings save ho gayi; is TTS engine mein selected gender ki voice nahi mili, system default use hoga"
                                                    }
                                                    addLog("Assistant voice/personality settings save ki")
                                                } catch (exception: Exception) {
                                                    assistantSettingsStatus.value = "Save fail: ${exception.message?.take(140) ?: "backend check karo"}"
                                                } finally {
                                                    isSavingAssistantSettings.value = false
                                                }
                                            }
                                        }
                                    ) { Text(if (isSavingAssistantSettings.value) "Saving…" else "Save assistant settings") }
                                    Text(assistantSettingsStatus.value, style = MaterialTheme.typography.bodySmall)
                                }
                                GlassPanel {
                                    Text("AI API — jawab ke liye (free Groq key)", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Apni free API key yahan lagao to JARVIS bina PC ke seedha jawab dega. Key sirf is phone me encrypted save hoti hai, code/GitHub me kabhi nahi. Groq free key: groq.com par account bana kar API Keys se lo.",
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
                                                aiKeyStatus.value = "API key save ho gayi (${DirectAiClient.presetById(selectedProviderId.value).displayName})"
                                                addLog("API key save ki: ${selectedProviderId.value}")
                                            } catch (exception: Exception) {
                                                aiKeyStatus.value = "Key save nahi hui: ${exception.message ?: "Unknown error"}"
                                            }
                                        }
                                    ) { Text("Save API key") }
                                    Button(
                                        enabled = hasSavedAiKey.value,
                                        onClick = {
                                            aiKeyStore.clearKey()
                                            hasSavedAiKey.value = false
                                            aiKeyStatus.value = "API key hata di gayi"
                                            addLog("API key hata di")
                                        }
                                    ) { Text("Clear API key") }
                                    Text(if (hasSavedAiKey.value) "Key status: lagi hui hai" else "Key status: nahi lagi")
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
                                                addLog("Device register hua")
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
                                    Text("Recognition language: ${languageName.value}")
                                    Button(onClick = {
                                        languageTag.value = "en-US"
                                        languageName.value = "English (US)"
                                        status.value = "Language set to English (US)"
                                    }) {
                                        Text("English (US)")
                                    }
                                    Button(onClick = {
                                        languageTag.value = "ur-PK"
                                        languageName.value = "Urdu (Pakistan)"
                                        status.value = "Language set to Urdu (Pakistan)"
                                    }) {
                                        Text("Urdu (Pakistan)")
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
                                    TextButton(onClick = { screen.value = Screen.Home }) { Text("< Wapas Home") }
                                    Text("Action Log", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF5FAFF))
                                }
                                GlassPanel {
                                    Text("JARVIS ne kya kiya — sab yahan likha hai (sirf is phone mein save hota hai)")
                                    Button(onClick = {
                                        actionLogStore.clear()
                                        logEntries.clear()
                                        addLog("Log saaf kiya gaya")
                                    }) { Text("Log saaf karo") }
                                    Spacer(Modifier.height(8.dp))
                                    if (logEntries.isEmpty()) {
                                        Text("Abhi koi log nahi — Home par ON dabao aur JARVIS se baat karo, sab yahan aayega.")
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
private fun JarvisOrb(active: Boolean, thinking: Boolean, pulse: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = center
        val base = size.minDimension / 2f
        val glow = if (thinking) Color(0xFFC4A7FF) else Color(0xFF38BDF8)
        val coreAlpha = when {
            thinking -> 0.95f
            active -> 0.9f
            else -> 0.55f
        }
        val ringScale = if (pulse && (active || thinking)) 1.08f else 1f
        drawCircle(color = glow, radius = base * 0.99f * ringScale, center = center, alpha = 0.14f)
        drawCircle(color = glow, radius = base * 0.86f * ringScale, center = center, alpha = 0.20f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF9BEAFF), Color(0xFF2E7FB8), Color(0xFF15324D)),
                center = center,
                radius = base * 0.72f
            ),
            radius = base * 0.72f,
            center = center,
            alpha = coreAlpha
        )
        drawCircle(
            color = Color(0xFF8CEBFF),
            radius = base * 0.72f,
            center = center,
            alpha = 0.9f,
            style = Stroke(width = 3.dp.toPx())
        )
        drawCircle(
            color = Color.White,
            radius = base * 0.18f,
            center = center.copy(x = center.x - base * 0.26f, y = center.y - base * 0.30f),
            alpha = 0.8f
        )
        drawCircle(color = Color(0xFF8CEBFF), radius = base * 0.15f, center = center, alpha = 0.95f)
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
