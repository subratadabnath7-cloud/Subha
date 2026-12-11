package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import com.example.ui.components.StockMarketIntelligenceCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.DailyGoalEntity
import com.example.data.model.VivoDeviceStatus
import com.example.security.BiometricAuthManager
import com.example.security.BiometricAuthPurpose
import com.example.ui.JarvisViewModel
import com.example.ui.components.ArcReactorView
import com.example.ui.components.BiometricSecurityHudCard
import com.example.ui.components.ContactsLinkStatusCard
import com.example.ui.components.DailyBriefingCard
import com.example.ui.components.HudAudioWaveform
import com.example.ui.components.HudThemeModeSwitcher
import com.example.ui.components.HudGestureControllerBar
import com.example.ui.components.HudPanelMode
import com.example.ui.components.HudQuickActionsGrid
import com.example.ui.components.HudSettingsDialog
import com.example.ui.components.LowBatteryWarningBanner
import com.example.ui.components.MediaPlaybackControlCard
import com.example.ui.components.MqttBrokerConfigDialog
import com.example.ui.components.PendingContactCommandBanner
import com.example.ui.components.PendingSmartLockUnlockBanner
import com.example.ui.components.ProactiveContextCard
import com.example.ui.components.RecentCommandsCard
import com.example.ui.components.SensitiveDataVaultGate
import com.example.ui.components.SmartHomeControlPanel
import com.example.ui.components.AddSmartDeviceDialog
import com.example.ui.components.StockHudAlertBanner
import com.example.ui.components.StockPriceAlertsCard
import com.example.ui.components.SwipeToDismissHudBanner
import com.example.ui.components.SystemStatusTelemetryStrip
import com.example.ui.components.TaskDashboardCard
import com.example.ui.components.VoiceCommandsGuideDialog
import com.example.ui.components.VoiceInteractionHistoryCard
import com.example.ui.components.VoicePersonalityDialog
import com.example.ui.components.WeatherBriefingSnapshot
import com.example.ui.components.hudAmbientGlow
import com.example.ui.components.hudDotPulse
import com.example.ui.components.rememberHudPulseState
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
import com.example.voice.SupportedVoiceLanguage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HudScreen(
    viewModel: JarvisViewModel,
    onQuickPromptClick: (String) -> Unit,
    onMicToggle: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val deviceStatus by viewModel.deviceStatus.collectAsState()
    val isFlashlightOn by viewModel.isFlashlightOn.collectAsState()
    val lastQuickActionFeedback by viewModel.lastQuickActionFeedback.collectAsState()
    val mediaPlaybackState by viewModel.mediaPlaybackState.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val rmsLevel by viewModel.rmsLevel.collectAsState()
    val speechRecognitionState by viewModel.speechRecognitionState.collectAsState()
    val speechTranscript by viewModel.speechTranscript.collectAsState()
    val voiceGeminiRouteState by viewModel.voiceGeminiRouteState.collectAsState()
    val selectedLanguage by viewModel.selectedLanguage.collectAsState()
    val statusNotice by viewModel.statusNotice.collectAsState()
    val streamingResponse by viewModel.streamingResponse.collectAsState()
    val memories by viewModel.memories.collectAsState()

    // Room Database Streams & Telemetry
    val isOnline by viewModel.isOnline.collectAsState()
    val isBatterySaverActive by viewModel.isBatterySaverActive.collectAsState()
    val isLowBatteryWarning by viewModel.isLowBatteryWarning.collectAsState()
    val batteryDrainPattern by viewModel.batteryDrainPattern.collectAsState()
    val todayGoals by viewModel.todayGoals.collectAsState()

    // Pomodoro States
    val pomodoroSeconds by viewModel.pomodoroSecondsRemaining.collectAsState()
    val isPomodoroRunning by viewModel.isPomodoroRunning.collectAsState()
    val isPomodoroSilenced by viewModel.isPomodoroSilenced.collectAsState()

    // Voice Personality States
    val ttsProfile by viewModel.ttsProfile.collectAsState()
    val ttsPitch by viewModel.ttsPitch.collectAsState()
    val ttsRate by viewModel.ttsRate.collectAsState()

    // Stock Market Intelligence
    val stockWatchList by viewModel.stockWatchList.collectAsState()
    val selectedStock by viewModel.selectedStock.collectAsState()
    val selectedStockReport by viewModel.selectedStockReport.collectAsState()
    val selectedStockPriceTrend by viewModel.selectedStockPriceTrend.collectAsState()
    val marketFeedStatus by viewModel.marketFeedStatus.collectAsState()
    val isRefreshingMarket by viewModel.isRefreshingMarket.collectAsState()
    val hudPreferences by viewModel.hudPreferences.collectAsState()
    val recentVoiceCommands by viewModel.recentVoiceCommands.collectAsState()
    val stockPriceAlerts by viewModel.stockPriceAlerts.collectAsState()
    val activeHudStockAlerts by viewModel.activeHudStockAlerts.collectAsState()
    val isStockMonitoringActive by viewModel.isStockMonitoringActive.collectAsState()
    val systemStatus by viewModel.systemStatus.collectAsState()
    val lowBatteryWarning by viewModel.lowBatteryWarning.collectAsState()
    val firestoreGoals by viewModel.firestoreDailyGoals.collectAsState()
    val firestoreReminders by viewModel.firestoreReminders.collectAsState()
    val isTaskDashboardSyncing by viewModel.isTaskDashboardSyncing.collectAsState()
    val taskDashboardError by viewModel.taskDashboardError.collectAsState()
    val hasContactsPermission by viewModel.hasContactsPermission.collectAsState()
    val pendingContactAction by viewModel.pendingContactAction.collectAsState()
    val proactiveContext by viewModel.proactiveContext.collectAsState()
    val briefingWeather by viewModel.briefingWeather.collectAsState()
    val briefingHeadlines by viewModel.briefingHeadlines.collectAsState()
    val geminiBriefingState by viewModel.geminiBriefingState.collectAsState()
    val activeHudPanel by viewModel.activeHudPanel.collectAsState()
    val lastGestureFeedback by viewModel.lastGestureFeedback.collectAsState()
    val firestoreVoiceInteractions by viewModel.firestoreVoiceInteractions.collectAsState()
    val isVoiceHistorySyncing by viewModel.isVoiceHistorySyncing.collectAsState()
    val voiceHistoryError by viewModel.voiceHistoryError.collectAsState()
    val biometricCapability by viewModel.biometricCapability.collectAsState()
    val biometricAuthError by viewModel.biometricAuthError.collectAsState()
    val isSensitiveDataLocked by viewModel.isSensitiveDataLocked.collectAsState()
    val wakeWordState by viewModel.wakeWordState.collectAsState()
    val wakeWordDetectionCount by viewModel.wakeWordDetectionCount.collectAsState()
    val lastWakePhrase by viewModel.lastWakePhrase.collectAsState()
    val isSystemAssistantActive by viewModel.isSystemAssistantActive.collectAsState()
    val smartDevices by viewModel.smartDevices.collectAsState()
    val mqttBrokerConfig by viewModel.mqttBrokerConfig.collectAsState()
    val mqttConnectionStatus by viewModel.mqttConnectionStatus.collectAsState()
    val pendingSmartLockUnlock by viewModel.pendingSmartLockUnlock.collectAsState()
    val smartHomeNotice by viewModel.smartHomeNotice.collectAsState()
    val hostActivity = remember(context) { BiometricAuthManager.findFragmentActivity(context) }

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    val assistantRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshVoiceAssistantStatus()
    }

    val wakeWordMicPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setHeyJarvisWakeWordEnabled(granted)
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

    val fallbackMicPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (viewModel.speechManager.isAvailable()) {
                viewModel.startListening()
            } else {
                try {
                    systemSpeechLauncher.launch(viewModel.createVoiceCommandIntent())
                } catch (_: Exception) {
                    viewModel.startListening()
                }
            }
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onContactsPermissionResult(granted)
    }

    val requestContactsAccess: () -> Unit = {
        val alreadyGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (alreadyGranted) {
            viewModel.onContactsPermissionResult(true)
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onCalendarPermissionResult(granted)
    }

    val requestCalendarAccess: () -> Unit = {
        val alreadyGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        if (alreadyGranted) {
            viewModel.onCalendarPermissionResult(true)
        } else {
            calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
        }
    }

    val isHudOverlayVisible by viewModel.isHudOverlayVisible.collectAsState()
    val activePalette = LocalHudPalette.current
    val hudPulse = rememberHudPulseState(
        isActive = isListening || isProcessing || isSpeaking,
        isUrgent = lowBatteryWarning != null || activeHudStockAlerts.isNotEmpty(),
        label = "HudScreenBreathing"
    )

    // Modals
    var showVoiceGuide by remember { mutableStateOf(false) }
    var showPersonalityDialog by remember { mutableStateOf(false) }
    var showHudSettings by remember { mutableStateOf(false) }
    var showMqttBrokerDialog by remember { mutableStateOf(false) }
    var showAddSmartDeviceDialog by remember { mutableStateOf(false) }
    var newGoalText by remember { mutableStateOf("") }

    val scrollState = rememberScrollState()

    if (showHudSettings) {
        HudSettingsDialog(
            currentTheme = hudPreferences.themeStyle,
            showEmaOverlay = hudPreferences.showEmaOverlay,
            isHudVisorActive = isHudOverlayVisible,
            onSelectTheme = { viewModel.setHudThemeStyle(it) },
            onToggleEmaOverlay = { viewModel.setShowEmaOverlay(it) },
            onToggleHudVisor = { viewModel.setHudOverlayVisible(it) },
            onResetDefaults = { viewModel.resetHudPreferences() },
            onDismiss = { showHudSettings = false },
            showScanLineOverlay = hudPreferences.showScanLineOverlay,
            onToggleScanLineOverlay = { viewModel.setShowScanLineOverlay(it) },
            heyJarvisWakeWordEnabled = hudPreferences.heyJarvisWakeWordEnabled,
            onToggleHeyJarvisWakeWord = { enabled ->
                if (!enabled) {
                    viewModel.setHeyJarvisWakeWordEnabled(false)
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    viewModel.setHeyJarvisWakeWordEnabled(true)
                } else {
                    wakeWordMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            hapticFeedbackEnabled = hudPreferences.hapticFeedbackEnabled,
            onToggleHapticFeedback = { viewModel.setHapticFeedbackEnabled(it) },
            lowBatteryNotificationEnabled = hudPreferences.lowBatteryNotificationEnabled,
            onToggleLowBatteryNotification = { enabled ->
                viewModel.setLowBatteryNotificationEnabled(enabled)
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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

    if (showVoiceGuide) {
        VoiceCommandsGuideDialog(
            selectedLanguage = selectedLanguage,
            onDismiss = { showVoiceGuide = false },
            onExecuteCommand = { cmd -> viewModel.processUserQuery(cmd) }
        )
    }

    if (showPersonalityDialog) {
        VoicePersonalityDialog(
            currentProfile = ttsProfile,
            customPitch = ttsPitch,
            customRate = ttsRate,
            selectedLanguage = selectedLanguage,
            onSelectProfile = { viewModel.setVoiceProfile(it) },
            onPitchChange = { viewModel.setVoicePitch(it) },
            onRateChange = { viewModel.setVoiceRate(it) },
            onPreview = { viewModel.previewVoice() },
            onDismiss = { showPersonalityDialog = false }
        )
    }

    if (showMqttBrokerDialog) {
        MqttBrokerConfigDialog(
            initialConfig = mqttBrokerConfig,
            onSaveAndConnect = { cfg, connectNow ->
                viewModel.saveMqttBrokerConfig(cfg, connectNow)
            },
            onDismiss = { showMqttBrokerDialog = false }
        )
    }

    if (showAddSmartDeviceDialog) {
        AddSmartDeviceDialog(
            baseTopicPrefix = mqttBrokerConfig.baseTopicPrefix,
            onSaveDevice = { device -> viewModel.saveSmartDevice(device) },
            onDismiss = { showAddSmartDeviceDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Futuristic Top Ribbon: Online/Offline, Guide, Voice Tuning & HUD Palette Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .hudAmbientGlow(
                    glowColor = activePalette.accentColor,
                    glowAlpha = hudPulse.glowAlpha,
                    cornerRadius = 12.dp,
                    breathingScale = 1f
                )
                .clip(RoundedCornerShape(12.dp))
                .background(activePalette.surfaceVariantTint)
                .border(1.dp, activePalette.accentColor.copy(alpha = hudPulse.borderAlpha), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val effectiveOnline = isOnline || systemStatus.isOnline
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .hudDotPulse(hudPulse)
                        .clip(CircleShape)
                        .background(if (effectiveOnline) JarvisGreen else JarvisAmber)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (effectiveOnline) {
                        "ONLINE • ${systemStatus.connectivityType.displayLabel} • ${systemStatus.batteryPercentage}%"
                    } else {
                        "OFFLINE (ROOM) • ${systemStatus.batteryPercentage}%"
                    },
                    color = if (effectiveOnline) JarvisGreen else JarvisAmber,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Voice Manual Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(activePalette.surfaceTint)
                        .clickable { showVoiceGuide = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("open_voice_guide_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.HelpOutline,
                            contentDescription = "Voice Guide",
                            tint = activePalette.accentLight,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("GUIDE", color = activePalette.accentLight, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Voice Personality Tuning Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(activePalette.surfaceTint)
                        .clickable { showPersonalityDialog = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("open_personality_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Personality",
                            tint = JarvisAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(ttsProfile.name.take(6).uppercase(), color = JarvisAmber, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // HUD Palette & Display Settings Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(activePalette.surfaceTint)
                        .border(1.dp, activePalette.accentColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .clickable { showHudSettings = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("open_hud_settings_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "HUD Palette Settings",
                            tint = activePalette.accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("THEME", color = activePalette.accentLight, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Classic Blue (Iron Man) <-> Stealth Mode (Dark Gray / Red) HUD Theme Switcher
        HudThemeModeSwitcher(
            currentTheme = hudPreferences.themeStyle,
            onSelectTheme = { viewModel.setHudThemeStyle(it) }
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Center Arc Reactor Core HUD (With breathing glow halo & permission-safe voice trigger)
        Box(
            modifier = Modifier
                .size(240.dp)
                .hudAmbientGlow(
                    glowColor = activePalette.accentColor,
                    glowAlpha = hudPulse.glowAlpha * 1.4f,
                    cornerRadius = 120.dp,
                    breathingScale = hudPulse.breathingScale
                )
                .clickable {
                    if (onMicToggle != null) {
                        onMicToggle()
                    } else {
                        val hasAudioPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasAudioPerm) {
                            if (isListening) viewModel.stopListening() else viewModel.startListening()
                        } else {
                            fallbackMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                }
                .testTag("arc_reactor_touch_target"),
            contentAlignment = Alignment.Center
        ) {
            ArcReactorView(
                reactorSize = 230.dp,
                rmsLevel = rmsLevel,
                isListening = isListening,
                isSpeaking = isSpeaking,
                isThinking = isProcessing
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Real-Time Audio Visualization Waveform
        HudAudioWaveform(
            rmsLevel = rmsLevel,
            isListening = isListening,
            isSpeaking = isSpeaking,
            isProcessing = isProcessing,
            recognitionState = speechRecognitionState
        )

        Spacer(modifier = Modifier.height(8.dp))

        // SpeechRecognizer Multilingual Locale Switcher (EN / HI / BN)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hud_voice_language_bar"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SupportedVoiceLanguage.entries.forEach { lang ->
                val isLangSelected = selectedLanguage == lang.code
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isLangSelected) activePalette.accentColor.copy(alpha = 0.22f)
                            else activePalette.surfaceTint
                        )
                        .border(
                            1.dp,
                            if (isLangSelected) activePalette.accentColor else activePalette.borderTint,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { viewModel.setLanguage(lang.code) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("hud_voice_lang_${lang.code}")
                ) {
                    Text(
                        text = "${lang.displayLabel} • ${lang.primaryLocaleTag}",
                        color = if (isLangSelected) activePalette.accentLight else JarvisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (isLangSelected) FontWeight.ExtraBold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Status Notice Banner
        Text(
            text = if (isProcessing) "JARVIS SYNTHESIZING NEURAL TRANSMISSION..." else statusNotice,
            color = if (isProcessing) JarvisAmber else if (isListening) activePalette.accentColor else JarvisTextSecondary,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        if (lowBatteryWarning != null) {
            Spacer(modifier = Modifier.height(10.dp))
            SwipeToDismissHudBanner(
                onDismiss = { viewModel.dismissLowBatteryWarning() },
                modifier = Modifier.testTag("swipe_dismiss_low_battery_banner")
            ) {
                LowBatteryWarningBanner(
                    warning = lowBatteryWarning!!,
                    isPowerSaveActive = isBatterySaverActive || systemStatus.isPowerSaveMode,
                    onTogglePowerSave = { viewModel.toggleBatterySaver() },
                    onDismiss = { viewModel.dismissLowBatteryWarning() },
                    hasNotificationPermission = hasNotificationPermission,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }

        if (activeHudStockAlerts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            SwipeToDismissHudBanner(
                onDismiss = { viewModel.dismissAllHudStockAlerts() },
                modifier = Modifier.testTag("swipe_dismiss_stock_alerts_banner")
            ) {
                StockHudAlertBanner(
                    alerts = activeHudStockAlerts,
                    onDismissAlert = { alertId -> viewModel.dismissHudStockAlert(alertId) },
                    onDismissAll = { viewModel.dismissAllHudStockAlerts() }
                )
            }
        }

        pendingContactAction?.let { pending ->
            Spacer(modifier = Modifier.height(10.dp))
            SwipeToDismissHudBanner(
                onDismiss = { viewModel.dismissPendingContactAction() },
                modifier = Modifier.testTag("swipe_dismiss_pending_contact_banner")
            ) {
                PendingContactCommandBanner(
                    pendingCommand = pending,
                    onRequestContactsPermission = requestContactsAccess,
                    onSelectCandidate = { candidate -> viewModel.resolveDisambiguatedContact(candidate) },
                    onDismiss = { viewModel.dismissPendingContactAction() }
                )
            }
        }

        pendingSmartLockUnlock?.let { pendingUnlock ->
            Spacer(modifier = Modifier.height(10.dp))
            SwipeToDismissHudBanner(
                onDismiss = { viewModel.cancelPendingSmartLockUnlock() },
                modifier = Modifier.testTag("swipe_dismiss_smart_lock_banner")
            ) {
                PendingSmartLockUnlockBanner(
                    pending = pendingUnlock,
                    onConfirmUnlock = { viewModel.confirmPendingSmartLockUnlock(hostActivity) },
                    onCancel = { viewModel.cancelPendingSmartLockUnlock() }
                )
            }
        }

        // Low Battery / Battery Saver Alert Card
        AnimatedVisibility(
            visible = isLowBatteryWarning || isBatterySaverActive,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = JarvisAmber.copy(alpha = 0.12f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, JarvisAmber)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.BatteryAlert,
                            contentDescription = null,
                            tint = JarvisAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "BATTERY SAVER PROTOCOL ACTIVE",
                                color = JarvisAmber,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = batteryDrainPattern,
                                color = JarvisTextPrimary,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(JarvisAmber)
                            .clickable { viewModel.toggleBatterySaver() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isBatterySaverActive) "DISABLE" else "ENABLE",
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Live SpeechRecognizer Transcription & Gemini 3.8 Flash Routing Card
        com.example.ui.components.VoiceGeminiCommandStatusCard(
            selectedLanguage = selectedLanguage,
            isListening = isListening,
            speechTranscript = speechTranscript,
            recognitionState = speechRecognitionState,
            routeState = voiceGeminiRouteState,
            onRetryMic = {
                if (onMicToggle != null) {
                    onMicToggle()
                } else {
                    val hasAudioPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasAudioPerm) {
                        viewModel.startListening()
                    } else {
                        fallbackMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            onStopListening = { viewModel.stopListening() },
            onLaunchSystemVoiceDialog = {
                try {
                    systemSpeechLauncher.launch(viewModel.createVoiceCommandIntent())
                } catch (_: Exception) {
                    viewModel.startListening()
                }
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // "Hey Jarvis" Hands-Free Keyword Detection & Voice Interaction API Panel
        com.example.ui.components.HeyJarvisWakeWordCard(
            wakeWordEnabled = hudPreferences.heyJarvisWakeWordEnabled,
            wakeWordState = wakeWordState,
            isSystemAssistantActive = isSystemAssistantActive,
            detectionCount = wakeWordDetectionCount,
            lastDetectedPhrase = lastWakePhrase,
            onToggleWakeWord = { enabled ->
                if (!enabled) {
                    viewModel.setHeyJarvisWakeWordEnabled(false)
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    viewModel.setHeyJarvisWakeWordEnabled(true)
                } else {
                    wakeWordMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onRequestAssistantRole = {
                try {
                    assistantRoleLauncher.launch(
                        com.example.voice.VoiceInteractionBridge.buildAssistantSelectionIntent(context)
                    )
                } catch (_: Exception) {
                    viewModel.refreshVoiceAssistantStatus()
                }
            },
            onTriggerWakeWord = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    viewModel.simulateOrTriggerHeyJarvis("Hey Jarvis")
                } else {
                    fallbackMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        )

        // Live Streaming Answer Box
        AnimatedVisibility(
            visible = !streamingResponse.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(JarvisCyan))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "JARVIS TRANSMISSION",
                            color = JarvisCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = streamingResponse.orEmpty(),
                        color = JarvisTextPrimary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val activeNotificationCount =
            (if (pendingSmartLockUnlock != null) 1 else 0) +
                (if (lowBatteryWarning != null) 1 else 0) +
                (if (activeHudStockAlerts.isNotEmpty()) 1 else 0) +
                (if (pendingContactAction != null) 1 else 0) +
                proactiveContext.suggestions.size

        // Eyes-Free Touch-Gesture Controller Bar (Swipe L/R to cycle panels, Swipe Down to dismiss alert, Swipe Up for Visor)
        HudGestureControllerBar(
            activePanel = activeHudPanel,
            activeNotificationCount = activeNotificationCount,
            lastGestureFeedback = lastGestureFeedback,
            onSelectPanel = { panel -> viewModel.selectHudPanel(panel) },
            onSwipeGesture = { dir -> viewModel.handleHudTouchGesture(dir) },
            onDismissTopNotification = { viewModel.dismissTopHudNotification() }
        )

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedContent(
            targetState = activeHudPanel,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (slideInHorizontally(animationSpec = tween(220)) { w -> if (forward) w / 4 else -w / 4 } + fadeIn(tween(180)))
                    .togetherWith(
                        slideOutHorizontally(animationSpec = tween(180)) { w -> if (forward) -w / 4 else w / 4 } + fadeOut(tween(140))
                    )
            },
            label = "HudPanelSwitch"
        ) { panel ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hud_active_panel_container"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.BRIEFING_CONTEXT) {
                    // Daily Briefing Summary Card (Schedule, Weather, News Headlines, Tasks, Stock Alerts & Gemini Summary)
                    DailyBriefingCard(
                        weather = briefingWeather.copy(
                            isOnline = briefingWeather.isOnline || isOnline || systemStatus.isOnline
                        ),
                        goals = firestoreGoals,
                        reminders = firestoreReminders,
                        stockAlerts = stockPriceAlerts,
                        activeHudAlerts = activeHudStockAlerts,
                        selectedStock = selectedStock,
                        onSpeakBriefing = { viewModel.speakDailyBriefing() },
                        onRefreshBriefing = { viewModel.refreshDailyBriefing() },
                        calendarEventCount = proactiveContext.upcomingEvents.size,
                        newsHeadlines = briefingHeadlines,
                        aiBriefingState = geminiBriefingState,
                        onGenerateAiBriefing = { viewModel.generateGeminiDailyBriefing() }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Proactive Context Engine (Messages + Calendar Events -> Quick Replies & Voice Prompts)
                    ProactiveContextCard(
                        snapshot = proactiveContext,
                        onRequestCalendarPermission = requestCalendarAccess,
                        onRefreshContext = { viewModel.refreshProactiveContext() },
                        onAnalyzeIncomingMessage = { sender, body -> viewModel.analyzeIncomingMessage(sender, body) },
                        onExecuteSuggestion = { suggestion -> viewModel.executeProactiveSuggestion(suggestion) },
                        onDismissSuggestion = { id -> viewModel.dismissProactiveSuggestion(id) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Weather Card with Offline Fallback (Dharmanagar, North Tripura)
                    WeatherCard(
                        isOnline = isOnline || briefingWeather.isOnline,
                        weather = briefingWeather
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.MEDIA_FOCUS) {
                    // Tactical Quick Actions Grid (Flashlight, Maps, Timer, Wi-Fi, Alarm, Calendar, Battery Saver, Briefing)
                    HudQuickActionsGrid(
                        isFlashlightOn = isFlashlightOn || deviceStatus.isTorchOn,
                        isBatterySaverActive = isBatterySaverActive,
                        lastActionFeedback = lastQuickActionFeedback,
                        onToggleFlashlight = { viewModel.toggleFlashlightQuick() },
                        onOpenMaps = { viewModel.openMapsQuick() },
                        onSetTimer = { mins -> viewModel.setQuickTimer(mins) },
                        onWifiClick = { viewModel.toggleWifiPanel() },
                        onAlarmClick = { viewModel.setQuickAlarm() },
                        onCalendarClick = { viewModel.openCalendarQuick() },
                        onBatterySaverClick = { viewModel.toggleBatterySaver() },
                        onSpeakBriefing = { viewModel.speakDailyBriefing() }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Hands-Free Media Playback Control Deck (Music & Podcasts)
                    MediaPlaybackControlCard(
                        mediaState = mediaPlaybackState,
                        onPlayPause = { viewModel.toggleMediaPlayPause() },
                        onSkipPrevious = { viewModel.skipPreviousMedia() },
                        onSkipNext = { viewModel.skipNextMedia() },
                        onVolumeDirection = { dir -> viewModel.adjustVolume(dir) },
                        onVolumeExact = { level -> viewModel.setMediaVolumeLevel(level) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Pomodoro Focus Interval Card (With progress bar & notifications silencing)
                    PomodoroFocusCard(
                        formattedTime = viewModel.getFormattedPomodoroTime(),
                        progress = viewModel.getPomodoroProgress(),
                        isRunning = isPomodoroRunning,
                        isSilenced = isPomodoroSilenced,
                        onStart = { minutes -> viewModel.startPomodoro(minutes) },
                        onPause = { viewModel.pausePomodoro() },
                        onResume = { viewModel.resumePomodoro() },
                        onStop = { viewModel.stopPomodoro() }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.TASKS_COMMS) {
                    // Contacts Permission & Quick Named Call/Message Control Card
                    ContactsLinkStatusCard(
                        hasContactsPermission = hasContactsPermission,
                        onRequestPermission = requestContactsAccess,
                        onQuickVoiceSample = { cmd -> viewModel.processUserQuery(cmd) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Persistent Firestore Task Dashboard (Daily Goals & Upcoming Reminders)
                    TaskDashboardCard(
                        goals = firestoreGoals,
                        reminders = firestoreReminders,
                        isSyncing = isTaskDashboardSyncing,
                        errorMessage = taskDashboardError,
                        onAddGoal = { title, category, priority ->
                            viewModel.addFirestoreGoal(title, category, priority)
                        },
                        onToggleGoal = { id, completed ->
                            viewModel.toggleFirestoreGoal(id, completed)
                        },
                        onDeleteGoal = { id ->
                            viewModel.deleteFirestoreGoal(id)
                        },
                        onAddReminder = { title, notes, dueAtMillis, priority ->
                            viewModel.addFirestoreReminder(title, notes, dueAtMillis, priority)
                        },
                        onToggleReminder = { id, completed ->
                            viewModel.toggleFirestoreReminder(id, completed)
                        },
                        onDeleteReminder = { id ->
                            viewModel.deleteFirestoreReminder(id)
                        },
                        onDismissError = { viewModel.dismissTaskDashboardError() }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.SMART_HOME) {
                    SmartHomeControlPanel(
                        devices = smartDevices,
                        brokerConfig = mqttBrokerConfig,
                        connectionStatus = mqttConnectionStatus,
                        smartHomeNotice = smartHomeNotice,
                        onConnectBroker = {
                            if (mqttBrokerConfig.isConfigured) {
                                viewModel.connectMqttBroker()
                            } else {
                                showMqttBrokerDialog = true
                            }
                        },
                        onDisconnectBroker = { viewModel.disconnectMqttBroker() },
                        onOpenBrokerConfig = { showMqttBrokerDialog = true },
                        onOpenAddDevice = { showAddSmartDeviceDialog = true },
                        onToggleLight = { device, powerOn -> viewModel.toggleSmartLight(device, powerOn) },
                        onChangeLightBrightness = { device, pct -> viewModel.setSmartLightBrightness(device, pct) },
                        onChangeThermostatTemp = { device, temp -> viewModel.setThermostatTemperature(device, temp) },
                        onChangeThermostatMode = { device, mode -> viewModel.setThermostatMode(device, mode) },
                        onRequestLockToggle = { device, locked -> viewModel.requestSmartLockToggle(device, locked) },
                        onDeleteDevice = { deviceId -> viewModel.deleteSmartDevice(deviceId) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (panel == HudPanelMode.OVERVIEW) {
                    BiometricSecurityHudCard(
                        hudLockEnabled = hudPreferences.biometricHudLockEnabled,
                        sensitiveDataLockEnabled = hudPreferences.biometricSensitiveDataLockEnabled,
                        isSessionVaultUnlocked = !isSensitiveDataLocked,
                        capability = biometricCapability,
                        onToggleHudLock = { enabled ->
                            viewModel.requestToggleBiometricHudLock(hostActivity, enabled)
                        },
                        onToggleSensitiveDataLock = { enabled ->
                            viewModel.requestToggleBiometricSensitiveLock(hostActivity, enabled)
                        },
                        onLockVaultNow = { viewModel.lockSecurityVault() },
                        onEnrollBiometrics = {
                            try {
                                context.startActivity(viewModel.biometricAuthManager.buildBiometricEnrollIntent())
                            } catch (_: Exception) {}
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.VOICE_HISTORY) {
                    if (isSensitiveDataLocked) {
                        SensitiveDataVaultGate(
                            vaultTitle = "VOICE INTERACTION HISTORY LOCKED",
                            vaultDescription = "Your cloud voice command transcripts and JARVIS replies are protected. Authenticate with fingerprint or face unlock to view.",
                            capability = biometricCapability,
                            errorMessage = biometricAuthError,
                            onUnlockVault = {
                                viewModel.authenticateWithBiometric(
                                    activity = hostActivity,
                                    purpose = BiometricAuthPurpose.SENSITIVE_DATA
                                )
                            },
                            onEnrollBiometrics = {
                                try {
                                    context.startActivity(viewModel.biometricAuthManager.buildBiometricEnrollIntent())
                                } catch (_: Exception) {}
                            }
                        )
                    } else {
                        // Firestore Voice Interaction History HUD Tab (Past Command Transcripts & Jarvis Replies)
                        VoiceInteractionHistoryCard(
                            interactions = firestoreVoiceInteractions,
                            isSyncing = isVoiceHistorySyncing,
                            errorMessage = voiceHistoryError,
                            onReplayCommand = { entry -> viewModel.replayVoiceInteraction(entry) },
                            onSpeakResponse = { entry -> viewModel.speakVoiceInteractionResponse(entry) },
                            onTogglePin = { entry -> viewModel.toggleVoiceInteractionPin(entry) },
                            onDeleteEntry = { id -> viewModel.deleteVoiceInteraction(id) },
                            onClearAll = { viewModel.clearFirestoreVoiceHistory() },
                            onDismissError = { viewModel.dismissVoiceHistoryError() },
                            expanded = panel == HudPanelMode.VOICE_HISTORY
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.MARKETS) {
                    // Live Stock Market & Technical Intelligence Card
                    StockMarketIntelligenceCard(
                        watchList = stockWatchList,
                        selectedStock = selectedStock,
                        priceHistory = selectedStockPriceTrend,
                        pinnedTickers = hudPreferences.pinnedTickers,
                        showEmaOverlay = hudPreferences.showEmaOverlay,
                        report = selectedStockReport,
                        feedStatus = marketFeedStatus,
                        isRefreshing = isRefreshingMarket,
                        onSelectSymbol = { viewModel.selectStock(it) },
                        onTogglePinSymbol = { viewModel.togglePinnedTicker(it) },
                        onRefreshMarket = { viewModel.refreshMarketData() }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Stock Price Threshold Monitor & Local Push Notification Alerts
                    StockPriceAlertsCard(
                        selectedStock = selectedStock,
                        alerts = stockPriceAlerts,
                        isMonitoring = isStockMonitoringActive,
                        hasNotificationPermission = hasNotificationPermission,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onAddAlert = { symbol, threshold, direction ->
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            viewModel.addStockPriceAlert(symbol, threshold, direction)
                        },
                        onToggleAlertEnabled = { id, enabled -> viewModel.toggleStockAlertEnabled(id, enabled) },
                        onRearmAlert = { id -> viewModel.rearmStockAlert(id) },
                        onDeleteAlert = { id -> viewModel.deleteStockAlert(id) },
                        onCheckNow = { viewModel.checkStockAlertsNow() },
                        accentColor = hudPreferences.themeStyle.accentColor
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Real-Time Phone Battery & Connectivity Status Telemetry
                    SystemStatusTelemetryStrip(
                        status = systemStatus,
                        accentColor = hudPreferences.themeStyle.accentColor
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Device Hardware Telemetry HUD Cards
                    TelemetryGrid(status = deviceStatus)

                    Spacer(modifier = Modifier.height(14.dp))

                    // Room-backed Recent Voice Command History with 1-tap Replay
                    if (!isSensitiveDataLocked) {
                        RecentCommandsCard(
                            commands = recentVoiceCommands,
                            accentColor = hudPreferences.themeStyle.accentColor,
                            onRepeatCommand = { entry -> viewModel.repeatVoiceCommand(entry) },
                            onTogglePin = { entry -> viewModel.toggleHistoryCommandPin(entry) },
                            onDeleteEntry = { id -> viewModel.deleteHistoryCommand(id) },
                            onClearAll = { viewModel.clearVoiceCommandHistory() }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Suggested Voice Commands in Active Language
        Text(
            text = when (selectedLanguage) {
                "hi" -> "त्वरित वॉयस कमांड (टैप करें):"
                "bn" -> "দ্রুত ভয়েস কমান্ড (ট্যাপ করুন):"
                else -> "SUGGESTED VOICE COMMANDS:"
            },
            color = JarvisTextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        val promptSuggestions = when (selectedLanguage) {
            "hi" -> listOf(
                "टॉर्च चालू करो",
                "राहुल को कॉल करो",
                "अगला गाना",
                "मॉम को मैसेज भेजो कि मैं आ रहा हूं",
                "25 मिनट का पोमोडोरो टाइमर लगाओ",
                "बैटरी कितनी है?",
                "नया लक्ष्य: एंड्रॉइड कोड पूरा करना",
                "याद रखो मुझे कोडिंग पसंद है"
            )
            "bn" -> listOf(
                "টর্চ জ্বালাও",
                "রাহুলকে কল করো",
                "পরের গান",
                "মাকে মেসেজ পাঠাও আমি আসছি",
                "২৫ মিনিটের ফোকাস টাইমার শুরু করো",
                "ব্যাটারি কত শতাংশ আছে?",
                "নতুন লক্ষ্য: প্রোজেক্ট জমা দেওয়া",
                "মনে রাখো আমি ইলিশ মাছ ভালোবাসি"
            )
            else -> listOf(
                "Turn on flashlight",
                "Call Mom",
                "Next track",
                "Pause music",
                "Send message to Rahul saying on my way",
                "Start focus timer for 25 minutes",
                "What's my battery percentage?",
                "Add goal ship Android app",
                "Remember that I am a software engineer"
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            promptSuggestions.forEach { prompt ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(activePalette.surfaceTint)
                        .border(1.dp, activePalette.accentColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .clickable { onQuickPromptClick(prompt) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = prompt,
                        color = activePalette.accentLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp)) // Padding for bottom dock
    }
}

@Composable
fun WeatherCard(
    isOnline: Boolean,
    weather: WeatherBriefingSnapshot = WeatherBriefingSnapshot(isOnline = isOnline)
) {
    val liveWeather = weather.isOnline || isOnline
    val pulse = rememberHudPulseState(isActive = liveWeather, label = "WeatherCardPulse")
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = if (liveWeather) JarvisCyan else JarvisAmber,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            (if (liveWeather) JarvisCyan else JarvisAmber).copy(alpha = pulse.borderAlpha)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = null,
                        tint = JarvisAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "METEOROLOGICAL SENSOR",
                        color = JarvisCyanLight,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (liveWeather) JarvisGreen.copy(alpha = 0.15f) else JarvisAmber.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (liveWeather) "LIVE" else "CACHED FALLBACK",
                        color = if (liveWeather) JarvisGreen else JarvisAmber,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${weather.temperatureC}°C",
                        color = JarvisTextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${weather.condition} • ${weather.location}",
                        color = JarvisTextSecondary,
                        fontSize = 11.sp
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Humidity: ${weather.humidityPercent}%",
                        color = JarvisCyanLight,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Wind: ${weather.windSummary}",
                        color = JarvisTextSecondary,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
fun PomodoroFocusCard(
    formattedTime: String,
    progress: Float,
    isRunning: Boolean,
    isSilenced: Boolean,
    onStart: (Int) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isRunning) JarvisCyan else JarvisSurfaceBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = null,
                        tint = JarvisCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "FOCUS INTERVAL (POMODORO)",
                        color = JarvisCyanLight,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isSilenced) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = "Notifications Silenced",
                            tint = JarvisAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "DND ON",
                            color = JarvisAmber,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedTime,
                    color = if (isRunning) JarvisCyanLight else JarvisTextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!isRunning) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(JarvisCyan)
                                .clickable { onResume() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Start", tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(JarvisAmber)
                                .clickable { onPause() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Pause, contentDescription = "Pause", tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(JarvisSurfaceVariant)
                            .clickable { onStop() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Stop, contentDescription = "Reset", tint = JarvisRed, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Progress Bar
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = JarvisCyan,
                trackColor = JarvisSurfaceBorder
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Interval Selectors (15m, 25m, 45m)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15 to "15 Min Sprint", 25 to "25 Min Standard", 45 to "45 Min Deep Work").forEach { (min, label) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(JarvisSurfaceVariant)
                            .clickable { onStart(min) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DailyGoalsCard(
    goals: List<DailyGoalEntity>,
    newGoalText: String,
    onNewGoalTextChange: (String) -> Unit,
    onAddGoal: () -> Unit,
    onToggleGoal: (Long, Boolean) -> Unit,
    onDeleteGoal: (Long) -> Unit
) {
    val completedCount = goals.count { it.isCompleted }
    val totalCount = goals.size
    val completionPercent = if (totalCount > 0) (completedCount.toFloat() / totalCount * 100).toInt() else 0

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, JarvisSurfaceBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DAILY MISSION OBJECTIVES",
                    color = JarvisCyanLight,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$completedCount/$totalCount COMPLETED ($completionPercent%)",
                    color = if (completionPercent == 100 && totalCount > 0) JarvisGreen else JarvisTextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            LinearProgressIndicator(
                progress = { if (totalCount > 0) completedCount.toFloat() / totalCount else 0f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (completionPercent == 100) JarvisGreen else JarvisCyan,
                trackColor = JarvisSurfaceBorder
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Add Goal Input Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newGoalText,
                    onValueChange = onNewGoalTextChange,
                    placeholder = { Text("Log objective (or voice: 'Add goal...')", fontSize = 11.sp, color = JarvisTextSecondary) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisCyan,
                        unfocusedBorderColor = JarvisSurfaceBorder,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary,
                        focusedContainerColor = JarvisSurfaceVariant,
                        unfocusedContainerColor = JarvisSurfaceVariant
                    ),
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(JarvisCyan)
                        .clickable { onAddGoal() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add Goal", tint = Color.Black)
                }
            }

            // Goals list
            if (goals.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    goals.forEach { goal ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(JarvisSurfaceVariant)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Checkbox(
                                    checked = goal.isCompleted,
                                    onCheckedChange = { onToggleGoal(goal.id, it) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = JarvisCyan,
                                        uncheckedColor = JarvisTextSecondary
                                    )
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = goal.title,
                                    color = if (goal.isCompleted) JarvisTextSecondary else JarvisTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (goal.isCompleted) FontWeight.Normal else FontWeight.Medium
                                )
                            }

                            IconButton(
                                onClick = { onDeleteGoal(goal.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = JarvisTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudioWaveformBar(rmsLevel: Float, isActive: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth(0.7f)
            .height(26.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val barCount = 18
        for (i in 0 until barCount) {
            val factor = if (isActive) {
                val wave = kotlin.math.sin((i.toDouble() / barCount) * Math.PI)
                ((rmsLevel * wave * 18) + 3).coerceIn(3.0, 24.0).dp
            } else {
                3.dp
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(factor)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isActive) JarvisCyan else JarvisSurfaceBorder)
            )
        }
    }
}

@Composable
fun TelemetryGrid(status: VivoDeviceStatus) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Battery Card
        TelemetryCard(
            modifier = Modifier.weight(1f),
            title = "BATTERY",
            value = "${status.batteryLevel}%",
            subtitle = if (status.isCharging) "Charging" else "Standby",
            icon = Icons.Default.BatteryChargingFull,
            accentColor = if (status.batteryLevel > 20) JarvisGreen else JarvisAmber
        )

        // Torch Card
        TelemetryCard(
            modifier = Modifier.weight(1f),
            title = "TORCH",
            value = if (status.isTorchOn) "ACTIVE" else "OFF",
            subtitle = "Camera Flash",
            icon = Icons.Default.FlashlightOn,
            accentColor = if (status.isTorchOn) JarvisCyan else JarvisTextSecondary
        )

        // Volume Card
        TelemetryCard(
            modifier = Modifier.weight(1f),
            title = "VOLUME",
            value = "${status.currentVolume}/${status.maxVolume}",
            subtitle = if (status.isMuted) "Muted" else "Media",
            icon = Icons.Default.VolumeUp,
            accentColor = JarvisBlue
        )
    }
}

@Composable
fun TelemetryCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(JarvisSurface)
            .border(1.dp, JarvisSurfaceBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = JarvisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = JarvisTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = subtitle,
                color = JarvisTextSecondary,
                fontSize = 10.sp
            )
        }
    }
}
