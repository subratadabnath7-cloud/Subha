package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HudThemeStyle
import com.example.data.local.StockPriceAlertEntity
import com.example.data.local.VoiceCommandHistoryEntity
import com.example.data.model.BrokerConnectionStatus
import com.example.data.model.FirestoreDailyGoal
import com.example.data.model.FirestoreReminder
import com.example.data.model.FirestoreSmartDevice
import com.example.data.model.FirestoreVoiceInteraction
import com.example.data.model.MqttBrokerConfig
import com.example.data.model.PendingSmartLockUnlock
import com.example.data.model.StockQuote
import com.example.data.model.ThermostatMode
import com.example.data.model.VivoDeviceStatus
import com.example.data.repository.MarketFeedStatus
import com.example.device.ContactMatch
import com.example.device.MediaPlaybackState
import com.example.device.VolumeDirection
import com.example.service.ConnectivityType
import com.example.service.DeviceSystemStatus
import com.example.service.LowBatteryWarningEvent
import com.example.service.ProactiveContextSnapshot
import com.example.service.ProactiveSuggestion
import com.example.service.StockPriceAlertEvent
import com.example.ui.PendingContactCommand
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.voice.SpeechRecognitionState
import com.example.voice.SupportedVoiceLanguage

/**
 * Translucent neon-styled Jetpack Compose overlay component serving as JARVIS's
 * futuristic tactical HUD visor over the active workspace.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FuturisticHudOverlay(
    visible: Boolean,
    isListening: Boolean,
    isSpeaking: Boolean,
    isProcessing: Boolean,
    isOnline: Boolean,
    rmsLevel: Float,
    speechRecognitionState: SpeechRecognitionState = SpeechRecognitionState.Idle,
    speechTranscript: String,
    streamingResponse: String?,
    statusNotice: String,
    selectedLanguage: String,
    deviceStatus: VivoDeviceStatus,
    pomodoroFormatted: String,
    isPomodoroRunning: Boolean,
    activeStock: StockQuote?,
    activeStockPriceHistory: List<Double> = emptyList(),
    watchList: List<StockQuote> = emptyList(),
    themeStyle: HudThemeStyle = HudThemeStyle.CYBER_CYAN,
    showEmaOverlay: Boolean = true,
    showScanLineOverlay: Boolean = true,
    marketFeedStatus: MarketFeedStatus = MarketFeedStatus(),
    isRefreshingMarket: Boolean = false,
    onRefreshMarket: () -> Unit = {},
    onSelectTicker: (String) -> Unit = {},
    onSelectTheme: (HudThemeStyle) -> Unit = {},
    recentCommands: List<VoiceCommandHistoryEntity> = emptyList(),
    onRepeatCommand: (VoiceCommandHistoryEntity) -> Unit = {},
    onTogglePinCommand: (VoiceCommandHistoryEntity) -> Unit = {},
    onClearHistory: () -> Unit = {},
    stockAlerts: List<StockPriceAlertEntity> = emptyList(),
    activeStockAlerts: List<StockPriceAlertEvent> = emptyList(),
    onDismissStockAlert: (Long) -> Unit = {},
    onDismissAllStockAlerts: () -> Unit = {},
    systemStatus: DeviceSystemStatus = DeviceSystemStatus(),
    lowBatteryWarning: LowBatteryWarningEvent? = null,
    onTogglePowerSave: () -> Unit = {},
    onDismissLowBatteryWarning: () -> Unit = {},
    firestoreGoals: List<FirestoreDailyGoal> = emptyList(),
    firestoreReminders: List<FirestoreReminder> = emptyList(),
    onToggleFirestoreGoal: (String, Boolean) -> Unit = { _, _ -> },
    pendingContactAction: PendingContactCommand? = null,
    onRequestContactsPermission: () -> Unit = {},
    onSelectContactCandidate: (ContactMatch) -> Unit = {},
    onDismissPendingContactAction: () -> Unit = {},
    mediaPlaybackState: MediaPlaybackState = MediaPlaybackState(),
    onMediaPlayPause: () -> Unit = {},
    onMediaNext: () -> Unit = {},
    onMediaPrevious: () -> Unit = {},
    onMediaVolumeDirection: (VolumeDirection) -> Unit = {},
    onMediaVolumeExact: (Int) -> Unit = {},
    proactiveSnapshot: ProactiveContextSnapshot = ProactiveContextSnapshot(),
    weatherSnapshot: WeatherBriefingSnapshot = WeatherBriefingSnapshot(isOnline = isOnline || systemStatus.isOnline),
    onExecuteProactiveSuggestion: (ProactiveSuggestion) -> Unit = {},
    activeHudPanel: HudPanelMode = HudPanelMode.OVERVIEW,
    lastGestureFeedback: String? = null,
    onSelectHudPanel: (HudPanelMode) -> Unit = {},
    onGestureSwipe: (HudSwipeDirection) -> Unit = {},
    onDismissTopNotification: () -> Unit = {},
    firestoreVoiceInteractions: List<FirestoreVoiceInteraction> = emptyList(),
    onReplayVoiceInteraction: (FirestoreVoiceInteraction) -> Unit = {},
    onSpeakVoiceInteraction: (FirestoreVoiceInteraction) -> Unit = {},
    isSensitiveDataLocked: Boolean = false,
    onUnlockSensitiveData: () -> Unit = {},
    onSelectLanguage: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    isFlashlightOn: Boolean = deviceStatus.isTorchOn,
    isBatterySaverActive: Boolean = false,
    onToggleFlashlightQuick: (() -> Unit)? = null,
    onOpenMapsQuick: (() -> Unit)? = null,
    onSetTimerQuick: ((Int) -> Unit)? = null,
    onWifiQuick: (() -> Unit)? = null,
    smartDevices: List<FirestoreSmartDevice> = emptyList(),
    mqttBrokerConfig: MqttBrokerConfig = MqttBrokerConfig(),
    mqttConnectionStatus: BrokerConnectionStatus = BrokerConnectionStatus.Disconnected,
    pendingSmartLockUnlock: PendingSmartLockUnlock? = null,
    smartHomeNotice: String? = null,
    onConnectMqttBroker: () -> Unit = {},
    onDisconnectMqttBroker: () -> Unit = {},
    onOpenMqttBrokerConfig: () -> Unit = {},
    onOpenAddSmartDevice: () -> Unit = {},
    onToggleSmartLight: (FirestoreSmartDevice, Boolean) -> Unit = { _, _ -> },
    onChangeSmartLightBrightness: (FirestoreSmartDevice, Int) -> Unit = { _, _ -> },
    onChangeThermostatTemp: (FirestoreSmartDevice, Double) -> Unit = { _, _ -> },
    onChangeThermostatMode: (FirestoreSmartDevice, ThermostatMode) -> Unit = { _, _ -> },
    onRequestSmartLockToggle: (FirestoreSmartDevice, Boolean) -> Unit = { _, _ -> },
    onDeleteSmartDevice: (String) -> Unit = {},
    onConfirmSmartLockUnlock: () -> Unit = {},
    onCancelSmartLockUnlock: () -> Unit = {},
    onMicToggle: () -> Unit,
    onQuickCommand: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)),
        modifier = modifier
    ) {
        BackHandler(enabled = visible) {
            onDismiss()
        }

        val transition = rememberInfiniteTransition(label = "HudOverlayReticle")
        val reticleRotation by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ReticleSweep"
        )

        val hudPulse = rememberHudPulseState(
            isActive = isListening || isProcessing || isSpeaking,
            isUrgent = lowBatteryWarning != null || activeStockAlerts.isNotEmpty(),
            label = "HudOverlayBreathing"
        )

        val activeNeonColor = when {
            isProcessing -> JarvisAmber
            isListening -> themeStyle.accentLight
            isSpeaking -> JarvisGreen
            else -> themeStyle.accentColor
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            themeStyle.secondaryColor.copy(alpha = 0.18f),
                            themeStyle.backgroundTint.copy(alpha = 0.86f),
                            Color(0xE802050C)
                        )
                    )
                )
                .pointerInput(Unit) { detectTapGestures { } }
                .testTag("futuristic_hud_overlay")
        ) {
            // 1. Translucent Neon Reticle, Grid, Corner Brackets & Laser Scanline Layer
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val gridStep = 48.dp.toPx()

                // Subtle holographic telemetry grid
                var x = gridStep
                while (x < w) {
                    drawLine(
                        color = themeStyle.accentColor.copy(alpha = 0.05f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f
                    )
                    x += gridStep
                }
                var y = gridStep
                while (y < h) {
                    drawLine(
                        color = themeStyle.accentColor.copy(alpha = 0.05f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                    y += gridStep
                }

                // Neon corner targeting brackets
                val margin = 16.dp.toPx()
                val bracketLen = 28.dp.toPx()
                val strokeW = 2.dp.toPx()
                val glowW = 6.dp.toPx()

                val corners = listOf(
                    // Top-Left
                    Pair(Offset(margin, margin), Pair(Offset(margin + bracketLen, margin), Offset(margin, margin + bracketLen))),
                    // Top-Right
                    Pair(Offset(w - margin, margin), Pair(Offset(w - margin - bracketLen, margin), Offset(w - margin, margin + bracketLen))),
                    // Bottom-Left
                    Pair(Offset(margin, h - margin), Pair(Offset(margin + bracketLen, h - margin), Offset(margin, h - margin - bracketLen))),
                    // Bottom-Right
                    Pair(Offset(w - margin, h - margin), Pair(Offset(w - margin - bracketLen, h - margin), Offset(w - margin, h - margin - bracketLen)))
                )

                corners.forEach { (origin, ends) ->
                    // Soft neon outer glow
                    drawLine(activeNeonColor.copy(alpha = 0.25f), origin, ends.first, strokeWidth = glowW, cap = StrokeCap.Round)
                    drawLine(activeNeonColor.copy(alpha = 0.25f), origin, ends.second, strokeWidth = glowW, cap = StrokeCap.Round)
                    // Sharp neon core
                    drawLine(activeNeonColor, origin, ends.first, strokeWidth = strokeW, cap = StrokeCap.Round)
                    drawLine(activeNeonColor, origin, ends.second, strokeWidth = strokeW, cap = StrokeCap.Round)
                }

                // Background orbital targeting arc behind the center core
                val center = Offset(w / 2f, h * 0.36f)
                val orbitRadius = (size.minDimension * 0.38f)
                rotate(degrees = reticleRotation, pivot = center) {
                    drawArc(
                        color = activeNeonColor.copy(alpha = 0.18f),
                        startAngle = 0f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(center.x - orbitRadius, center.y - orbitRadius),
                        size = androidx.compose.ui.geometry.Size(orbitRadius * 2f, orbitRadius * 2f),
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = activeNeonColor.copy(alpha = 0.18f),
                        startAngle = 180f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(center.x - orbitRadius, center.y - orbitRadius),
                        size = androidx.compose.ui.geometry.Size(orbitRadius * 2f, orbitRadius * 2f),
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 1b. Layered Futuristic Compose Canvas Scan-Line Animation Overlay
            HudScanLineOverlay(
                visible = showScanLineOverlay,
                themeStyle = themeStyle,
                isActiveMode = isListening || isProcessing || isSpeaking,
                isAlertMode = lowBatteryWarning != null || activeStockAlerts.isNotEmpty()
            )

            // 2. Interactive Translucent HUD Content
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Translucent Neon Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .hudAmbientGlow(
                            glowColor = activeNeonColor,
                            glowAlpha = hudPulse.glowAlpha,
                            cornerRadius = 14.dp,
                            breathingScale = 1f
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(themeStyle.surfaceTint.copy(alpha = 0.68f))
                        .border(1.dp, activeNeonColor.copy(alpha = hudPulse.borderAlpha), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .hudDotPulse(hudPulse)
                                .clip(CircleShape)
                                .background(activeNeonColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "J.A.R.V.I.S // HUD VISOR",
                                color = themeStyle.accentLight,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                            val netStatusTag = if (isOnline || systemStatus.isOnline) {
                                if (systemStatus.connectivityType != ConnectivityType.OFFLINE) {
                                    "ONLINE (${systemStatus.connectivityType.displayLabel})"
                                } else {
                                    "NEURAL LINK ONLINE"
                                }
                            } else {
                                "OFFLINE CORE"
                            }
                            Text(
                                text = "$netStatusTag • LANG: ${selectedLanguage.uppercase()}",
                                color = if (isOnline || systemStatus.isOnline) JarvisGreen else JarvisAmber,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_overlay_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Open HUD Palette Settings",
                                tint = themeStyle.accentLight
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_hud_overlay_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close HUD Overlay",
                                tint = themeStyle.accentLight
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (lowBatteryWarning != null) {
                    SwipeToDismissHudBanner(
                        onDismiss = onDismissLowBatteryWarning,
                        modifier = Modifier.testTag("overlay_swipe_dismiss_low_battery")
                    ) {
                        LowBatteryWarningBanner(
                            warning = lowBatteryWarning,
                            isPowerSaveActive = systemStatus.isPowerSaveMode,
                            onTogglePowerSave = onTogglePowerSave,
                            onDismiss = onDismissLowBatteryWarning
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                if (activeStockAlerts.isNotEmpty()) {
                    SwipeToDismissHudBanner(
                        onDismiss = onDismissAllStockAlerts,
                        modifier = Modifier.testTag("overlay_swipe_dismiss_stock_alerts")
                    ) {
                        StockHudAlertBanner(
                            alerts = activeStockAlerts,
                            onDismissAlert = onDismissStockAlert,
                            onDismissAll = onDismissAllStockAlerts
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (pendingContactAction != null) {
                    SwipeToDismissHudBanner(
                        onDismiss = onDismissPendingContactAction,
                        modifier = Modifier.testTag("overlay_swipe_dismiss_pending_contact")
                    ) {
                        PendingContactCommandBanner(
                            pendingCommand = pendingContactAction,
                            onRequestContactsPermission = onRequestContactsPermission,
                            onSelectCandidate = onSelectContactCandidate,
                            onDismiss = onDismissPendingContactAction
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                if (pendingSmartLockUnlock != null) {
                    SwipeToDismissHudBanner(
                        onDismiss = onCancelSmartLockUnlock,
                        modifier = Modifier.testTag("overlay_swipe_dismiss_smart_lock")
                    ) {
                        PendingSmartLockUnlockBanner(
                            pending = pendingSmartLockUnlock,
                            onConfirmUnlock = onConfirmSmartLockUnlock,
                            onCancel = onCancelSmartLockUnlock
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Floating Neon Telemetry Strips (Power, Connectivity, Torch, Focus)
                val effectiveBatteryPct = if (deviceStatus.batteryLevel != 100 && systemStatus.batteryPercentage == 100) {
                    deviceStatus.batteryLevel
                } else {
                    systemStatus.batteryPercentage
                }
                val effectiveOnline = isOnline || systemStatus.isOnline
                val netLabel = when {
                    !effectiveOnline -> "OFFLINE"
                    systemStatus.connectivityType != ConnectivityType.OFFLINE -> systemStatus.connectivityType.displayLabel
                    else -> "ONLINE"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudOverlayStatChip(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hud_overlay_battery_chip"),
                        icon = Icons.Default.BatteryChargingFull,
                        label = "POWER",
                        value = "$effectiveBatteryPct%",
                        accent = if (effectiveBatteryPct > 20) JarvisGreen else JarvisAmber
                    )
                    HudOverlayStatChip(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hud_overlay_connectivity_chip"),
                        icon = if (effectiveOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                        label = "NET",
                        value = netLabel,
                        accent = if (effectiveOnline) JarvisCyanLight else JarvisAmber
                    )
                    HudOverlayStatChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.FlashlightOn,
                        label = "TORCH",
                        value = if (deviceStatus.isTorchOn) "ON" else "OFF",
                        accent = if (deviceStatus.isTorchOn) JarvisCyanLight else JarvisTextSecondary
                    )
                    HudOverlayStatChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Timer,
                        label = "FOCUS",
                        value = if (isPomodoroRunning) pomodoroFormatted else "READY",
                        accent = if (isPomodoroRunning) JarvisAmber else JarvisCyan
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Central Neon Arc Reactor Touch Core with Ambient Breathing Halo
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .hudAmbientGlow(
                            glowColor = activeNeonColor,
                            glowAlpha = hudPulse.glowAlpha * 1.4f,
                            cornerRadius = 110.dp,
                            breathingScale = hudPulse.breathingScale
                        )
                        .clip(CircleShape)
                        .clickable { onMicToggle() }
                        .testTag("hud_overlay_arc_core"),
                    contentAlignment = Alignment.Center
                ) {
                    ArcReactorView(
                        reactorSize = 210.dp,
                        rmsLevel = rmsLevel,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        isThinking = isProcessing
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Active Status & Audio Gain Strip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Mic else Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = activeNeonColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isListening -> "VOICE INPUT CAPTURE ACTIVE"
                            isProcessing -> "PROCESSING NEURAL INFERENCE..."
                            isSpeaking -> "SYNTHESIZING VOCAL OUTPUT"
                            else -> "TAP CORE TO ISSUE COMMAND"
                        },
                        color = activeNeonColor,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Real-time STT Audio Visualization Waveform
                HudAudioWaveform(
                    rmsLevel = rmsLevel,
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isProcessing = isProcessing,
                    recognitionState = speechRecognitionState
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Quick Voice Language Switcher (English / Hindi / Bengali)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SupportedVoiceLanguage.entries.forEach { lang ->
                        val isLangSelected = selectedLanguage == lang.code
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isLangSelected) activeNeonColor.copy(alpha = 0.22f)
                                    else JarvisSurface.copy(alpha = 0.5f)
                                )
                                .border(
                                    1.dp,
                                    if (isLangSelected) activeNeonColor else themeStyle.accentColor.copy(alpha = 0.3f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectLanguage(lang.code) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("hud_overlay_lang_${lang.code}")
                        ) {
                            Text(
                                text = "${lang.code.uppercase()} (${lang.primaryLocaleTag})",
                                color = if (isLangSelected) themeStyle.accentLight else JarvisTextSecondary,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isLangSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Translucent Live Transcript & AI Transmission Box
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = themeStyle.surfaceTint.copy(alpha = 0.65f)
                    ),
                    border = BorderStroke(1.dp, activeNeonColor.copy(alpha = hudPulse.borderAlpha))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (isListening || speechTranscript.isNotBlank()) "LIVE VOICE STREAM" else "SYSTEM TELEMETRY NOTICE",
                            color = activeNeonColor,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                !streamingResponse.isNullOrBlank() -> streamingResponse
                                speechTranscript.isNotBlank() -> "\"$speechTranscript\""
                                isListening -> "Listening in ${SupportedVoiceLanguage.fromCode(selectedLanguage).displayLabel}..."
                                else -> statusNotice
                            },
                            color = JarvisTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val overlayNotificationCount =
                    (if (pendingSmartLockUnlock != null) 1 else 0) +
                        (if (lowBatteryWarning != null) 1 else 0) +
                        (if (activeStockAlerts.isNotEmpty()) 1 else 0) +
                        (if (pendingContactAction != null) 1 else 0) +
                        proactiveSnapshot.suggestions.size

                HudGestureControllerBar(
                    activePanel = activeHudPanel,
                    activeNotificationCount = overlayNotificationCount,
                    lastGestureFeedback = lastGestureFeedback,
                    onSelectPanel = onSelectHudPanel,
                    onSwipeGesture = onGestureSwipe,
                    onDismissTopNotification = onDismissTopNotification,
                    compact = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedContent(
                    targetState = activeHudPanel,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        (slideInHorizontally(animationSpec = tween(200)) { w -> if (forward) w / 4 else -w / 4 } + fadeIn(tween(160)))
                            .togetherWith(
                                slideOutHorizontally(animationSpec = tween(160)) { w -> if (forward) -w / 4 else w / 4 } + fadeOut(tween(120))
                            )
                    },
                    label = "OverlayPanelSwitch"
                ) { panel ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.BRIEFING_CONTEXT) {
                            // Compact Daily Briefing Strip (Weather + Tasks + Stock Alerts)
                            DailyBriefingOverlayStrip(
                                weather = weatherSnapshot.copy(
                                    isOnline = weatherSnapshot.isOnline || isOnline || systemStatus.isOnline
                                ),
                                goals = firestoreGoals,
                                reminders = firestoreReminders,
                                stockAlerts = stockAlerts,
                                activeHudAlerts = activeStockAlerts
                            )

                            if (proactiveSnapshot.suggestions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                ProactiveContextOverlayStrip(
                                    suggestions = proactiveSnapshot.suggestions,
                                    onExecuteTopSuggestion = onExecuteProactiveSuggestion
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.TASKS_COMMS) {
                            // Persistent Cloud Task Dashboard Summary in HUD Visor
                            TaskDashboardOverlaySummary(
                                goals = firestoreGoals,
                                reminders = firestoreReminders,
                                onToggleTopGoal = { goal -> onToggleFirestoreGoal(goal.id, !goal.isCompleted) }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.SMART_HOME) {
                            SmartHomeControlPanel(
                                devices = smartDevices,
                                brokerConfig = mqttBrokerConfig,
                                connectionStatus = mqttConnectionStatus,
                                smartHomeNotice = smartHomeNotice,
                                onConnectBroker = onConnectMqttBroker,
                                onDisconnectBroker = onDisconnectMqttBroker,
                                onOpenBrokerConfig = onOpenMqttBrokerConfig,
                                onOpenAddDevice = onOpenAddSmartDevice,
                                onToggleLight = onToggleSmartLight,
                                onChangeLightBrightness = onChangeSmartLightBrightness,
                                onChangeThermostatTemp = onChangeThermostatTemp,
                                onChangeThermostatMode = onChangeThermostatMode,
                                onRequestLockToggle = onRequestSmartLockToggle,
                                onDeleteDevice = onDeleteSmartDevice,
                                compact = true
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.MEDIA_FOCUS) {
                            // Hands-Free Media Playback Deck inside HUD Visor
                            MediaPlaybackControlCard(
                                mediaState = mediaPlaybackState,
                                onPlayPause = onMediaPlayPause,
                                onSkipPrevious = onMediaPrevious,
                                onSkipNext = onMediaNext,
                                onVolumeDirection = onMediaVolumeDirection,
                                onVolumeExact = onMediaVolumeExact,
                                compact = true
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.VOICE_HISTORY) {
                            if (isSensitiveDataLocked) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(themeStyle.surfaceTint.copy(alpha = 0.78f))
                                        .border(1.dp, JarvisAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                        .clickable { onUnlockSensitiveData() }
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                        .testTag("overlay_unlock_voice_history_btn"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "VOICE LOGS BIOMETRICALLY LOCKED",
                                        color = JarvisAmber,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "TAP TO UNLOCK",
                                        color = themeStyle.accentLight,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            } else {
                                VoiceInteractionOverlayStrip(
                                    interactions = firestoreVoiceInteractions,
                                    onReplayLatest = onReplayVoiceInteraction,
                                    onSpeakLatest = onSpeakVoiceInteraction
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (panel == HudPanelMode.OVERVIEW || panel == HudPanelMode.MARKETS) {
                            // Classic Blue <-> Stealth Mode Quick Theme Switcher
                            HudThemeModeSwitcher(
                                currentTheme = themeStyle,
                                onSelectTheme = onSelectTheme,
                                compact = true
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // HUD Theme Preset Swatches (persisted via DataStore)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HudThemeStyle.entries.forEach { style ->
                                    val isSelected = style == themeStyle
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isSelected) style.accentColor.copy(alpha = 0.22f) else JarvisSurface.copy(alpha = 0.5f))
                                            .border(
                                                width = 1.dp,
                                                color = if (isSelected) style.accentColor else style.accentColor.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .clickable { onSelectTheme(style) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("hud_theme_chip_${style.name.lowercase()}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(style.accentColor)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = style.displayName,
                                            color = if (isSelected) style.accentLight else JarvisTextSecondary,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            // Quick Ticker Selector & Real-time Stock Price Trend Line Chart inside Futuristic HUD
                            if (watchList.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    watchList.forEach { quote ->
                                        val isSelected = activeStock?.symbol == quote.symbol
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isSelected) themeStyle.accentColor.copy(alpha = 0.24f)
                                                    else JarvisSurface.copy(alpha = 0.5f)
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    color = if (isSelected) themeStyle.accentColor else themeStyle.accentColor.copy(alpha = 0.28f),
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .clickable { onSelectTicker(quote.symbol) }
                                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                                .testTag("hud_overlay_ticker_${quote.symbol.lowercase()}")
                                        ) {
                                            Text(
                                                text = quote.symbol,
                                                color = if (isSelected) themeStyle.accentLight else JarvisTextSecondary,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            if (activeStock != null || activeStockPriceHistory.size >= 2) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HudStockTrendChart(
                                    stockQuote = activeStock,
                                    priceHistory = activeStockPriceHistory,
                                    feedStatus = marketFeedStatus,
                                    isRefreshing = isRefreshingMarket,
                                    onRefresh = onRefreshMarket,
                                    compact = true,
                                    showEmaOverlay = showEmaOverlay
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                HudQuickActionsGrid(
                    isFlashlightOn = isFlashlightOn,
                    isBatterySaverActive = isBatterySaverActive,
                    onToggleFlashlight = {
                        onToggleFlashlightQuick?.invoke()
                            ?: onQuickCommand(if (isFlashlightOn) "Turn off flashlight" else "Turn on flashlight")
                    },
                    onOpenMaps = {
                        onOpenMapsQuick?.invoke() ?: onQuickCommand("Open Maps")
                    },
                    onSetTimer = { mins ->
                        onSetTimerQuick?.invoke(mins) ?: onQuickCommand("Set a timer for $mins minutes")
                    },
                    onWifiClick = {
                        onWifiQuick?.invoke() ?: onQuickCommand("Open Wi-Fi settings")
                    },
                    onAlarmClick = { onQuickCommand("Open Clock") },
                    onCalendarClick = { onQuickCommand("Open Calendar") },
                    onBatterySaverClick = {},
                    onSpeakBriefing = { onQuickCommand("Give me my daily briefing") },
                    compact = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Quick Holographic Neon Command Pills
                Text(
                    text = "INSTANT OVERLAY TRIGGERS",
                    color = themeStyle.accentLight.copy(alpha = 0.85f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                val overlayCommands = when (selectedLanguage) {
                    "hi" -> listOf("टॉर्च चालू करो", "बैटरी कितनी है?", "निफ्टी विश्लेषण", "25 मिनट का पोमोडोरो टाइमर लगाओ")
                    "bn" -> listOf("টর্চ জ্বালাও", "ব্যাটারি কত শতাংশ আছে?", "নিফটি বিশ্লেষণ", "২৫ মিনিটের ফোকাস টাইমার শুরু করো")
                    else -> listOf("Turn on flashlight", "Battery status", "Analyze NIFTY50 stock", "Start 25 min focus")
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    overlayCommands.forEachIndexed { index, cmd ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(themeStyle.accentColor.copy(alpha = 0.14f))
                                .border(1.dp, themeStyle.accentColor.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                                .clickable { onQuickCommand(cmd) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("hud_overlay_quick_cmd_$index")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = themeStyle.accentLight,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = cmd,
                                color = JarvisTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (recentCommands.isNotEmpty() && !isSensitiveDataLocked) {
                    Spacer(modifier = Modifier.height(14.dp))
                    RecentCommandsCard(
                        commands = recentCommands,
                        accentColor = activeNeonColor,
                        compact = true,
                        onRepeatCommand = onRepeatCommand,
                        onTogglePin = onTogglePinCommand,
                        onClearAll = onClearHistory
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HudOverlayStatChip(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(JarvisSurface.copy(alpha = 0.55f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = JarvisTextPrimary,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            color = JarvisTextSecondary,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}
