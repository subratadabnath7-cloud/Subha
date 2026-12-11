package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import com.example.security.BiometricAuthManager
import com.example.security.BiometricAuthPurpose
import com.example.security.BiometricCapabilityStatus
import com.example.ui.components.AddSmartDeviceDialog
import com.example.ui.components.BiometricHudLockOverlay
import com.example.ui.components.FuturisticHudOverlay
import com.example.ui.components.HudScanLineOverlay
import com.example.ui.components.HudSettingsDialog
import com.example.ui.components.MqttBrokerConfigDialog
import com.example.ui.components.SmartLockUnlockConfirmDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.ui.JarvisTab
import com.example.ui.JarvisViewModel
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisBlue
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisDarkBackground
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun JarvisMainScreen(
    viewModel: JarvisViewModel,
    onSignOut: () -> Unit
) {
    val currentTab by viewModel.currentTab.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val rmsLevel by viewModel.rmsLevel.collectAsState()
    val speechRecognitionState by viewModel.speechRecognitionState.collectAsState()
    val speechTranscript by viewModel.speechTranscript.collectAsState()
    val streamingResponse by viewModel.streamingResponse.collectAsState()
    val statusNotice by viewModel.statusNotice.collectAsState()
    val isTtsMuted by viewModel.isTtsMuted.collectAsState()
    val selectedLanguage by viewModel.selectedLanguage.collectAsState()
    val deviceStatus by viewModel.deviceStatus.collectAsState()
    val mediaPlaybackState by viewModel.mediaPlaybackState.collectAsState()
    val memories by viewModel.memories.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val isHudOverlayVisible by viewModel.isHudOverlayVisible.collectAsState()
    val isPomodoroRunning by viewModel.isPomodoroRunning.collectAsState()
    val pomodoroSeconds by viewModel.pomodoroSecondsRemaining.collectAsState()
    val selectedStock by viewModel.selectedStock.collectAsState()
    val stockWatchList by viewModel.stockWatchList.collectAsState()
    val selectedStockPriceTrend by viewModel.selectedStockPriceTrend.collectAsState()
    val marketFeedStatus by viewModel.marketFeedStatus.collectAsState()
    val isRefreshingMarket by viewModel.isRefreshingMarket.collectAsState()
    val hudPreferences by viewModel.hudPreferences.collectAsState()
    val recentVoiceCommands by viewModel.recentVoiceCommands.collectAsState()
    val stockPriceAlerts by viewModel.stockPriceAlerts.collectAsState()
    val activeHudStockAlerts by viewModel.activeHudStockAlerts.collectAsState()
    val systemStatus by viewModel.systemStatus.collectAsState()
    val lowBatteryWarning by viewModel.lowBatteryWarning.collectAsState()
    val firestoreGoals by viewModel.firestoreDailyGoals.collectAsState()
    val firestoreReminders by viewModel.firestoreReminders.collectAsState()
    val pendingContactAction by viewModel.pendingContactAction.collectAsState()
    val isFlashlightOn by viewModel.isFlashlightOn.collectAsState()
    val isBatterySaverActive by viewModel.isBatterySaverActive.collectAsState()
    val proactiveContext by viewModel.proactiveContext.collectAsState()
    val briefingWeather by viewModel.briefingWeather.collectAsState()
    val activeHudPanel by viewModel.activeHudPanel.collectAsState()
    val lastGestureFeedback by viewModel.lastGestureFeedback.collectAsState()
    val firestoreVoiceInteractions by viewModel.firestoreVoiceInteractions.collectAsState()
    val isHudLocked by viewModel.isHudLocked.collectAsState()
    val isSensitiveDataLocked by viewModel.isSensitiveDataLocked.collectAsState()
    val biometricCapability by viewModel.biometricCapability.collectAsState()
    val biometricAuthError by viewModel.biometricAuthError.collectAsState()
    val smartDevices by viewModel.smartDevices.collectAsState()
    val mqttBrokerConfig by viewModel.mqttBrokerConfig.collectAsState()
    val mqttConnectionStatus by viewModel.mqttConnectionStatus.collectAsState()
    val pendingSmartLockUnlock by viewModel.pendingSmartLockUnlock.collectAsState()
    val smartHomeNotice by viewModel.smartHomeNotice.collectAsState()

    val context = LocalContext.current
    val hostActivity = remember(context) { BiometricAuthManager.findFragmentActivity(context) }
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var inputText by remember { mutableStateOf("") }
    var showOverlaySettings by remember { mutableStateOf(false) }
    var showOverlayMqttConfigDialog by remember { mutableStateOf(false) }
    var showOverlayAddDeviceDialog by remember { mutableStateOf(false) }
    val palette = LocalHudPalette.current

    var autoPromptTriggered by remember(isHudLocked) { mutableStateOf(false) }
    LaunchedEffect(isHudLocked, biometricCapability) {
        if (isHudLocked &&
            !autoPromptTriggered &&
            biometricCapability == BiometricCapabilityStatus.AVAILABLE &&
            hostActivity != null
        ) {
            autoPromptTriggered = true
            viewModel.authenticateWithBiometric(
                activity = hostActivity,
                purpose = BiometricAuthPurpose.HUD_ACCESS
            )
        }
    }

    val systemSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val confidences = result.data?.getFloatArrayExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES)
            viewModel.onExternalSpeechRecognizerResult(matches, confidences)
        }
    }

    val launchSpeechOrFallback = {
        if (isListening) {
            viewModel.stopListening()
        } else if (viewModel.speechManager.isAvailable()) {
            viewModel.startListening()
        } else {
            try {
                systemSpeechLauncher.launch(viewModel.createVoiceCommandIntent())
            } catch (_: Exception) {
                viewModel.startListening()
            }
        }
    }

    // Audio Permission Launcher
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            launchSpeechOrFallback()
        }
    }

    // Notification Permission Launcher (Android 13+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    // Contacts Permission Launcher
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.onContactsPermissionResult(isGranted)
    }

    val requestContactsAccess = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            viewModel.onContactsPermissionResult(true)
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    val requestMicAndListen = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            launchSpeechOrFallback()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = palette.backgroundTint,
            topBar = {
                val resolvedBatteryPct = if (deviceStatus.batteryLevel != 100 && systemStatus.batteryPercentage == 100) {
                    deviceStatus.batteryLevel
                } else {
                    systemStatus.batteryPercentage
                }
                val resolvedCharging = systemStatus.isCharging || deviceStatus.isCharging
                val resolvedLowBattery = systemStatus.isLowBattery || (resolvedBatteryPct < 20 && !resolvedCharging)
                JarvisTopBar(
                    selectedLanguage = selectedLanguage,
                    isMuted = isTtsMuted,
                    isHudOverlayActive = isHudOverlayVisible,
                    modelName = deviceStatus.modelName,
                    isVivo = deviceStatus.isVivoDevice,
                    onLanguageChange = { viewModel.setLanguage(it) },
                    onToggleHudOverlay = { viewModel.toggleHudOverlay() },
                    onToggleMute = { viewModel.toggleVoiceMute() },
                    isSecurityProtectionEnabled = hudPreferences.biometricHudLockEnabled || hudPreferences.biometricSensitiveDataLockEnabled,
                    onLockSecurityVault = { viewModel.lockSecurityVault() },
                    batteryPercentage = resolvedBatteryPct,
                    isBatteryCharging = resolvedCharging,
                    chargingSource = systemStatus.chargingSource,
                    isLowBattery = resolvedLowBattery,
                    isOnline = isOnline || systemStatus.isOnline,
                    connectivityLabel = systemStatus.connectivityType.displayLabel,
                    onSignOutClick = {
                        scope.launch {
                            withContext(NonCancellable) {
                                viewModel.lockSecurityVault()
                                try {
                                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                                } catch (_: Exception) {}
                                Firebase.auth.signOut()
                                onSignOut()
                            }
                        }
                    }
                )
            },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceTint)
            ) {
                // Command Input Deck (Docked above NavigationBar)
                CommandInputDeck(
                    inputText = inputText,
                    onInputTextChange = { inputText = it },
                    isListening = isListening,
                    selectedLanguage = selectedLanguage,
                    onMicClick = requestMicAndListen,
                    onSend = {
                        if (inputText.isNotBlank()) {
                            viewModel.processUserQuery(inputText)
                            inputText = ""
                        }
                    }
                )

                // High-Tech Sci-Fi Navigation Bar
                NavigationBar(
                    containerColor = palette.backgroundTint,
                    tonalElevation = 8.dp,
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = palette.borderTint,
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    )
                ) {
                    NavigationBarItem(
                        selected = currentTab == JarvisTab.HUD,
                        onClick = { viewModel.setTab(JarvisTab.HUD) },
                        modifier = Modifier.testTag("nav_hud"),
                        icon = { Icon(Icons.Default.Radio, contentDescription = "Core HUD") },
                        label = { Text("Core", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                        colors = navigationBarItemColors()
                    )

                    NavigationBarItem(
                        selected = currentTab == JarvisTab.CHAT,
                        onClick = { viewModel.setTab(JarvisTab.CHAT) },
                        modifier = Modifier.testTag("nav_chat"),
                        icon = {
                            BadgedBox(badge = {
                                if (chatMessages.isNotEmpty()) {
                                    Badge(containerColor = JarvisCyan, contentColor = Color(0xFF001F24)) {
                                        Text("${chatMessages.size}")
                                    }
                                }
                            }) {
                                Icon(Icons.Default.Chat, contentDescription = "Chat")
                            }
                        },
                        label = { Text("Chat", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                        colors = navigationBarItemColors()
                    )

                    NavigationBarItem(
                        selected = currentTab == JarvisTab.MEMORY,
                        onClick = { viewModel.setTab(JarvisTab.MEMORY) },
                        modifier = Modifier.testTag("nav_memory"),
                        icon = {
                            BadgedBox(badge = {
                                if (memories.isNotEmpty()) {
                                    Badge(containerColor = JarvisAmber, contentColor = Color.Black) {
                                        Text("${memories.size}")
                                    }
                                }
                            }) {
                                Icon(Icons.Default.Memory, contentDescription = "Memory")
                            }
                        },
                        label = { Text("Memory", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                        colors = navigationBarItemColors()
                    )

                    NavigationBarItem(
                        selected = currentTab == JarvisTab.VIVO_CONTROL,
                        onClick = { viewModel.setTab(JarvisTab.VIVO_CONTROL) },
                        modifier = Modifier.testTag("nav_vivo_control"),
                        icon = { Icon(Icons.Default.PhoneAndroid, contentDescription = "Vivo Control") },
                        label = { Text("Vivo", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                        colors = navigationBarItemColors()
                    )

                    NavigationBarItem(
                        selected = currentTab == JarvisTab.SEARCH,
                        onClick = { viewModel.setTab(JarvisTab.SEARCH) },
                        modifier = Modifier.testTag("nav_search"),
                        icon = { Icon(Icons.Default.Public, contentDescription = "Search") },
                        label = { Text("Web", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                        colors = navigationBarItemColors()
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedContent(targetState = currentTab, label = "TabSwitch") { tab ->
                when (tab) {
                    JarvisTab.HUD -> HudScreen(
                        viewModel = viewModel,
                        onQuickPromptClick = { prompt ->
                            viewModel.processUserQuery(prompt)
                        },
                        onMicToggle = requestMicAndListen
                    )
                    JarvisTab.CHAT -> ChatScreen(viewModel = viewModel)
                    JarvisTab.MEMORY -> MemoryScreen(viewModel = viewModel)
                    JarvisTab.VIVO_CONTROL -> VivoControlScreen(viewModel = viewModel)
                    JarvisTab.SEARCH -> SearchScreen(viewModel = viewModel)
                }
            }
        }
        }

        // Non-touch-blocking Futuristic Compose Canvas Scan-Line Overlay over active HUD workspace
        HudScanLineOverlay(
            visible = hudPreferences.showScanLineOverlay && !isHudLocked && !isHudOverlayVisible,
            themeStyle = hudPreferences.themeStyle,
            isActiveMode = isListening || isProcessing || isSpeaking,
            isAlertMode = lowBatteryWarning != null || activeHudStockAlerts.isNotEmpty()
        )

        // Translucent Neon Tactical HUD Overlay
        val formattedPomodoro = remember(pomodoroSeconds) {
            String.format("%02d:%02d", pomodoroSeconds / 60, pomodoroSeconds % 60)
        }
        FuturisticHudOverlay(
            visible = isHudOverlayVisible,
            isListening = isListening,
            isSpeaking = isSpeaking,
            isProcessing = isProcessing,
            isOnline = isOnline,
            rmsLevel = rmsLevel,
            speechRecognitionState = speechRecognitionState,
            speechTranscript = speechTranscript,
            streamingResponse = streamingResponse,
            statusNotice = statusNotice,
            selectedLanguage = selectedLanguage,
            deviceStatus = deviceStatus,
            pomodoroFormatted = formattedPomodoro,
            isPomodoroRunning = isPomodoroRunning,
            activeStock = selectedStock,
            activeStockPriceHistory = selectedStockPriceTrend,
            watchList = stockWatchList,
            themeStyle = hudPreferences.themeStyle,
            showEmaOverlay = hudPreferences.showEmaOverlay,
            showScanLineOverlay = hudPreferences.showScanLineOverlay,
            marketFeedStatus = marketFeedStatus,
            isRefreshingMarket = isRefreshingMarket,
            onRefreshMarket = { viewModel.refreshMarketData() },
            onSelectTicker = { viewModel.selectStock(it) },
            onSelectTheme = { viewModel.setHudThemeStyle(it) },
            recentCommands = recentVoiceCommands,
            onRepeatCommand = { entry -> viewModel.repeatVoiceCommand(entry) },
            onTogglePinCommand = { entry -> viewModel.toggleHistoryCommandPin(entry) },
            onClearHistory = { viewModel.clearVoiceCommandHistory() },
            stockAlerts = stockPriceAlerts,
            activeStockAlerts = activeHudStockAlerts,
            onDismissStockAlert = { alertId -> viewModel.dismissHudStockAlert(alertId) },
            onDismissAllStockAlerts = { viewModel.dismissAllHudStockAlerts() },
            systemStatus = systemStatus,
            lowBatteryWarning = lowBatteryWarning,
            onTogglePowerSave = { viewModel.toggleBatterySaver() },
            onDismissLowBatteryWarning = { viewModel.dismissLowBatteryWarning() },
            firestoreGoals = firestoreGoals,
            firestoreReminders = firestoreReminders,
            onToggleFirestoreGoal = { id, completed -> viewModel.toggleFirestoreGoal(id, completed) },
            pendingContactAction = pendingContactAction,
            onRequestContactsPermission = requestContactsAccess,
            onSelectContactCandidate = { candidate -> viewModel.resolveDisambiguatedContact(candidate) },
            onDismissPendingContactAction = { viewModel.dismissPendingContactAction() },
            mediaPlaybackState = mediaPlaybackState,
            onMediaPlayPause = { viewModel.toggleMediaPlayPause() },
            onMediaNext = { viewModel.skipNextMedia() },
            onMediaPrevious = { viewModel.skipPreviousMedia() },
            onMediaVolumeDirection = { dir -> viewModel.adjustVolume(dir) },
            onMediaVolumeExact = { level -> viewModel.setMediaVolumeLevel(level) },
            proactiveSnapshot = proactiveContext,
            weatherSnapshot = briefingWeather,
            onExecuteProactiveSuggestion = { suggestion -> viewModel.executeProactiveSuggestion(suggestion) },
            activeHudPanel = activeHudPanel,
            lastGestureFeedback = lastGestureFeedback,
            onSelectHudPanel = { panel -> viewModel.selectHudPanel(panel) },
            onGestureSwipe = { dir -> viewModel.handleHudTouchGesture(dir) },
            onDismissTopNotification = { viewModel.dismissTopHudNotification() },
            firestoreVoiceInteractions = firestoreVoiceInteractions,
            onReplayVoiceInteraction = { entry -> viewModel.replayVoiceInteraction(entry) },
            onSpeakVoiceInteraction = { entry -> viewModel.speakVoiceInteractionResponse(entry) },
            isSensitiveDataLocked = isSensitiveDataLocked,
            onUnlockSensitiveData = {
                viewModel.authenticateWithBiometric(
                    activity = hostActivity,
                    purpose = BiometricAuthPurpose.SENSITIVE_DATA
                )
            },
            onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
            onOpenSettings = { showOverlaySettings = true },
            isFlashlightOn = isFlashlightOn || deviceStatus.isTorchOn,
            isBatterySaverActive = isBatterySaverActive,
            onToggleFlashlightQuick = { viewModel.toggleFlashlightQuick() },
            onOpenMapsQuick = { viewModel.openMapsQuick() },
            onSetTimerQuick = { mins -> viewModel.setQuickTimer(mins) },
            onWifiQuick = { viewModel.toggleWifiPanel() },
            smartDevices = smartDevices,
            mqttBrokerConfig = mqttBrokerConfig,
            mqttConnectionStatus = mqttConnectionStatus,
            pendingSmartLockUnlock = pendingSmartLockUnlock,
            smartHomeNotice = smartHomeNotice,
            onConnectMqttBroker = {
                if (mqttBrokerConfig.isConfigured) {
                    viewModel.connectMqttBroker()
                } else {
                    showOverlayMqttConfigDialog = true
                }
            },
            onDisconnectMqttBroker = { viewModel.disconnectMqttBroker() },
            onOpenMqttBrokerConfig = { showOverlayMqttConfigDialog = true },
            onOpenAddSmartDevice = { showOverlayAddDeviceDialog = true },
            onToggleSmartLight = { device, powerOn -> viewModel.toggleSmartLight(device, powerOn) },
            onChangeSmartLightBrightness = { device, pct -> viewModel.setSmartLightBrightness(device, pct) },
            onChangeThermostatTemp = { device, temp -> viewModel.setThermostatTemperature(device, temp) },
            onChangeThermostatMode = { device, mode -> viewModel.setThermostatMode(device, mode) },
            onRequestSmartLockToggle = { device, locked -> viewModel.requestSmartLockToggle(device, locked) },
            onDeleteSmartDevice = { id -> viewModel.deleteSmartDevice(id) },
            onConfirmSmartLockUnlock = { viewModel.confirmPendingSmartLockUnlock(hostActivity) },
            onCancelSmartLockUnlock = { viewModel.cancelPendingSmartLockUnlock() },
            onMicToggle = requestMicAndListen,
            onQuickCommand = { cmd -> viewModel.processUserQuery(cmd) },
            onDismiss = { viewModel.setHudOverlayVisible(false) }
        )

        if (showOverlaySettings) {
            HudSettingsDialog(
                currentTheme = hudPreferences.themeStyle,
                showEmaOverlay = hudPreferences.showEmaOverlay,
                isHudVisorActive = isHudOverlayVisible,
                onSelectTheme = { viewModel.setHudThemeStyle(it) },
                onToggleEmaOverlay = { viewModel.setShowEmaOverlay(it) },
                onToggleHudVisor = { viewModel.setHudOverlayVisible(it) },
                onResetDefaults = { viewModel.resetHudPreferences() },
                onDismiss = { showOverlaySettings = false },
                showScanLineOverlay = hudPreferences.showScanLineOverlay,
                onToggleScanLineOverlay = { viewModel.setShowScanLineOverlay(it) },
                heyJarvisWakeWordEnabled = hudPreferences.heyJarvisWakeWordEnabled,
                onToggleHeyJarvisWakeWord = { enabled ->
                    if (!enabled) {
                        viewModel.setHeyJarvisWakeWordEnabled(false)
                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        viewModel.setHeyJarvisWakeWordEnabled(true)
                    } else {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        viewModel.setHeyJarvisWakeWordEnabled(true)
                    }
                },
                hapticFeedbackEnabled = hudPreferences.hapticFeedbackEnabled,
                onToggleHapticFeedback = { viewModel.setHapticFeedbackEnabled(it) },
                lowBatteryNotificationEnabled = hudPreferences.lowBatteryNotificationEnabled,
                onToggleLowBatteryNotification = { enabled ->
                    viewModel.setLowBatteryNotificationEnabled(enabled)
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val hasNotifPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!hasNotifPerm) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                },
                biometricHudLockEnabled = hudPreferences.biometricHudLockEnabled,
                biometricSensitiveDataLockEnabled = hudPreferences.biometricSensitiveDataLockEnabled,
                biometricCapability = biometricCapability,
                onToggleBiometricHudLock = { enabled ->
                    viewModel.requestToggleBiometricHudLock(hostActivity, enabled)
                },
                onToggleBiometricSensitiveLock = { enabled ->
                    viewModel.requestToggleBiometricSensitiveLock(hostActivity, enabled)
                }
            )
        }

        if (showOverlayMqttConfigDialog) {
            MqttBrokerConfigDialog(
                initialConfig = mqttBrokerConfig,
                onSaveAndConnect = { cfg, connectNow ->
                    viewModel.saveMqttBrokerConfig(cfg, connectNow)
                },
                onDismiss = { showOverlayMqttConfigDialog = false }
            )
        }

        if (showOverlayAddDeviceDialog) {
            AddSmartDeviceDialog(
                baseTopicPrefix = mqttBrokerConfig.baseTopicPrefix,
                onSaveDevice = { device -> viewModel.saveSmartDevice(device) },
                onDismiss = { showOverlayAddDeviceDialog = false }
            )
        }

        pendingSmartLockUnlock?.let { pendingUnlock ->
            SmartLockUnlockConfirmDialog(
                pending = pendingUnlock,
                requireBiometricsNotice = (hudPreferences.biometricHudLockEnabled ||
                    hudPreferences.biometricSensitiveDataLockEnabled) &&
                    biometricCapability == BiometricCapabilityStatus.AVAILABLE,
                onConfirm = { viewModel.confirmPendingSmartLockUnlock(hostActivity) },
                onDismiss = { viewModel.cancelPendingSmartLockUnlock() }
            )
        }

        BiometricHudLockOverlay(
            visible = isHudLocked,
            capability = biometricCapability,
            errorMessage = biometricAuthError,
            onUnlockClick = {
                viewModel.authenticateWithBiometric(
                    activity = hostActivity,
                    purpose = BiometricAuthPurpose.HUD_ACCESS
                )
            },
            onEnrollClick = {
                try {
                    context.startActivity(viewModel.biometricAuthManager.buildBiometricEnrollIntent())
                } catch (_: Exception) {}
            },
            onSignOutClick = {
                scope.launch {
                    withContext(NonCancellable) {
                        viewModel.lockSecurityVault()
                        try {
                            credentialManager.clearCredentialState(ClearCredentialStateRequest())
                        } catch (_: Exception) {}
                        Firebase.auth.signOut()
                        onSignOut()
                    }
                }
            }
        )
    }
}

@Composable
fun JarvisTopBar(
    selectedLanguage: String,
    isMuted: Boolean,
    isHudOverlayActive: Boolean,
    modelName: String,
    isVivo: Boolean,
    onLanguageChange: (String) -> Unit,
    onToggleHudOverlay: () -> Unit,
    onToggleMute: () -> Unit,
    onSignOutClick: () -> Unit,
    isSecurityProtectionEnabled: Boolean = false,
    onLockSecurityVault: () -> Unit = {},
    batteryPercentage: Int = 100,
    isBatteryCharging: Boolean = false,
    chargingSource: String = "Standby",
    isLowBattery: Boolean = false,
    isOnline: Boolean = true,
    connectivityLabel: String = "ONLINE"
) {
    val palette = LocalHudPalette.current
    Surface(
        color = palette.surfaceTint,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // App Logo & Status
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(palette.accentColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "JARVIS",
                                color = palette.accentColor,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.sp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "AI",
                                color = palette.accentLight,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            text = if (isVivo) "Vivo System Link" else "Android Neural Link",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Top Controls: Language Switcher, Audio Toggle, Sign Out
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Language Selector Chips (EN / HI / BN)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surfaceVariantTint)
                            .border(1.dp, palette.borderTint, RoundedCornerShape(16.dp))
                            .padding(2.dp)
                    ) {
                        LanguageChip(label = "EN", code = "en", isSelected = selectedLanguage == "en") { onLanguageChange("en") }
                        LanguageChip(label = "हिन्दी", code = "hi", isSelected = selectedLanguage == "hi") { onLanguageChange("hi") }
                        LanguageChip(label = "বাংলা", code = "bn", isSelected = selectedLanguage == "bn") { onLanguageChange("bn") }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Tactical HUD Visor Overlay Toggle
                    IconButton(
                        onClick = onToggleHudOverlay,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("toggle_hud_overlay_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = "Toggle Futuristic HUD Overlay",
                            tint = if (isHudOverlayActive) palette.accentColor else palette.accentLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Audio Mute/Unmute
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("toggle_voice_output_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = "Toggle Audio",
                            tint = if (isMuted) JarvisRed else palette.accentLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (isSecurityProtectionEnabled) {
                        IconButton(
                            onClick = onLockSecurityVault,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("hud_biometric_lock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Lock Biometric Security Vault",
                                tint = JarvisAmber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Sign Out
                    IconButton(
                        onClick = onSignOutClick,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ExitToApp,
                            contentDescription = "Sign Out",
                            tint = JarvisTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Live HUD Telemetry Status Bar (BatteryManager % + Link Status)
            val clampedBattery = batteryPercentage.coerceIn(0, 100)
            val batteryColor = when {
                isBatteryCharging -> JarvisGreen
                isLowBattery || clampedBattery <= 20 -> JarvisRed
                clampedBattery <= 35 -> JarvisAmber
                else -> palette.accentLight
            }
            val batteryIcon = when {
                isBatteryCharging -> Icons.Default.BatteryChargingFull
                isLowBattery || clampedBattery <= 20 -> Icons.Default.BatteryAlert
                else -> Icons.Default.BatteryStd
            }
            val batteryStateTag = when {
                isBatteryCharging -> chargingSource.uppercase()
                isLowBattery || clampedBattery <= 20 -> "LOW POWER"
                else -> "NOMINAL"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.backgroundTint.copy(alpha = 0.68f))
                    .padding(horizontal = 16.dp, vertical = 5.dp)
                    .testTag("hud_status_bar_telemetry"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceVariantTint)
                        .border(1.dp, batteryColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("hud_status_bar_battery")
                ) {
                    Icon(
                        imageVector = batteryIcon,
                        contentDescription = "Battery level $clampedBattery%",
                        tint = batteryColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$clampedBattery%",
                        color = batteryColor,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    // Mini visual power reserve bar
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.backgroundTint)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = (clampedBattery / 100f).coerceIn(0.05f, 1f))
                                .height(5.dp)
                                .background(batteryColor)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = batteryStateTag,
                        color = JarvisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "${if (isOnline) connectivityLabel else "OFFLINE"} • ${modelName.take(14).uppercase()}",
                    color = if (isOnline) palette.accentLight else JarvisAmber,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.borderTint)
            )
        }
    }
}

@Composable
fun LanguageChip(
    label: String,
    code: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalHudPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) palette.accentColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isSelected) Color(0xFF001F24) else JarvisTextSecondary,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun CommandInputDeck(
    inputText: String,
    onInputTextChange: (String) -> Unit,
    isListening: Boolean,
    selectedLanguage: String,
    onMicClick: () -> Unit,
    onSend: () -> Unit
) {
    val micTransition = rememberInfiniteTransition(label = "MicPulse")
    val micScale by micTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micScale"
    )

    val placeholderText = when (selectedLanguage) {
        "hi" -> "जार्विस को आदेश दें..."
        "bn" -> "জার্ভিসকে নির্দেশ দিন..."
        else -> "Command Jarvis or ask anything..."
    }

    val palette = LocalHudPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceTint)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Floating Futuristic Mic Button
        Box(
            modifier = Modifier
                .size(48.dp)
                .scale(if (isListening) micScale else 1f)
                .clip(CircleShape)
                .background(if (isListening) JarvisRed else palette.accentColor)
                .clickable(onClick = onMicClick)
                .testTag("jarvis_mic_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = if (isListening) "Stop Listening" else "Start Voice Command",
                tint = if (isListening) Color.White else Color(0xFF001F24),
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Text Command Input Field
        OutlinedTextField(
            value = inputText,
            onValueChange = onInputTextChange,
            modifier = Modifier
                .weight(1f)
                .testTag("command_text_input"),
            placeholder = {
                Text(
                    text = placeholderText,
                    color = JarvisTextSecondary.copy(alpha = 0.6f),
                    fontSize = 13.sp
                )
            },
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = JarvisTextPrimary,
                unfocusedTextColor = JarvisTextPrimary,
                focusedBorderColor = palette.accentColor,
                unfocusedBorderColor = palette.borderTint,
                focusedContainerColor = palette.surfaceVariantTint,
                unfocusedContainerColor = palette.surfaceVariantTint
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.width(8.dp))

        // Send Button
        IconButton(
            onClick = onSend,
            enabled = inputText.isNotBlank(),
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (inputText.isNotBlank()) palette.accentColor else palette.surfaceVariantTint)
                .testTag("command_send_button")
        ) {
            Icon(
                imageVector = Icons.Default.Send,
                contentDescription = "Send Command",
                tint = if (inputText.isNotBlank()) Color(0xFF001F24) else JarvisTextSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun navigationBarItemColors(): androidx.compose.material3.NavigationBarItemColors {
    val palette = LocalHudPalette.current
    return NavigationBarItemDefaults.colors(
        selectedIconColor = palette.accentColor,
        unselectedIconColor = JarvisTextSecondary,
        selectedTextColor = palette.accentColor,
        unselectedTextColor = JarvisTextSecondary,
        indicatorColor = palette.surfaceVariantTint
    )
}
