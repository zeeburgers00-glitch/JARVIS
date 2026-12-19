package ai.jarvis

import ai.jarvis.ui.theme.JarvisPalette
import ai.jarvis.ui.theme.JarvisDimensions

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.PasswordVisualTransformation
import ai.jarvis.data.local.ApiTokenStore
import ai.jarvis.data.local.ApiEndpointStore
import ai.jarvis.data.local.DeviceIdentityStore
import ai.jarvis.data.remote.JarvisApi
import ai.jarvis.data.remote.DeviceRegistrationRequest
import ai.jarvis.data.remote.AiChatMessage
import ai.jarvis.data.remote.AiChatRequest
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import ai.jarvis.device.DeviceActionController
import ai.jarvis.device.DeviceCapabilitiesProvider
import ai.jarvis.voice.VoiceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = JarvisPalette.cyan, onPrimary = JarvisPalette.cyanInk, secondary = JarvisPalette.violet, onSecondary = JarvisPalette.violetInk, background = JarvisPalette.background, onBackground = JarvisPalette.foreground, surface = JarvisPalette.surface, onSurface = JarvisPalette.foreground, surfaceVariant = JarvisPalette.surfaceVariant, onSurfaceVariant = JarvisPalette.mutedForeground, error = JarvisPalette.error)) {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val apiTokenStore = remember(context) { ApiTokenStore(context) }
                val apiEndpointStore = remember(context) { ApiEndpointStore(context) }
                val deviceIdentityStore = remember(context) { DeviceIdentityStore(context) }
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
                val chatInput = remember { mutableStateOf("") }
                val chatStatus = remember { mutableStateOf("Ask JARVIS anything. Cloud use is off by default.") }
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
                val languageTag = remember { mutableStateOf("en-US") }
                val languageName = remember { mutableStateOf("English (US)") }
                val deviceStatus = remember { mutableStateOf("Device controls are ready") }
                val selectedImageUri = remember { mutableStateOf<Uri?>(null) }
                val visionText = remember { mutableStateOf("") }
                val visionStatus = remember { mutableStateOf("Choose an image for on-device text recognition.") }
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
                        onFinalResult = {
                            finalTranscript.value = it
                            status.value = "Transcript received"
                        },
                        onError = { error.value = "Speech recognition error: $it" },
                        onReady = { listening -> status.value = if (listening) "Listening…" else "Not listening" }
                    )
                }
                DisposableEffect(controller, lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_STOP) {
                            controller.cancelListening()
                            controller.stopSpeaking()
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
                    } else {
                        status.value = "Microphone permission denied"
                    }
                }

                Surface(modifier = Modifier.fillMaxSize(), color = JarvisPalette.background) {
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
                    Column(
                        modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF07101F), Color(0xFF111A31), Color(0xFF090D1A)))).windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top
                    ) {
                        GlassPanel {
                        Text("JARVIS", style = MaterialTheme.typography.headlineLarge, color = Color(0xFFF5FAFF))
                        Text("PERSONAL AI · LOCAL FIRST", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8CEBFF))
                        Spacer(Modifier.height(8.dp))
                        Text("Voice Intelligence", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(20.dp))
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
                                    Text("Off = local-only privacy mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                        val requestPrivacyMode = if (allowCloudForRequest.value) "allow_cloud" else "local_only"
                                        chatStatus.value = if (requestPrivacyMode == "allow_cloud") {
                                            "Sending with explicit cloud permission…"
                                        } else {
                                            "Requesting local-only model…"
                                        }
                                        coroutineScope.launch {
                                            try {
                                                val request = AiChatRequest(
                                                    privacy_mode = requestPrivacyMode,
                                                    messages = chatMessages.takeLast(20)
                                                )
                                                val response = withContext(Dispatchers.IO) { apiClient.aiChat(request) }
                                                chatMessages.add(AiChatMessage(role = "assistant", content = response.content))
                                                chatStatus.value = "Answered by ${response.provider} · ${response.model_id}"
                                            } catch (exception: Exception) {
                                                chatStatus.value = "Chat failed: ${exception.message ?: "Check backend, model availability, and privacy mode"}"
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
                                    border = BorderStroke(1.dp, Color(0x337ED7F4))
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
                                } catch (exception: Exception) {
                                    deviceRegistrationStatus.value =
                                        "Registration failed: ${exception.message ?: "Check backend URL and owner token"}"
                                }
                            }
                        }) { Text("Register this device") }
                        Text(deviceRegistrationStatus.value)
                        Spacer(Modifier.height(12.dp))
                        Spacer(Modifier.height(16.dp))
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
                        Spacer(Modifier.height(16.dp))
                        Spacer(Modifier.height(12.dp))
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
                        }, enabled = deviceController.canOpenDisplaySettings()) { Text("Open display settings") }
                        Button(onClick = {
                            deviceStatus.value = if (deviceController.openAppSettings()) "Opened JARVIS app settings" else "Could not open JARVIS app settings"
                        }, enabled = deviceController.canOpenAppSettings()) { Text("Open JARVIS app settings") }
                        Button(onClick = {
                            deviceStatus.value = if (deviceController.openSoundSettings()) "Opened sound settings" else "Could not open sound settings"
                        }, enabled = deviceController.canOpenSoundSettings()) { Text("Open sound settings") }
                        Button(onClick = {
                            deviceStatus.value = if (deviceController.openNotificationSettings()) "Opened JARVIS notification settings" else "Could not open notification settings"
                        }, enabled = deviceController.canOpenNotificationSettings()) { Text("Open notification settings") }
                        Spacer(Modifier.height(16.dp))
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
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    error.value = ""
                                    controller.startListening(languageTag.value)
                                } else {
                                    showMicrophoneRationale.value = true
                                }
                            }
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
            }

        }
    }
}

@androidx.compose.runtime.Composable
private fun Button(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @androidx.compose.runtime.Composable RowScope.() -> Unit
) {
    MaterialButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(JarvisDimensions.buttonRadius),
        border = BorderStroke(1.dp, JarvisPalette.cyan.copy(alpha = 0.47f)),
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

@androidx.compose.runtime.Composable
private fun GlassPanel(content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            .border(BorderStroke(1.dp, JarvisPalette.glassBorder), RoundedCornerShape(JarvisDimensions.panelRadius)),
        shape = RoundedCornerShape(JarvisDimensions.panelRadius),
        color = JarvisPalette.surface,
        shadowElevation = JarvisDimensions.panelElevation,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.background(Brush.linearGradient(listOf(JarvisPalette.glassTop, JarvisPalette.glassMiddle, JarvisPalette.glassBottom))).padding(JarvisDimensions.panelPadding),
            verticalArrangement = Arrangement.spacedBy(JarvisDimensions.panelVerticalSpacing)
        ) { content() }
    }
}
