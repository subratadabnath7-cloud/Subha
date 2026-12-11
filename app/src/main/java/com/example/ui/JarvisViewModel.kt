package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.JarvisAction
import com.example.ai.JarvisBrain
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.DailyGoalEntity
import com.example.data.local.DictionaryMappingEntity
import com.example.data.local.HudPreferences
import com.example.data.local.HudPreferencesManager
import com.example.data.local.HudThemeStyle
import com.example.data.local.LongTermMemoryEntity
import com.example.data.local.OfflineCommandEntity
import com.example.data.local.StockPriceAlertEntity
import com.example.data.local.UserPreferenceEntity
import com.example.data.local.VoiceCommandHistoryEntity
import com.example.data.model.BrokerConnectionStatus
import com.example.data.model.ChatMessage
import com.example.data.model.FirestoreDailyGoal
import com.example.data.model.FirestoreReminder
import com.example.data.model.FirestoreSmartDevice
import com.example.data.model.FirestoreVoiceInteraction
import com.example.data.model.JarvisMemory
import com.example.data.model.MarketIndicator
import com.example.data.model.MqttBrokerConfig
import com.example.data.model.OptionChain
import com.example.data.model.PendingSmartLockUnlock
import com.example.data.model.SearchWebResult
import com.example.data.model.SmartHomeTelemetryMessage
import com.example.data.model.StockIntelligenceReport
import com.example.data.model.StockQuote
import com.example.data.model.ThermostatMode
import com.example.data.model.UserProfile
import com.example.data.model.VivoDeviceStatus
import com.example.data.repository.CachedMarketSnapshot
import com.example.data.repository.DailyGoalRepository
import com.example.data.repository.JarvisRepository
import com.example.data.repository.LocalMemoryRepository
import com.example.data.repository.MarketCacheRepository
import com.example.data.repository.MarketFeedStatus
import com.example.data.repository.OfflineCommandRepository
import com.example.data.repository.StockIntelligenceRepository
import com.example.data.repository.TaskDashboardRepository
import com.example.data.repository.VoiceCommandHistoryRepository
import com.example.data.repository.VoiceInteractionFirestoreRepository
import com.example.voice.SpeechRecognitionState
import com.example.device.BatteryDrainMonitor
import com.example.device.ContactCommandType
import com.example.device.ContactLookupResult
import com.example.device.ContactManager
import com.example.device.ContactMatch
import com.example.device.FlashlightManager
import com.example.device.JarvisHapticCue
import com.example.device.JarvisHapticManager
import com.example.device.KnownApp
import com.example.device.MediaPlaybackState
import com.example.device.NetworkMonitor
import com.example.device.PomodoroTimerManager
import com.example.device.SettingType
import com.example.device.SystemIntentExecution
import com.example.device.VivoDeviceManager
import com.example.device.VolumeDirection
import androidx.fragment.app.FragmentActivity
import com.example.search.WebSearchService
import com.example.security.BiometricAuthManager
import com.example.security.BiometricAuthPurpose
import com.example.security.BiometricCapabilityStatus
import com.example.service.DailyBriefingService
import com.example.service.DeviceSystemStatus
import com.example.service.GeminiBriefingUiState
import com.example.service.LowBatteryWarningEvent
import com.example.service.NewsHeadlineItem
import com.example.service.ProactiveContextService
import com.example.service.ProactiveContextSnapshot
import com.example.service.ProactiveSuggestion
import com.example.service.ProactiveSuggestionType
import com.example.service.StockPriceAlertEvent
import com.example.service.StockPriceMonitorService
import com.example.service.SystemStatusMonitorService
import com.example.service.ThresholdDirection
import com.example.smarthome.SmartHomeActionResult
import com.example.smarthome.SmartHomeManager
import com.example.ui.components.HudPanelMode
import com.example.ui.components.HudSwipeDirection
import com.example.ui.components.WeatherBriefingSnapshot
import com.example.ui.components.buildDailyBriefingSpeechText
import com.example.voice.HeyJarvisWakeWordDetector
import com.example.voice.JarvisTtsManager
import com.example.voice.SpeechManager
import com.example.voice.SupportedVoiceLanguage
import com.example.voice.VoiceInteractionBridge
import com.example.voice.VoiceProfile
import com.example.voice.WakeWordState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class JarvisTab {
    HUD, CHAT, MEMORY, VIVO_CONTROL, SEARCH
}

sealed interface VoiceGeminiRouteState {
    object Idle : VoiceGeminiRouteState
    data class RoutingToGemini(
        val transcript: String,
        val language: SupportedVoiceLanguage,
        val confidence: Float
    ) : VoiceGeminiRouteState
    data class StreamingResponse(
        val transcript: String,
        val language: SupportedVoiceLanguage,
        val partialResponse: String
    ) : VoiceGeminiRouteState
    data class Completed(
        val transcript: String,
        val language: SupportedVoiceLanguage,
        val category: String
    ) : VoiceGeminiRouteState
    data class Error(val message: String) : VoiceGeminiRouteState
}

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = JarvisRepository(application)
    val taskDashboardRepo = TaskDashboardRepository(application)
    val deviceManager = VivoDeviceManager(application)
    val contactManager = ContactManager(application)
    val speechManager = SpeechManager(application)
    val wakeWordDetector = HeyJarvisWakeWordDetector(application)
    val ttsManager = JarvisTtsManager(application)
    val flashlightManager = FlashlightManager(application)
    val offlineRepo = OfflineCommandRepository(application, flashlightManager, deviceManager)
    val dailyGoalRepo = DailyGoalRepository(application)
    val batteryMonitor = BatteryDrainMonitor(application)
    val pomodoroManager = PomodoroTimerManager(application)
    val networkMonitor = NetworkMonitor(application)
    val systemStatusMonitor = SystemStatusMonitorService(application)
    val proactiveContextService = ProactiveContextService(application)
    val dailyBriefingService = DailyBriefingService(application)

    val marketCacheRepo = MarketCacheRepository(application)
    val stockRepo = StockIntelligenceRepository(marketCacheRepository = marketCacheRepo)
    val stockPriceMonitor = StockPriceMonitorService(application, stockRepo)
    val hudPreferencesManager = HudPreferencesManager(application)
    val historyRepo = VoiceCommandHistoryRepository(application)
    val localMemoryRepo = LocalMemoryRepository(application)
    val voiceInteractionFirestoreRepo = VoiceInteractionFirestoreRepository(application)
    val biometricAuthManager = BiometricAuthManager(application)
    val hapticManager = JarvisHapticManager(application)
    val smartHomeManager = SmartHomeManager(application)

    val smartDevices: StateFlow<List<FirestoreSmartDevice>> = smartHomeManager.devices
    val mqttBrokerConfig: StateFlow<MqttBrokerConfig> = smartHomeManager.brokerConfig
    val mqttConnectionStatus: StateFlow<BrokerConnectionStatus> = smartHomeManager.connectionStatus
    val pendingSmartLockUnlock: StateFlow<PendingSmartLockUnlock?> = smartHomeManager.pendingUnlockConfirmation
    val smartHomeNotice: StateFlow<String?> = smartHomeManager.lastTelemetryNotice
    val lastSmartHomeCommand: StateFlow<SmartHomeTelemetryMessage?> = smartHomeManager.lastPublishedCommand

    val hudPreferences: StateFlow<HudPreferences> = hudPreferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, HudPreferences())

    // Biometric Security Vault State
    private val _biometricCapability = MutableStateFlow(biometricAuthManager.checkCapability())
    val biometricCapability: StateFlow<BiometricCapabilityStatus> = _biometricCapability.asStateFlow()

    private val _isHudSessionAuthenticated = MutableStateFlow(false)
    private val _isSensitiveDataSessionAuthenticated = MutableStateFlow(false)

    private val _isBiometricPromptActive = MutableStateFlow(false)
    val isBiometricPromptActive: StateFlow<Boolean> = _isBiometricPromptActive.asStateFlow()

    private val _biometricAuthError = MutableStateFlow<String?>(null)
    val biometricAuthError: StateFlow<String?> = _biometricAuthError.asStateFlow()

    val isHudLocked: StateFlow<Boolean> = combine(
        hudPreferences,
        _isHudSessionAuthenticated
    ) { prefs, authenticated ->
        prefs.biometricHudLockEnabled && !authenticated
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isSensitiveDataLocked: StateFlow<Boolean> = combine(
        hudPreferences,
        _isSensitiveDataSessionAuthenticated
    ) { prefs, authenticated ->
        (prefs.biometricHudLockEnabled || prefs.biometricSensitiveDataLockEnabled) && !authenticated
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val searchService = WebSearchService()
    private val brain = JarvisBrain(deviceManager, searchService, offlineRepo, stockRepo)

    // Stock Intelligence Engine & Price Threshold Monitor
    val stockWatchList: StateFlow<List<StockQuote>> = stockRepo.watchList
    val selectedStock: StateFlow<StockQuote?> = stockRepo.selectedStock
    val selectedStockReport: StateFlow<StockIntelligenceReport?> = stockRepo.selectedStockReport
    val selectedStockPriceTrend: StateFlow<List<Double>> = stockRepo.selectedPriceTrend
    val marketFeedStatus: StateFlow<MarketFeedStatus> = stockRepo.marketFeedStatus
    val isRefreshingMarket: StateFlow<Boolean> = stockRepo.isRefreshingMarket
    val cachedMarketSnapshots: StateFlow<List<CachedMarketSnapshot>> = marketCacheRepo.cachedQuotesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val stockPriceAlerts: StateFlow<List<StockPriceAlertEntity>> = stockPriceMonitor.allAlerts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activeHudStockAlerts: StateFlow<List<StockPriceAlertEvent>> = stockPriceMonitor.activeHudAlerts
    val isStockMonitoringActive: StateFlow<Boolean> = stockPriceMonitor.isMonitoring

    fun selectStock(symbol: String) {
        stockRepo.selectStock(symbol)
        viewModelScope.launch {
            hudPreferencesManager.saveSelectedTicker(symbol)
        }
    }

    fun togglePinnedTicker(symbol: String) {
        viewModelScope.launch {
            hudPreferencesManager.togglePinnedTicker(symbol)
        }
    }

    fun setHudThemeStyle(style: HudThemeStyle) {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            hudPreferencesManager.saveThemeStyle(style)
            _statusNotice.value = "HUD theme set to ${style.displayName}"
        }
    }

    fun toggleClassicStealthTheme() {
        val next = if (hudPreferences.value.themeStyle.isStealthMode) {
            HudThemeStyle.CLASSIC_BLUE
        } else {
            HudThemeStyle.STEALTH_MODE
        }
        setHudThemeStyle(next)
    }

    fun setShowEmaOverlay(showEma: Boolean) {
        viewModelScope.launch {
            hudPreferencesManager.saveShowEmaOverlay(showEma)
        }
    }

    fun setShowScanLineOverlay(enabled: Boolean) {
        viewModelScope.launch {
            hudPreferencesManager.saveShowScanLineOverlay(enabled)
            _statusNotice.value = if (enabled) {
                "HUD Canvas scan-line overlay active"
            } else {
                "HUD Canvas scan-line overlay hidden"
            }
        }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        hapticManager.setEnabled(enabled)
        if (enabled) {
            hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        }
        viewModelScope.launch {
            hudPreferencesManager.saveHapticFeedbackEnabled(enabled)
        }
        _statusNotice.value = if (enabled) {
            "Haptic command cues enabled"
        } else {
            "Haptic command cues muted"
        }
    }

    fun setLowBatteryNotificationEnabled(enabled: Boolean) {
        systemStatusMonitor.setLowBatteryNotificationsEnabled(enabled)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            hudPreferencesManager.saveLowBatteryNotificationEnabled(enabled)
        }
        _statusNotice.value = if (enabled) {
            "Low battery (<20%) alert notifications enabled"
        } else {
            "Low battery alert notifications muted"
        }
    }

    fun resetHudPreferences() {
        viewModelScope.launch {
            hudPreferencesManager.resetDefaults()
            hapticManager.setEnabled(true)
            systemStatusMonitor.setLowBatteryNotificationsEnabled(true)
            _isHudSessionAuthenticated.value = false
            _isSensitiveDataSessionAuthenticated.value = false
            _statusNotice.value = "HUD palette & display preferences reset to defaults"
        }
    }

    // BiometricPrompt Security Controls
    fun refreshBiometricCapability() {
        _biometricCapability.value = biometricAuthManager.checkCapability()
    }

    fun clearBiometricError() {
        _biometricAuthError.value = null
    }

    fun authenticateWithBiometric(
        activity: FragmentActivity?,
        purpose: BiometricAuthPurpose,
        onVerified: () -> Unit = {}
    ) {
        refreshBiometricCapability()
        if (activity == null) {
            _biometricAuthError.value = "Biometric prompt requires an active FragmentActivity host."
            return
        }
        if (_isBiometricPromptActive.value) return

        _biometricAuthError.value = null
        _isBiometricPromptActive.value = true

        biometricAuthManager.authenticate(
            activity = activity,
            purpose = purpose,
            onSuccess = { method ->
                _isBiometricPromptActive.value = false
                _biometricAuthError.value = null
                _isHudSessionAuthenticated.value = true
                _isSensitiveDataSessionAuthenticated.value = true
                hapticManager.perform(JarvisHapticCue.BIOMETRIC_UNLOCK)
                _statusNotice.value = "Identity verified via ${method.displayLabel}"
                onVerified()
            },
            onError = { message, isCancellation ->
                _isBiometricPromptActive.value = false
                if (!isCancellation) {
                    _biometricAuthError.value = message
                    _statusNotice.value = message
                }
            },
            onFailedAttempt = {
                _biometricAuthError.value = "Biometric not recognized. Please try again."
            }
        )
    }

    fun requestToggleBiometricHudLock(activity: FragmentActivity?, enabled: Boolean) {
        if (enabled == hudPreferences.value.biometricHudLockEnabled) return
        refreshBiometricCapability()
        if (activity == null) {
            setBiometricHudLockDirect(enabled)
            return
        }
        authenticateWithBiometric(
            activity = activity,
            purpose = BiometricAuthPurpose.SECURITY_SETTINGS,
            onVerified = {
                setBiometricHudLockDirect(enabled)
            }
        )
    }

    fun requestToggleBiometricSensitiveLock(activity: FragmentActivity?, enabled: Boolean) {
        if (enabled == hudPreferences.value.biometricSensitiveDataLockEnabled) return
        refreshBiometricCapability()
        if (activity == null) {
            setBiometricSensitiveLockDirect(enabled)
            return
        }
        authenticateWithBiometric(
            activity = activity,
            purpose = BiometricAuthPurpose.SECURITY_SETTINGS,
            onVerified = {
                setBiometricSensitiveLockDirect(enabled)
            }
        )
    }

    fun setBiometricHudLockDirect(enabled: Boolean) {
        viewModelScope.launch {
            hudPreferencesManager.saveBiometricHudLockEnabled(enabled)
            _isHudSessionAuthenticated.value = enabled
            if (enabled) {
                _isSensitiveDataSessionAuthenticated.value = true
            }
            _statusNotice.value = if (enabled) {
                "Biometric HUD Lock armed"
            } else {
                "Biometric HUD Lock disarmed"
            }
        }
    }

    fun setBiometricSensitiveLockDirect(enabled: Boolean) {
        viewModelScope.launch {
            hudPreferencesManager.saveBiometricSensitiveDataLockEnabled(enabled)
            _isSensitiveDataSessionAuthenticated.value = enabled
            _statusNotice.value = if (enabled) {
                "Sensitive Data Vault protection enabled"
            } else {
                "Sensitive Data Vault protection disabled"
            }
        }
    }

    fun lockSecurityVault() {
        _isHudSessionAuthenticated.value = false
        _isSensitiveDataSessionAuthenticated.value = false
        _biometricAuthError.value = null
        if (_isHudOverlayVisible.value) {
            _isHudOverlayVisible.value = false
        }
        _statusNotice.value = "JARVIS biometric vault locked"
    }

    fun relockOnBackground() {
        if (_isBiometricPromptActive.value) return
        val prefs = hudPreferences.value
        if (prefs.biometricHudLockEnabled || prefs.biometricSensitiveDataLockEnabled) {
            _isHudSessionAuthenticated.value = false
            _isSensitiveDataSessionAuthenticated.value = false
        }
    }
    fun getStockIndicators(symbol: String): List<MarketIndicator> = stockRepo.getTechnicalIndicators(symbol)
    fun getStockOptionChain(symbol: String): OptionChain = stockRepo.getOptionChain(symbol)
    fun getStockReport(symbol: String): StockIntelligenceReport = stockRepo.getStockReport(symbol)
    fun simulateStockTick() = stockRepo.simulateMarketTick()
    fun refreshMarketData(symbol: String? = null) {
        viewModelScope.launch {
            if (symbol != null) {
                stockRepo.refreshStock(symbol)
            } else {
                stockRepo.refreshActiveMarketFeed()
            }
            stockPriceMonitor.evaluatePrices(stockRepo.watchList.value)
        }
    }

    fun addStockPriceAlert(symbol: String, thresholdPrice: Double, direction: ThresholdDirection) {
        viewModelScope.launch {
            val id = stockPriceMonitor.addAlert(symbol, thresholdPrice, direction)
            if (id > 0L) {
                _statusNotice.value = "Alert armed: $symbol ${direction.symbolText} $thresholdPrice"
                stockPriceMonitor.evaluatePrices(stockRepo.watchList.value)
            }
        }
    }

    fun toggleStockAlertEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            stockPriceMonitor.setAlertEnabled(id, enabled)
            if (enabled) {
                stockPriceMonitor.evaluatePrices(stockRepo.watchList.value)
            }
        }
    }

    fun rearmStockAlert(id: Long) {
        viewModelScope.launch {
            stockPriceMonitor.rearmAlert(id)
            stockPriceMonitor.evaluatePrices(stockRepo.watchList.value)
        }
    }

    fun deleteStockAlert(id: Long) {
        viewModelScope.launch {
            stockPriceMonitor.deleteAlert(id)
        }
    }

    fun dismissHudStockAlert(alertId: Long) {
        stockPriceMonitor.dismissHudAlert(alertId)
    }

    fun dismissAllHudStockAlerts() {
        stockPriceMonitor.dismissAllHudAlerts()
    }

    fun checkStockAlertsNow() {
        viewModelScope.launch {
            val triggered = stockPriceMonitor.checkNow()
            if (triggered.isNotEmpty()) {
                _statusNotice.value = triggered.first().message
            } else {
                _statusNotice.value = "Stock thresholds checked — no crossings detected"
            }
        }
    }

    val deviceStatus: StateFlow<VivoDeviceStatus> = deviceManager.deviceStatus
    val isFlashlightOn: StateFlow<Boolean> = flashlightManager.isFlashlightOn
    val mediaPlaybackState: StateFlow<MediaPlaybackState> = deviceManager.mediaPlaybackState
    val recentIntentExecutions: StateFlow<List<SystemIntentExecution>> = deviceManager.recentIntentExecutions
    val isListening: StateFlow<Boolean> = speechManager.isListening
    val rmsLevel: StateFlow<Float> = speechManager.rmsLevel
    val speechTranscript: StateFlow<String> = speechManager.speechTranscript
    val speechRecognitionState: StateFlow<SpeechRecognitionState> = speechManager.recognitionState
    val isSpeaking: StateFlow<Boolean> = ttsManager.isSpeaking
    val isTtsMuted: StateFlow<Boolean> = ttsManager.isMuted

    // Network, Battery & System Status Telemetry
    val systemStatus: StateFlow<DeviceSystemStatus> = systemStatusMonitor.systemStatus
    val lowBatteryWarning: StateFlow<LowBatteryWarningEvent?> = systemStatusMonitor.activeLowBatteryWarning
    val proactiveContext: StateFlow<ProactiveContextSnapshot> = proactiveContextService.snapshot
    val briefingWeather: StateFlow<WeatherBriefingSnapshot> = dailyBriefingService.weatherSnapshot
    val briefingHeadlines: StateFlow<List<NewsHeadlineItem>> = dailyBriefingService.newsHeadlines
    val geminiBriefingState: StateFlow<GeminiBriefingUiState> = dailyBriefingService.briefingState
    val isOnline: StateFlow<Boolean> = networkMonitor.isConnected
    val isBatterySaverActive: StateFlow<Boolean> = batteryMonitor.isBatterySaverActive
    val isLowBatteryWarning: StateFlow<Boolean> = batteryMonitor.isLowBatteryWarning
    val batteryDrainPattern: StateFlow<String> = batteryMonitor.drainPatternDescription

    // Pomodoro Focus Engine
    val pomodoroSecondsRemaining: StateFlow<Int> = pomodoroManager.secondsRemaining
    val pomodoroTotalSeconds: StateFlow<Int> = pomodoroManager.totalSeconds
    val isPomodoroRunning: StateFlow<Boolean> = pomodoroManager.isRunning
    val isPomodoroSilenced: StateFlow<Boolean> = pomodoroManager.isNotificationSilenced

    // Voice Personality Engine
    val ttsProfile: StateFlow<VoiceProfile> = ttsManager.currentProfile
    val ttsPitch: StateFlow<Float> = ttsManager.customPitch
    val ttsRate: StateFlow<Float> = ttsManager.customRate

    private val _currentTab = MutableStateFlow(JarvisTab.HUD)
    val currentTab: StateFlow<JarvisTab> = _currentTab.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("en") // "en", "hi", "bn"
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _streamingResponse = MutableStateFlow<String?>(null)
    val streamingResponse: StateFlow<String?> = _streamingResponse.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _voiceGeminiRouteState = MutableStateFlow<VoiceGeminiRouteState>(VoiceGeminiRouteState.Idle)
    val voiceGeminiRouteState: StateFlow<VoiceGeminiRouteState> = _voiceGeminiRouteState.asStateFlow()

    val wakeWordState: StateFlow<WakeWordState> = wakeWordDetector.wakeWordState
    val wakeWordDetectionCount: StateFlow<Int> = wakeWordDetector.detectionCount
    val lastWakePhrase: StateFlow<String?> = wakeWordDetector.lastDetectedPhrase

    private val _isSystemAssistantActive = MutableStateFlow(
        VoiceInteractionBridge.isAssistantRoleHeld(application)
    )
    val isSystemAssistantActive: StateFlow<Boolean> = _isSystemAssistantActive.asStateFlow()

    private val _statusNotice = MutableStateFlow("Jarvis Neural Link Online")
    val statusNotice: StateFlow<String> = _statusNotice.asStateFlow()

    private val _lastQuickActionFeedback = MutableStateFlow<String?>(null)
    val lastQuickActionFeedback: StateFlow<String?> = _lastQuickActionFeedback.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchWebResult>>(emptyList())
    val searchResults: StateFlow<List<SearchWebResult>> = _searchResults.asStateFlow()

    private val _isHudOverlayVisible = MutableStateFlow(false)
    val isHudOverlayVisible: StateFlow<Boolean> = _isHudOverlayVisible.asStateFlow()

    private val _activeHudPanel = MutableStateFlow(HudPanelMode.OVERVIEW)
    val activeHudPanel: StateFlow<HudPanelMode> = _activeHudPanel.asStateFlow()

    private val _lastGestureFeedback = MutableStateFlow<String?>(null)
    val lastGestureFeedback: StateFlow<String?> = _lastGestureFeedback.asStateFlow()

    private val _hasContactsPermission = MutableStateFlow(contactManager.hasReadContactsPermission())
    val hasContactsPermission: StateFlow<Boolean> = _hasContactsPermission.asStateFlow()

    private val _pendingContactAction = MutableStateFlow<PendingContactCommand?>(null)
    val pendingContactAction: StateFlow<PendingContactCommand?> = _pendingContactAction.asStateFlow()

    fun toggleHudOverlay() {
        val next = !_isHudOverlayVisible.value
        _isHudOverlayVisible.value = next
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            hudPreferencesManager.saveHudOverlayOpen(next)
        }
    }

    fun setHudOverlayVisible(visible: Boolean) {
        if (_isHudOverlayVisible.value != visible) {
            hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        }
        _isHudOverlayVisible.value = visible
        viewModelScope.launch {
            hudPreferencesManager.saveHudOverlayOpen(visible)
        }
    }

    fun selectHudPanel(panel: HudPanelMode) {
        _activeHudPanel.value = panel
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        val feedback = "Panel: ${panel.displayName}"
        _lastGestureFeedback.value = feedback
        _statusNotice.value = feedback
    }

    fun cycleHudPanel(forward: Boolean) {
        val nextPanel = if (forward) _activeHudPanel.value.next() else _activeHudPanel.value.previous()
        _activeHudPanel.value = nextPanel
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        val arrow = if (forward) "→" else "←"
        val feedback = "$arrow ${nextPanel.displayName}"
        _lastGestureFeedback.value = feedback
        _statusNotice.value = "HUD Panel: ${nextPanel.displayName}"
    }

    fun dismissTopHudNotification(): Boolean {
        val dismissedLabel = when {
            pendingSmartLockUnlock.value != null -> {
                cancelPendingSmartLockUnlock()
                "Cancelled smart lock unlock prompt"
            }
            lowBatteryWarning.value != null -> {
                dismissLowBatteryWarning()
                "Dismissed low battery warning"
            }
            activeHudStockAlerts.value.isNotEmpty() -> {
                val topAlert = activeHudStockAlerts.value.first()
                dismissHudStockAlert(topAlert.alertId)
                "Dismissed ${topAlert.symbol} stock alert"
            }
            _pendingContactAction.value != null -> {
                dismissPendingContactAction()
                "Dismissed contact action prompt"
            }
            proactiveContext.value.suggestions.isNotEmpty() -> {
                val topSuggestion = proactiveContext.value.suggestions.first()
                dismissProactiveSuggestion(topSuggestion.id)
                "Dismissed suggestion: ${topSuggestion.title}"
            }
            else -> null
        }

        return if (dismissedLabel != null) {
            hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
            _lastGestureFeedback.value = "↓ $dismissedLabel"
            _statusNotice.value = dismissedLabel
            true
        } else {
            _lastGestureFeedback.value = "No active HUD alerts to dismiss"
            false
        }
    }

    fun handleHudTouchGesture(direction: HudSwipeDirection) {
        when (direction) {
            HudSwipeDirection.LEFT -> cycleHudPanel(forward = true)
            HudSwipeDirection.RIGHT -> cycleHudPanel(forward = false)
            HudSwipeDirection.DOWN -> {
                val dismissed = dismissTopHudNotification()
                if (!dismissed && _isHudOverlayVisible.value) {
                    setHudOverlayVisible(false)
                    _lastGestureFeedback.value = "↓ Visor minimized"
                    _statusNotice.value = "HUD Visor minimized"
                }
            }
            HudSwipeDirection.UP -> {
                if (!_isHudOverlayVisible.value) {
                    setHudOverlayVisible(true)
                    _lastGestureFeedback.value = "↑ HUD Visor engaged"
                    _statusNotice.value = "HUD Visor engaged"
                } else {
                    cycleHudPanel(forward = true)
                }
            }
        }
    }

    private val _isTaskDashboardSyncing = MutableStateFlow(false)
    val isTaskDashboardSyncing: StateFlow<Boolean> = _isTaskDashboardSyncing.asStateFlow()

    private val _taskDashboardError = MutableStateFlow<String?>(null)
    val taskDashboardError: StateFlow<String?> = _taskDashboardError.asStateFlow()

    private val _isVoiceHistorySyncing = MutableStateFlow(false)
    val isVoiceHistorySyncing: StateFlow<Boolean> = _isVoiceHistorySyncing.asStateFlow()

    private val _voiceHistoryError = MutableStateFlow<String?>(null)
    val voiceHistoryError: StateFlow<String?> = _voiceHistoryError.asStateFlow()

    private val authUidFlow = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.uid)
        }
        Firebase.auth.addAuthStateListener(listener)
        trySend(Firebase.auth.currentUser?.uid)
        awaitClose { Firebase.auth.removeAuthStateListener(listener) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val firestoreDailyGoals: StateFlow<List<FirestoreDailyGoal>> = authUidFlow
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList())
            } else {
                taskDashboardRepo.observeDailyGoals(uid)
                    .catch { err ->
                        _taskDashboardError.value = err.localizedMessage ?: "Failed to sync daily goals"
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val firestoreReminders: StateFlow<List<FirestoreReminder>> = authUidFlow
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList())
            } else {
                taskDashboardRepo.observeReminders(uid)
                    .catch { err ->
                        _taskDashboardError.value = err.localizedMessage ?: "Failed to sync reminders"
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val firestoreVoiceInteractions: StateFlow<List<FirestoreVoiceInteraction>> = authUidFlow
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList())
            } else {
                voiceInteractionFirestoreRepo.observeVoiceInteractions(uid)
                    .catch { err ->
                        _voiceHistoryError.value = err.localizedMessage ?: "Failed to sync voice interaction history"
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Room Database Streams for Conversation History, Long-Term Memories & User Preferences
    val localConversationHistory: StateFlow<List<ConversationTurnEntity>> = localMemoryRepo.conversationHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localLongTermMemories: StateFlow<List<LongTermMemoryEntity>> = localMemoryRepo.longTermMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localUserPreferences: StateFlow<List<UserPreferenceEntity>> = localMemoryRepo.userPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Realtime observed data streams from Firestore merged with Room Long-Term Memory Core
    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile()
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val memories: StateFlow<List<JarvisMemory>> = combine(
        repository.observeMemories().catch { emit(emptyList()) },
        localLongTermMemories
    ) { cloudMemories, localEntities ->
        val merged = LinkedHashMap<String, JarvisMemory>()
        for (mem in cloudMemories) {
            merged["${mem.key.trim().lowercase()}|${mem.fact.trim().lowercase()}"] = mem
        }
        for (entity in localEntities) {
            val compositeKey = "${entity.memoryKey.trim().lowercase()}|${entity.fact.trim().lowercase()}"
            if (!merged.containsKey(compositeKey)) {
                merged[compositeKey] = JarvisMemory(
                    id = entity.cloudMemoryId.ifBlank { "room_${entity.id}" },
                    userId = "local",
                    key = entity.memoryKey,
                    fact = entity.fact,
                    category = entity.category
                )
            }
        }
        merged.values.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessage>> = combine(
        repository.observeChatMessages().catch { emit(emptyList()) },
        localConversationHistory
    ) { cloudMessages, localTurns ->
        if (cloudMessages.isNotEmpty()) {
            cloudMessages
        } else {
            localTurns.map { turn ->
                ChatMessage(
                    id = "room_turn_${turn.id}",
                    userId = turn.userId,
                    role = turn.role,
                    content = turn.content,
                    language = turn.language,
                    commandType = turn.commandType
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Room Database Streams for Offline Commands & Daily Goals
    val todayGoals: StateFlow<List<DailyGoalEntity>> = dailyGoalRepo.todayGoals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allOfflineCommands: StateFlow<List<OfflineCommandEntity>> = offlineRepo.allCommands
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDictionaryMappings: StateFlow<List<DictionaryMappingEntity>> = offlineRepo.allDictionaryMappings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentVoiceCommands: StateFlow<List<VoiceCommandHistoryEntity>> = historyRepo.recentCommands
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        speechManager.setLanguage(_selectedLanguage.value)
        wakeWordDetector.setLanguage(_selectedLanguage.value)
        wakeWordDetector.onWakeWordDetected = { match ->
            onWakeWordTriggered(
                matchedPhrase = match.matchedPhrase,
                inlineCommand = match.remainingCommand.takeIf { it.isNotBlank() },
                languageCode = match.detectedLanguage.code
            )
        }
        speechManager.onResultListener = { recognizedText ->
            processVoiceCommand(
                transcript = recognizedText,
                confidence = speechManager.lastConfidence.value
            )
            wakeWordDetector.resumeStandby()
        }
        speechManager.onErrorListener = { errorMessage ->
            hapticManager.perform(JarvisHapticCue.ERROR_FEEDBACK)
            _statusNotice.value = errorMessage
            _voiceGeminiRouteState.value = VoiceGeminiRouteState.Error(errorMessage)
            wakeWordDetector.resumeStandby()
        }

        viewModelScope.launch {
            VoiceInteractionBridge.latestTriggerEvent.collect { event ->
                if (event != null) {
                    onWakeWordTriggered(
                        matchedPhrase = "Hey Jarvis (${event.source})",
                        inlineCommand = event.inlineCommand,
                        languageCode = _selectedLanguage.value
                    )
                    VoiceInteractionBridge.clearTriggerEvent()
                }
            }
        }

        batteryMonitor.onBatterySaverTriggered = { pct ->
            val warning = when (_selectedLanguage.value) {
                "hi" -> "चेतावनी: बैटरी $pct% पर है। बैटरी सेवर मोड सक्रिय कर दिया गया है।"
                "bn" -> "সতর্কতা: ব্যাটারি $pct% এ নেমে গেছে। ব্যাটারি সেভার মোড সক্রিয় করা হলো।"
                else -> "Warning: Battery critical ($pct%). Battery Saver protocol auto-activated."
            }
            _statusNotice.value = warning
            ttsManager.speak(warning, _selectedLanguage.value)
        }

        systemStatusMonitor.onLowBatteryWarning = { event ->
            hapticManager.perform(JarvisHapticCue.ERROR_FEEDBACK)
            _statusNotice.value = event.message
            ttsManager.speak(event.message, _selectedLanguage.value)
        }

        pomodoroManager.onSessionCompleted = {
            val completionMsg = when (_selectedLanguage.value) {
                "hi" -> "फोकस सत्र समाप्त हुआ! शाबाश, अब थोड़ा विश्राम लें।"
                "bn" -> "ফোকাস সেশন সমাপ্ত! চমৎকার কাজ করেছেন, এবার কিছুক্ষণের বিশ্রাম নিন।"
                else -> "Focus interval complete! Outstanding discipline, Sir. Notifications restored."
            }
            _statusNotice.value = completionMsg
            ttsManager.speak(completionMsg, _selectedLanguage.value)
        }

        stockPriceMonitor.startMonitoring(viewModelScope)

        // Restore persisted HUD ticker, theme, visor state, Room user preferences & market quotes
        viewModelScope.launch {
            val savedPrefs = hudPreferencesManager.preferencesFlow.first()
            hapticManager.setEnabled(savedPrefs.hapticFeedbackEnabled)
            systemStatusMonitor.setLowBatteryNotificationsEnabled(savedPrefs.lowBatteryNotificationEnabled)
            stockRepo.restoreCachedMarketData(preferredSymbol = savedPrefs.selectedTicker)
            stockRepo.selectStock(savedPrefs.selectedTicker)
            _isHudOverlayVisible.value = savedPrefs.hudOverlayOpen
            if (savedPrefs.heyJarvisWakeWordEnabled && wakeWordDetector.hasAudioPermission()) {
                wakeWordDetector.setEnabled(true)
            }

            // Restore user language & voice personality preferences from Room
            try {
                val persistedLang = localMemoryRepo.getUserPreference("preferred_language")
                if (persistedLang in listOf("en", "hi", "bn") && persistedLang != null) {
                    _selectedLanguage.value = persistedLang
                    speechManager.setLanguage(persistedLang)
                    systemStatusMonitor.setLanguage(persistedLang)
                }
                val persistedVoice = localMemoryRepo.getUserPreference("voice_personality")
                if (!persistedVoice.isNullOrBlank()) {
                    JarvisTtsManager.PROFILES.firstOrNull {
                        it.id == persistedVoice || it.name == persistedVoice
                    }?.let { profile ->
                        ttsManager.setProfile(profile)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep defaults if Room read fails
            }

            proactiveContextService.refreshAndAnalyze(
                language = _selectedLanguage.value,
                firestoreReminders = firestoreReminders.value,
                useAiEnhancement = false
            )

            if (networkMonitor.isConnected.value || systemStatusMonitor.systemStatus.value.isOnline) {
                launch {
                    dailyBriefingService.refreshWeather()
                    dailyBriefingService.fetchTopHeadlines()
                }
            }

            val greeting = networkMonitor.getLaunchGreeting()
            _statusNotice.value = greeting

            val user = Firebase.auth.currentUser
            if (user != null) {
                val resolvedName = if (!user.displayName.isNullOrBlank()) user.displayName!! else "Subrata Nath"
                try {
                    repository.saveUserProfile(
                        displayName = resolvedName,
                        email = user.email.orEmpty(),
                        language = _selectedLanguage.value,
                        vivoControl = true
                    )

                    val existingMemories = repository.fetchAllMemoriesList()
                    if (existingMemories.none { it.key.contains("Identity", ignoreCase = true) || it.key.contains("Name", ignoreCase = true) }) {
                        val idCloudKey = repository.addMemory("User Identity", "Subrata Nath (সুব্রত নাথ / सुब्रता नाथ)", "Personal")
                        val locCloudKey = repository.addMemory("Location", "Dharmanagar, North Tripura, India (ধর্মনগর, ত্রিপুরা)", "Residence")
                        localMemoryRepo.upsertLongTermMemory(
                            key = "User Identity",
                            fact = "Subrata Nath (সুব্রত নাথ / सुब्रता नाथ)",
                            category = "Personal",
                            importanceScore = 10,
                            cloudMemoryId = idCloudKey
                        )
                        localMemoryRepo.upsertLongTermMemory(
                            key = "Location",
                            fact = "Dharmanagar, North Tripura, India (ধর্মনগর, ত্রিপুরা)",
                            category = "Residence",
                            importanceScore = 9,
                            cloudMemoryId = locCloudKey
                        )
                        persistChatTurn(
                            role = "jarvis",
                            content = "Greetings, Subrata Sir! JARVIS neural link established. Ready for Dharmanagar, Tripura voice and Vivo mobile control commands.",
                            language = "en",
                            commandType = "system"
                        )
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Graceful handling
                }
            }
        }
    }

    fun setTab(tab: JarvisTab) {
        _currentTab.value = tab
    }

    fun setLanguage(lang: String) {
        _selectedLanguage.value = lang
        speechManager.setLanguage(lang)
        wakeWordDetector.setLanguage(lang)
        systemStatusMonitor.setLanguage(lang)
        viewModelScope.launch {
            localMemoryRepo.setUserPreference("preferred_language", lang)
            val user = Firebase.auth.currentUser
            if (user != null) {
                try {
                    repository.saveUserProfile(
                        displayName = user.displayName.orEmpty(),
                        email = user.email.orEmpty(),
                        language = lang,
                        vivoControl = true
                    )
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Room preference remains persisted locally even offline
                }
            }
        }
        val notice = when (lang) {
            "hi" -> "भाषा बदलकर हिंदी कर दी गई है।"
            "bn" -> "ভাষা পরিবর্তন করে বাংলা করা হয়েছে।"
            else -> "Language set to English."
        }
        _statusNotice.value = notice
        ttsManager.speak(notice, lang)
    }

    fun toggleVoiceMute() {
        val newMute = !ttsManager.isMuted.value
        ttsManager.setMuted(newMute)
        _statusNotice.value = if (newMute) "Jarvis Audio Muted" else "Jarvis Audio Enabled"
    }

    fun setHeyJarvisWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            hudPreferencesManager.saveHeyJarvisWakeWordEnabled(enabled)
        }
        wakeWordDetector.setEnabled(enabled)
        _statusNotice.value = if (enabled) {
            "\"Hey Jarvis\" hands-free standby enabled"
        } else {
            "\"Hey Jarvis\" hands-free standby disabled"
        }
    }

    fun refreshVoiceAssistantStatus() {
        val active = VoiceInteractionBridge.isAssistantRoleHeld(getApplication())
        _isSystemAssistantActive.value = active
        if (hudPreferences.value.heyJarvisWakeWordEnabled && wakeWordDetector.hasAudioPermission()) {
            wakeWordDetector.setEnabled(true)
        }
    }

    fun simulateOrTriggerHeyJarvis(phrase: String = "Hey Jarvis") {
        val res = wakeWordDetector.evaluateTranscriptForWakeWord(phrase)
        if (!res.matched) {
            onWakeWordTriggered(matchedPhrase = "Hey Jarvis", inlineCommand = null, languageCode = _selectedLanguage.value)
        }
    }

    fun onWakeWordTriggered(
        matchedPhrase: String = "Hey Jarvis",
        inlineCommand: String? = null,
        languageCode: String = _selectedLanguage.value
    ) {
        if (languageCode != _selectedLanguage.value && languageCode in listOf("en", "hi", "bn")) {
            _selectedLanguage.value = languageCode
            speechManager.setLanguage(languageCode)
            systemStatusMonitor.setLanguage(languageCode)
        }
        hapticManager.perform(JarvisHapticCue.WAKE_WORD_TRIGGERED)
        wakeWordDetector.pauseForPrimaryInteraction()
        if (!inlineCommand.isNullOrBlank()) {
            _statusNotice.value = "Wake word \"$matchedPhrase\" -> \"$inlineCommand\""
            processVoiceCommand(inlineCommand, confidence = 0.94f)
            wakeWordDetector.resumeStandby()
        } else {
            _statusNotice.value = "\"$matchedPhrase\" detected — listening for your command..."
            startListening()
        }
    }

    fun startListening() {
        ttsManager.stop()
        wakeWordDetector.pauseForPrimaryInteraction()
        hapticManager.perform(JarvisHapticCue.VOICE_LISTENING_START)
        _voiceGeminiRouteState.value = VoiceGeminiRouteState.Idle
        speechManager.startListening(_selectedLanguage.value)
        _statusNotice.value = when (_selectedLanguage.value) {
            "hi" -> "जार्विस सुन रहा है... (Hindi)"
            "bn" -> "জার্ভিস শুনছে... (Bengali)"
            else -> "Jarvis listening... (English)"
        }
    }

    fun stopListening() {
        speechManager.stopListening()
        _statusNotice.value = "Neural Core Ready"
        wakeWordDetector.resumeStandby()
    }

    fun createVoiceCommandIntent(preferOffline: Boolean = false): Intent {
        return speechManager.createSpeechIntent(_selectedLanguage.value, preferOffline = preferOffline)
    }

    fun onExternalSpeechRecognizerResult(matches: List<String>?, confidences: FloatArray? = null) {
        speechManager.submitExternalRecognitionResult(matches, confidences)
    }

    fun processVoiceCommand(transcript: String, confidence: Float = 0.9f) {
        val trimmed = transcript.trim()
        if (trimmed.isBlank()) return

        hapticManager.perform(JarvisHapticCue.VOICE_RECOGNIZED)
        val detectedLang = SupportedVoiceLanguage.detectFromText(trimmed, _selectedLanguage.value)
        if (detectedLang.code != _selectedLanguage.value) {
            _selectedLanguage.value = detectedLang.code
            speechManager.setLanguage(detectedLang.code)
            systemStatusMonitor.setLanguage(detectedLang.code)
        }

        _voiceGeminiRouteState.value = VoiceGeminiRouteState.RoutingToGemini(
            transcript = trimmed,
            language = detectedLang,
            confidence = confidence
        )
        processUserQuery(
            query = trimmed,
            isVoiceCommand = true,
            voiceLocaleTag = detectedLang.primaryLocaleTag,
            voiceConfidence = confidence
        )
    }

    fun processUserQuery(
        query: String,
        isVoiceCommand: Boolean = false,
        voiceLocaleTag: String? = null,
        voiceConfidence: Float = 0f
    ) {
        val trimmed = query.trim()
        if (trimmed.isBlank() || _isProcessing.value) return

        val resolvedLang = SupportedVoiceLanguage.detectFromText(trimmed, _selectedLanguage.value)
        if (resolvedLang.code != _selectedLanguage.value) {
            _selectedLanguage.value = resolvedLang.code
            speechManager.setLanguage(resolvedLang.code)
            systemStatusMonitor.setLanguage(resolvedLang.code)
        }

        viewModelScope.launch {
            _isProcessing.value = true
            _streamingResponse.value = ""
            _statusNotice.value = if (isVoiceCommand) {
                "Routing ${resolvedLang.displayLabel} voice command to Gemini..."
            } else {
                "Synthesizing response..."
            }
            if (isVoiceCommand) {
                _voiceGeminiRouteState.value = VoiceGeminiRouteState.RoutingToGemini(
                    transcript = trimmed,
                    language = resolvedLang,
                    confidence = voiceConfidence
                )
            }

            // 1. Save user query locally in Room + sync to Firestore if signed in
            persistChatTurn(
                role = "user",
                content = trimmed,
                language = resolvedLang.code,
                commandType = if (isVoiceCommand) "voice_query" else "query"
            )

            try {
                val activeGoalsText = firestoreDailyGoals.value.take(5)
                    .joinToString("; ") { "${it.title} (${if (it.isCompleted) "done" else it.priority})" }
                val activeRemindersText = firestoreReminders.value.filter { !it.isCompleted }.take(5)
                    .joinToString("; ") { it.title }
                val tasksSummary = buildString {
                    if (activeGoalsText.isNotBlank()) append("Daily Goals: $activeGoalsText. ")
                    if (activeRemindersText.isNotBlank()) append("Upcoming Reminders: $activeRemindersText.")
                }

                val mergedMemories = localMemoryRepo.getMergedMemories(memories.value)
                val conversationContext = localMemoryRepo.buildConversationContextSummary(limit = 8)
                val userPrefsSummary = localMemoryRepo.getAllUserPreferences()
                    .joinToString(", ") { "${it.key}=${it.value}" }

                val action = brain.processUserCommand(
                    userPrompt = trimmed,
                    currentLanguage = resolvedLang.code,
                    activeMemories = mergedMemories,
                    tasksContextSummary = tasksSummary,
                    recentConversationContext = conversationContext,
                    userPreferencesSummary = userPrefsSummary,
                    isVoiceCommand = isVoiceCommand,
                    voiceLocaleTag = voiceLocaleTag ?: resolvedLang.primaryLocaleTag
                ) { chunk ->
                    _streamingResponse.value = chunk
                    if (isVoiceCommand) {
                        _voiceGeminiRouteState.value = VoiceGeminiRouteState.StreamingResponse(
                            transcript = trimmed,
                            language = resolvedLang,
                            partialResponse = chunk
                        )
                    }
                }

                val (recordedCategory, recordedSummary) = when (action) {
                    is JarvisAction.DeviceCommand -> {
                        _statusNotice.value = action.responseText
                        persistChatTurn(
                            role = "jarvis",
                            content = action.responseText,
                            language = _selectedLanguage.value,
                            commandType = "device_control"
                        )
                        ttsManager.speak(action.responseText, _selectedLanguage.value)
                        "device_control" to action.responseText
                    }
                    is JarvisAction.PomodoroCommand -> {
                        _statusNotice.value = action.responseText
                        if (action.isStop) {
                            pomodoroManager.stop()
                        } else {
                            pomodoroManager.startFocusSession(action.minutes)
                        }
                        persistChatTurn(
                            role = "jarvis",
                            content = action.responseText,
                            language = _selectedLanguage.value,
                            commandType = "pomodoro"
                        )
                        ttsManager.speak(action.responseText, _selectedLanguage.value)
                        "pomodoro" to action.responseText
                    }
                    is JarvisAction.DailyGoalCommand -> {
                        dailyGoalRepo.addGoal(action.title)
                        val cloudRes = taskDashboardRepo.addDailyGoal(action.title)
                        if (cloudRes.isFailure) {
                            _taskDashboardError.value = cloudRes.exceptionOrNull()?.localizedMessage
                                ?: "Unable to sync goal to cloud"
                        }
                        _statusNotice.value = action.responseText
                        persistChatTurn(
                            role = "jarvis",
                            content = action.responseText,
                            language = _selectedLanguage.value,
                            commandType = "goal"
                        )
                        ttsManager.speak(action.responseText, _selectedLanguage.value)
                        "goal" to action.responseText
                    }
                    is JarvisAction.ReminderCommand -> {
                        val remRes = taskDashboardRepo.addReminder(
                            title = action.title,
                            dueAtMillis = action.dueAtMillis,
                            priority = action.priority
                        )
                        if (remRes.isFailure) {
                            _taskDashboardError.value = remRes.exceptionOrNull()?.localizedMessage
                                ?: "Unable to save reminder to Firestore"
                        }
                        _statusNotice.value = action.responseText
                        persistChatTurn(
                            role = "jarvis",
                            content = action.responseText,
                            language = _selectedLanguage.value,
                            commandType = "reminder"
                        )
                        ttsManager.speak(action.responseText, _selectedLanguage.value)
                        "reminder" to action.responseText
                    }
                    is JarvisAction.MemoryCommand -> {
                        _statusNotice.value = "Memory saved to Core"
                        var cloudMemoryId = ""
                        if (Firebase.auth.currentUser != null) {
                            try {
                                cloudMemoryId = repository.addMemory(action.key, action.fact, action.category)
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                // Retain Room persistence even if cloud write fails
                            }
                        }
                        localMemoryRepo.upsertLongTermMemory(
                            key = action.key,
                            fact = action.fact,
                            category = action.category,
                            importanceScore = 8,
                            language = _selectedLanguage.value,
                            cloudMemoryId = cloudMemoryId
                        )
                        persistChatTurn(
                            role = "jarvis",
                            content = action.responseText,
                            language = _selectedLanguage.value,
                            commandType = "memory",
                            isImportantMemory = true
                        )
                        ttsManager.speak(action.responseText, _selectedLanguage.value)
                        "memory" to action.responseText
                    }
                    is JarvisAction.WebSearchCommand -> {
                        _statusNotice.value = "Web intelligence acquired"
                        _searchResults.value = action.results
                        persistChatTurn(
                            role = "jarvis",
                            content = action.responseText,
                            language = _selectedLanguage.value,
                            commandType = "web_search"
                        )
                        ttsManager.speak(action.responseText, _selectedLanguage.value)
                        "web_search" to action.responseText
                    }
                    is JarvisAction.StockAnalysisCommand -> {
                        _statusNotice.value = "Market Intelligence Computed"
                        persistChatTurn(
                            role = "jarvis",
                            content = action.responseText,
                            language = _selectedLanguage.value,
                            commandType = "stock_analysis"
                        )
                        ttsManager.speak(action.responseText, _selectedLanguage.value)
                        "stock_analysis" to action.responseText
                    }
                    is JarvisAction.DailyBriefingCommand -> {
                        _statusNotice.value = action.responseText
                        persistChatTurn(
                            role = "jarvis",
                            content = action.responseText,
                            language = _selectedLanguage.value,
                            commandType = "daily_briefing"
                        )
                        generateGeminiDailyBriefing(speakResult = true)
                        "daily_briefing" to action.responseText
                    }
                    is JarvisAction.SmartHomeCommand -> {
                        val result = smartHomeManager.executeVoiceIntent(
                            intent = action.intent,
                            lang = resolvedLang.code
                        )
                        val reply = when (result) {
                            is SmartHomeActionResult.Executed -> result.spokenMessage
                            is SmartHomeActionResult.RequiresUnlockConfirmation -> {
                                hapticManager.perform(JarvisHapticCue.ERROR_FEEDBACK)
                                result.spokenMessage
                            }
                            is SmartHomeActionResult.NotFoundOrInvalid -> result.spokenMessage
                        }
                        _statusNotice.value = reply
                        persistChatTurn(
                            role = "jarvis",
                            content = reply,
                            language = _selectedLanguage.value,
                            commandType = "smart_home"
                        )
                        ttsManager.speak(reply, _selectedLanguage.value)
                        "smart_home" to reply
                    }
                    is JarvisAction.ContactCallCommand -> {
                        val reply = executeContactCommand(
                            actionType = ContactCommandType.CALL,
                            contactName = action.contactName,
                            messageBody = ""
                        )
                        _statusNotice.value = reply
                        persistChatTurn(
                            role = "jarvis",
                            content = reply,
                            language = _selectedLanguage.value,
                            commandType = "contact_call"
                        )
                        ttsManager.speak(reply, _selectedLanguage.value)
                        "contact_call" to reply
                    }
                    is JarvisAction.ContactMessageCommand -> {
                        val reply = executeContactCommand(
                            actionType = ContactCommandType.MESSAGE,
                            contactName = action.contactName,
                            messageBody = action.messageBody
                        )
                        _statusNotice.value = reply
                        persistChatTurn(
                            role = "jarvis",
                            content = reply,
                            language = _selectedLanguage.value,
                            commandType = "contact_message"
                        )
                        ttsManager.speak(reply, _selectedLanguage.value)
                        "contact_message" to reply
                    }
                    is JarvisAction.ConversationalResponse -> {
                        _statusNotice.value = "Transmission complete"
                        persistChatTurn(
                            role = "jarvis",
                            content = action.text,
                            language = _selectedLanguage.value,
                            commandType = "chat"
                        )
                        ttsManager.speak(action.text, _selectedLanguage.value)
                        "chat" to action.text
                    }
                }
                hapticManager.perform(
                    if (action is JarvisAction.DeviceCommand) {
                        JarvisHapticCue.SYSTEM_INTERACTION
                    } else {
                        JarvisHapticCue.COMMAND_EXECUTED
                    }
                )
                if (isVoiceCommand) {
                    _voiceGeminiRouteState.value = VoiceGeminiRouteState.Completed(
                        transcript = trimmed,
                        language = resolvedLang,
                        category = recordedCategory
                    )
                }
                historyRepo.recordCommand(
                    commandText = trimmed,
                    language = resolvedLang.code,
                    actionCategory = recordedCategory,
                    responseSummary = recordedSummary
                )
                if (Firebase.auth.currentUser != null) {
                    val cloudLogRes = voiceInteractionFirestoreRepo.recordVoiceInteraction(
                        commandTranscript = trimmed,
                        jarvisResponse = recordedSummary,
                        language = resolvedLang.code,
                        actionCategory = recordedCategory
                    )
                    if (cloudLogRes.isFailure) {
                        _voiceHistoryError.value = cloudLogRes.exceptionOrNull()?.localizedMessage
                            ?: "Unable to sync voice transcript to Firestore"
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                hapticManager.perform(JarvisHapticCue.ERROR_FEEDBACK)
                val errorMsg = "System notice: ${e.localizedMessage ?: "Processing complete"}"
                _statusNotice.value = errorMsg
                if (isVoiceCommand) {
                    _voiceGeminiRouteState.value = VoiceGeminiRouteState.Error(errorMsg)
                }
                persistChatTurn(
                    role = "jarvis",
                    content = errorMsg,
                    language = resolvedLang.code,
                    commandType = "error"
                )
                historyRepo.recordCommand(
                    commandText = trimmed,
                    language = resolvedLang.code,
                    actionCategory = "chat",
                    responseSummary = errorMsg
                )
                if (Firebase.auth.currentUser != null) {
                    voiceInteractionFirestoreRepo.recordVoiceInteraction(
                        commandTranscript = trimmed,
                        jarvisResponse = errorMsg,
                        language = resolvedLang.code,
                        actionCategory = "error"
                    )
                }
            } finally {
                _isProcessing.value = false
                _streamingResponse.value = null
            }
        }
    }

    private suspend fun persistChatTurn(
        role: String,
        content: String,
        language: String,
        commandType: String,
        isImportantMemory: Boolean = false
    ) {
        val currentUserId = Firebase.auth.currentUser?.uid ?: "local"
        localMemoryRepo.recordConversationTurn(
            role = role,
            content = content,
            language = language,
            commandType = commandType,
            userId = currentUserId,
            isImportantMemory = isImportantMemory
        )
        if (Firebase.auth.currentUser != null) {
            try {
                repository.saveChatMessage(
                    role = role,
                    content = content,
                    language = language,
                    commandType = commandType
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Local Room conversation turn remains saved even when offline
            }
        }
    }

    // Recent Voice Command History Actions
    fun repeatVoiceCommand(entry: VoiceCommandHistoryEntity) {
        processUserQuery(entry.commandText)
    }

    fun toggleHistoryCommandPin(entry: VoiceCommandHistoryEntity) {
        viewModelScope.launch {
            historyRepo.setPinned(entry.id, !entry.isPinned)
        }
    }

    fun deleteHistoryCommand(id: Long) {
        viewModelScope.launch {
            historyRepo.deleteEntry(id)
        }
    }

    fun clearVoiceCommandHistory() {
        viewModelScope.launch {
            historyRepo.clearHistory()
            _statusNotice.value = "Voice command history cleared"
        }
    }

    // Firestore Voice Interaction History HUD Tab Actions
    fun selectVoiceHistoryTab() {
        selectHudPanel(HudPanelMode.VOICE_HISTORY)
    }

    fun replayVoiceInteraction(interaction: FirestoreVoiceInteraction) {
        processUserQuery(interaction.commandTranscript)
    }

    fun speakVoiceInteractionResponse(interaction: FirestoreVoiceInteraction) {
        ttsManager.speak(interaction.jarvisResponse, interaction.language)
        _statusNotice.value = "Reading logged response"
    }

    fun toggleVoiceInteractionPin(interaction: FirestoreVoiceInteraction) {
        viewModelScope.launch {
            val res = voiceInteractionFirestoreRepo.togglePinned(interaction.id, !interaction.isPinned)
            if (res.isFailure) {
                _voiceHistoryError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update pin state"
            }
        }
    }

    fun deleteVoiceInteraction(interactionId: String) {
        viewModelScope.launch {
            val res = voiceInteractionFirestoreRepo.deleteVoiceInteraction(interactionId)
            if (res.isFailure) {
                _voiceHistoryError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete voice interaction"
            }
        }
    }

    fun clearFirestoreVoiceHistory() {
        viewModelScope.launch {
            _isVoiceHistorySyncing.value = true
            val res = voiceInteractionFirestoreRepo.clearVoiceInteractions()
            _isVoiceHistorySyncing.value = false
            if (res.isSuccess) {
                _voiceHistoryError.value = null
                _statusNotice.value = "Cloud voice interaction history cleared"
            } else {
                _voiceHistoryError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to clear voice interaction history"
            }
        }
    }

    fun dismissVoiceHistoryError() {
        _voiceHistoryError.value = null
    }

    // Direct Device & Quick Action Triggers
    fun toggleFlashlight(turnOn: Boolean) {
        val (hwOk, msg) = flashlightManager.setTorchMode(turnOn)
        val devMsg = deviceManager.toggleFlashlight(turnOn)
        val resolvedMsg = if (hwOk) msg else devMsg
        hapticManager.perform(
            if (hwOk) JarvisHapticCue.SYSTEM_INTERACTION else JarvisHapticCue.ERROR_FEEDBACK
        )
        _lastQuickActionFeedback.value = if (hwOk) {
            if (turnOn) "Torch ON" else "Torch OFF"
        } else {
            "No Flash"
        }
        _statusNotice.value = resolvedMsg
        ttsManager.speak(resolvedMsg, _selectedLanguage.value)
    }

    fun toggleFlashlightQuick() {
        val nextOn = !(isFlashlightOn.value || deviceStatus.value.isTorchOn)
        toggleFlashlight(nextOn)
    }

    fun openMapsQuick() {
        val result = deviceManager.openApp(KnownApp.MAPS)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _lastQuickActionFeedback.value = "Maps Launched"
        _statusNotice.value = result
        ttsManager.speak(result, _selectedLanguage.value)
    }

    fun setQuickTimer(minutes: Int = 5) {
        val safeMinutes = minutes.coerceIn(1, 1440)
        val result = deviceManager.setTimerIntent(
            minutes = safeMinutes,
            label = "JARVIS ${safeMinutes}m Timer"
        )
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _lastQuickActionFeedback.value = "Timer ${safeMinutes}m"
        val localizedMsg = when (_selectedLanguage.value) {
            "hi" -> "$safeMinutes मिनट का टाइमर सेट किया जा रहा है, सर।"
            "bn" -> "$safeMinutes মিনিটের টাইমার সেট করা হচ্ছে, স্যার।"
            else -> result
        }
        _statusNotice.value = localizedMsg
        ttsManager.speak(localizedMsg, _selectedLanguage.value)
    }

    fun setQuickAlarm() {
        val intent = Intent(android.provider.AlarmClock.ACTION_SET_ALARM).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = try {
            getApplication<Application>().startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
        val msg = if (launched) {
            "Opening system Alarm setter, sir."
        } else {
            deviceManager.setAlarmIntent(hour24 = 7, minute = 0)
        }
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _lastQuickActionFeedback.value = "Alarm Setter"
        _statusNotice.value = msg
    }

    fun openCalendarQuick() {
        val result = deviceManager.openApp(KnownApp.CALENDAR)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _lastQuickActionFeedback.value = "Calendar Open"
        _statusNotice.value = result
    }

    fun adjustVolume(direction: VolumeDirection) {
        val result = deviceManager.setVolume(direction)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = result
    }

    fun toggleMediaPlayPause() {
        val result = deviceManager.toggleMediaPlayPause()
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = result
    }

    fun skipNextMedia() {
        val result = deviceManager.skipNextTrack()
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = result
    }

    fun skipPreviousMedia() {
        val result = deviceManager.skipPreviousTrack()
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = result
    }

    fun setMediaVolumeLevel(level: Int) {
        val result = deviceManager.setMediaVolumeExact(level)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = result
    }

    fun vibratePhone() {
        val result = deviceManager.vibratePhone(400L)
        _statusNotice.value = result
    }

    fun openApp(app: KnownApp) {
        val result = deviceManager.openApp(app)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = result
    }

    fun launchAppByName(appName: String) {
        if (appName.isBlank()) return
        val exec = deviceManager.launchAppByVoice(appName.trim(), _selectedLanguage.value)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = exec.message
    }

    fun openSetting(setting: SettingType) {
        val result = deviceManager.openSystemSetting(setting)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = result
    }

    fun toggleWifiPanel() {
        val result = deviceManager.toggleWifiPanel(null, _selectedLanguage.value)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _lastQuickActionFeedback.value = "Wi-Fi Panel"
        _statusNotice.value = result
    }

    fun openVolumePanel() {
        val result = deviceManager.openVolumePanel(_selectedLanguage.value)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = result
    }

    // Pomodoro Controls
    fun startPomodoro(minutes: Int = 25) {
        pomodoroManager.startFocusSession(minutes)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        val msg = when (_selectedLanguage.value) {
            "hi" -> "$minutes मिनट का फोकस टाइमर शुरू कर दिया गया है।"
            "bn" -> "$minutes মিনিটের ফোকাস টাইমার শুরু করা হয়েছে।"
            else -> "Focus interval set for $minutes minutes. Do Not Disturb active."
        }
        _statusNotice.value = msg
        ttsManager.speak(msg, _selectedLanguage.value)
    }

    fun pausePomodoro() {
        pomodoroManager.pause()
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = "Focus timer paused"
    }

    fun resumePomodoro() {
        pomodoroManager.resume()
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = "Focus timer resumed"
    }

    fun stopPomodoro() {
        pomodoroManager.stop()
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = "Focus timer reset"
    }

    fun getFormattedPomodoroTime(): String = pomodoroManager.getFormattedTime()
    fun getPomodoroProgress(): Float = pomodoroManager.getProgress()

    // Cloud Task Dashboard Controls (Firestore Daily Goals & Upcoming Reminders)
    fun addFirestoreGoal(title: String, category: String = "Productivity", priority: String = "medium") {
        if (title.isBlank()) return
        viewModelScope.launch {
            _isTaskDashboardSyncing.value = true
            val res = taskDashboardRepo.addDailyGoal(title.trim(), category, priority)
            _isTaskDashboardSyncing.value = false
            if (res.isSuccess) {
                _taskDashboardError.value = null
                _statusNotice.value = "Daily goal synced to Firestore"
            } else {
                _taskDashboardError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save goal"
            }
        }
    }

    fun toggleFirestoreGoal(goalId: String, completed: Boolean) {
        viewModelScope.launch {
            val res = taskDashboardRepo.toggleDailyGoal(goalId, completed)
            if (res.isFailure) {
                _taskDashboardError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update goal"
            }
        }
    }

    fun deleteFirestoreGoal(goalId: String) {
        viewModelScope.launch {
            val res = taskDashboardRepo.deleteDailyGoal(goalId)
            if (res.isFailure) {
                _taskDashboardError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete goal"
            }
        }
    }

    fun addFirestoreReminder(
        title: String,
        notes: String = "",
        dueAtMillis: Long = System.currentTimeMillis() + 3_600_000L,
        priority: String = "medium"
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            _isTaskDashboardSyncing.value = true
            val res = taskDashboardRepo.addReminder(
                title = title.trim(),
                notes = notes.trim(),
                dueAtMillis = dueAtMillis,
                priority = priority
            )
            _isTaskDashboardSyncing.value = false
            if (res.isSuccess) {
                _taskDashboardError.value = null
                _statusNotice.value = "Reminder synced to Firestore"
            } else {
                _taskDashboardError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save reminder"
            }
        }
    }

    fun toggleFirestoreReminder(reminderId: String, completed: Boolean) {
        viewModelScope.launch {
            val res = taskDashboardRepo.toggleReminder(reminderId, completed)
            if (res.isFailure) {
                _taskDashboardError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update reminder"
            }
        }
    }

    fun deleteFirestoreReminder(reminderId: String) {
        viewModelScope.launch {
            val res = taskDashboardRepo.deleteReminder(reminderId)
            if (res.isFailure) {
                _taskDashboardError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete reminder"
            }
        }
    }

    fun dismissTaskDashboardError() {
        _taskDashboardError.value = null
    }

    // Legacy Room Daily Goals Controls (Retained for offline redundancy)
    fun addGoal(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            dailyGoalRepo.addGoal(title.trim())
            _statusNotice.value = "Goal added to mission roster"
        }
    }

    fun toggleGoal(id: Long, completed: Boolean) {
        viewModelScope.launch {
            dailyGoalRepo.toggleGoal(id, completed)
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch {
            dailyGoalRepo.deleteGoal(id)
        }
    }

    // Voice Personality Controls
    fun setVoiceProfile(profile: VoiceProfile) {
        ttsManager.setProfile(profile)
        viewModelScope.launch {
            localMemoryRepo.setUserPreference("voice_personality", profile.id)
        }
        _statusNotice.value = "Voice profile changed to ${profile.name}"
    }

    fun setVoicePitch(pitch: Float) {
        ttsManager.setPitch(pitch)
    }

    fun setVoiceRate(rate: Float) {
        ttsManager.setSpeechRate(rate)
    }

    fun previewVoice() {
        ttsManager.previewVoice(_selectedLanguage.value)
    }

    // Room User Preferences Management
    fun saveLocalUserPreference(key: String, value: String) {
        if (key.isBlank()) return
        viewModelScope.launch {
            localMemoryRepo.setUserPreference(key, value)
            _statusNotice.value = "Preference '$key' saved"
        }
    }

    fun deleteLocalUserPreference(key: String) {
        if (key.isBlank()) return
        viewModelScope.launch {
            localMemoryRepo.deleteUserPreference(key)
        }
    }

    // Battery Saver & Low Battery Warning Controls
    fun dismissLowBatteryWarning() {
        systemStatusMonitor.dismissLowBatteryWarning()
    }

    fun toggleBatterySaver() {
        val newActive = !batteryMonitor.isBatterySaverActive.value
        batteryMonitor.toggleBatterySaverManual(newActive)
        systemStatusMonitor.setPowerSaveModeManual(newActive)
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        val msg = if (newActive) "JARVIS Battery Saver Engaged" else "Battery Saver Standby"
        _lastQuickActionFeedback.value = if (newActive) "Saver ON" else "Saver OFF"
        _statusNotice.value = msg
        ttsManager.speak(msg, _selectedLanguage.value)
    }

    // Memory Management (Room Long-Term Memory Core + Firestore Sync)
    fun addMemoryManual(key: String, fact: String, category: String) {
        viewModelScope.launch {
            var cloudMemoryId = ""
            if (Firebase.auth.currentUser != null) {
                try {
                    cloudMemoryId = repository.addMemory(key, fact, category)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Fallback to Room local storage cleanly
                }
            }
            localMemoryRepo.upsertLongTermMemory(
                key = key,
                fact = fact,
                category = category,
                importanceScore = 7,
                language = _selectedLanguage.value,
                cloudMemoryId = cloudMemoryId
            )
            _statusNotice.value = "New memory unit stored in Neural Core"
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            localMemoryRepo.deleteLongTermMemoryByCloudId(id)
            if (!id.startsWith("room_") && Firebase.auth.currentUser != null) {
                try {
                    repository.deleteMemory(id)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Ignore cloud failure when offline
                }
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            localMemoryRepo.clearConversationHistory()
            if (Firebase.auth.currentUser != null) {
                try {
                    repository.clearChatHistory()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Ignore cloud failure when offline
                }
            }
            _statusNotice.value = "Transmission history cleared"
        }
    }

    fun speakText(text: String) {
        ttsManager.speak(text, _selectedLanguage.value)
    }

    fun generateGeminiDailyBriefing(speakResult: Boolean = false) {
        viewModelScope.launch {
            val lang = _selectedLanguage.value
            val calendarEvents = proactiveContextService.fetchUpcomingCalendarEvents()
            val result = dailyBriefingService.generateMorningBriefing(
                language = lang,
                calendarEvents = calendarEvents,
                goals = firestoreDailyGoals.value,
                reminders = firestoreReminders.value,
                refreshFeeds = true
            )
            when (result) {
                is GeminiBriefingUiState.Success -> {
                    hapticManager.perform(JarvisHapticCue.COMMAND_EXECUTED)
                    val b = result.briefing
                    _statusNotice.value = b.executiveSummary
                    persistChatTurn(
                        role = "jarvis",
                        content = "${b.greeting}\n${b.executiveSummary}\nPriority: ${b.priorityAction}",
                        language = lang,
                        commandType = "daily_briefing"
                    )
                    if (speakResult) {
                        val speechText = buildDailyBriefingSpeechText(
                            language = lang,
                            weather = briefingWeather.value,
                            goals = firestoreDailyGoals.value,
                            reminders = firestoreReminders.value,
                            stockAlerts = stockPriceAlerts.value,
                            activeHudAlerts = activeHudStockAlerts.value,
                            selectedStock = selectedStock.value,
                            geminiBriefing = b,
                            headlines = briefingHeadlines.value
                        )
                        ttsManager.speak(speechText, lang)
                    }
                }
                is GeminiBriefingUiState.Error -> {
                    hapticManager.perform(JarvisHapticCue.ERROR_FEEDBACK)
                    _statusNotice.value = result.message
                    if (speakResult) {
                        speakDailyBriefing()
                    }
                }
                else -> Unit
            }
        }
    }

    fun speakDailyBriefing() {
        val weather = briefingWeather.value.copy(
            isOnline = briefingWeather.value.isOnline || isOnline.value || systemStatus.value.isOnline
        )
        val activeBriefing = (geminiBriefingState.value as? GeminiBriefingUiState.Success)?.briefing
        val briefingText = buildDailyBriefingSpeechText(
            language = _selectedLanguage.value,
            weather = weather,
            goals = firestoreDailyGoals.value,
            reminders = firestoreReminders.value,
            stockAlerts = stockPriceAlerts.value,
            activeHudAlerts = activeHudStockAlerts.value,
            selectedStock = selectedStock.value,
            geminiBriefing = activeBriefing,
            headlines = briefingHeadlines.value
        )
        _statusNotice.value = briefingText
        ttsManager.speak(briefingText, _selectedLanguage.value)
    }

    fun refreshDailyBriefing() {
        refreshMarketData()
        refreshProactiveContext()
        generateGeminiDailyBriefing(speakResult = false)
        _statusNotice.value = when (_selectedLanguage.value) {
            "hi" -> "दैनिक ब्रीफिंग, मौसम, समाचार और स्टॉक अलर्ट रीफ्रेश किए जा रहे हैं।"
            "bn" -> "দৈনিক ব্রিফিং, আবহাওয়া, সংবাদ এবং স্টক অ্যালার্ট রিফ্রেশ করা হচ্ছে।"
            else -> "Synchronizing Gemini morning briefing, schedule, weather & top news..."
        }
    }

    // Proactive Message & Calendar Context Analysis
    fun onCalendarPermissionResult(granted: Boolean) {
        proactiveContextService.refreshPermissionState()
        if (granted) {
            refreshProactiveContext()
            _statusNotice.value = "Calendar linked for proactive HUD suggestions."
        } else {
            _statusNotice.value = "Calendar permission denied. You can still analyze incoming messages."
        }
    }

    fun refreshProactiveContext() {
        viewModelScope.launch {
            proactiveContextService.refreshAndAnalyze(
                language = _selectedLanguage.value,
                firestoreReminders = firestoreReminders.value,
                useAiEnhancement = isOnline.value || systemStatus.value.isOnline
            )
        }
    }

    fun analyzeIncomingMessage(sender: String, body: String, channel: String = "Message") {
        if (body.isBlank()) return
        proactiveContextService.ingestIncomingMessage(sender = sender, body = body, channel = channel)
        viewModelScope.launch {
            val suggestions = proactiveContextService.refreshAndAnalyze(
                language = _selectedLanguage.value,
                firestoreReminders = firestoreReminders.value,
                useAiEnhancement = isOnline.value || systemStatus.value.isOnline
            )
            _statusNotice.value = if (suggestions.isNotEmpty()) {
                "Proactive engine ready: ${suggestions.size} suggestion(s) generated."
            } else {
                "Message analyzed."
            }
        }
    }

    fun handleSharedIncomingText(sender: String, body: String) {
        if (body.isBlank()) return
        analyzeIncomingMessage(sender = sender.ifBlank { "Shared Contact" }, body = body, channel = "Shared")
    }

    fun executeProactiveSuggestion(suggestion: ProactiveSuggestion) {
        when (suggestion.type) {
            ProactiveSuggestionType.QUICK_REPLY -> {
                val recipient = suggestion.replyRecipient.trim()
                val text = suggestion.replyText.trim()
                if (recipient.any { it.isDigit() } && recipient.none { it.isLetter() }) {
                    val reply = deviceManager.sendMessage(recipient, text, null)
                    _statusNotice.value = reply
                } else {
                    val reply = executeContactCommand(
                        actionType = ContactCommandType.MESSAGE,
                        contactName = recipient,
                        messageBody = text
                    )
                    _statusNotice.value = reply
                }
            }
            ProactiveSuggestionType.VOICE_PROMPT -> {
                if (suggestion.voicePrompt.isNotBlank()) {
                    processUserQuery(suggestion.voicePrompt)
                }
            }
        }
    }

    fun dismissProactiveSuggestion(id: String) {
        proactiveContextService.dismissSuggestion(id)
    }

    // Contacts Permission & Named Call / Messaging Resolution
    fun refreshContactsPermission() {
        _hasContactsPermission.value = contactManager.hasReadContactsPermission()
    }

    fun onContactsPermissionResult(granted: Boolean) {
        _hasContactsPermission.value = granted
        val pending = _pendingContactAction.value
        if (granted) {
            if (pending is PendingContactCommand.PermissionRequired) {
                viewModelScope.launch {
                    val reply = executeContactCommand(
                        actionType = pending.actionType,
                        contactName = pending.contactName,
                        messageBody = pending.messageBody
                    )
                    _statusNotice.value = reply
                    ttsManager.speak(reply, _selectedLanguage.value)
                }
            } else {
                _statusNotice.value = when (_selectedLanguage.value) {
                    "hi" -> "संपर्क अनुमति स्वीकृत। अब आप नाम से कॉल या संदेश भेज सकते हैं।"
                    "bn" -> "কন্ট্যাক্ট অনুমতি গৃহীত হয়েছে। এখন আপনি নাম ধরে কল বা মেসেজ করতে পারবেন।"
                    else -> "Contacts access granted, sir. You can now call or message contacts by name."
                }
            }
        } else {
            _pendingContactAction.value = null
            val deniedMsg = when (_selectedLanguage.value) {
                "hi" -> "नाम से कॉल या संदेश भेजने के लिए संपर्क अनुमति आवश्यक है।"
                "bn" -> "নাম দিয়ে কল বা মেসেজ করতে কন্ট্যাক্ট অনুমতি প্রয়োজন।"
                else -> "Contacts permission was denied. Enable READ_CONTACTS to call or message by name."
            }
            _statusNotice.value = deniedMsg
            ttsManager.speak(deniedMsg, _selectedLanguage.value)
        }
    }

    fun resolveDisambiguatedContact(candidate: ContactMatch) {
        val pending = _pendingContactAction.value as? PendingContactCommand.DisambiguationRequired ?: return
        _pendingContactAction.value = null
        val reply = executeResolvedContact(pending.actionType, candidate, pending.messageBody)
        _statusNotice.value = reply
        ttsManager.speak(reply, _selectedLanguage.value)
    }

    fun dismissPendingContactAction() {
        _pendingContactAction.value = null
    }

    private fun executeContactCommand(
        actionType: ContactCommandType,
        contactName: String,
        messageBody: String
    ): String {
        val lang = _selectedLanguage.value
        _hasContactsPermission.value = contactManager.hasReadContactsPermission()
        return when (val lookup = contactManager.searchContactByName(contactName)) {
            is ContactLookupResult.PermissionDenied -> {
                _pendingContactAction.value = PendingContactCommand.PermissionRequired(
                    actionType = actionType,
                    contactName = contactName,
                    messageBody = messageBody
                )
                when (lang) {
                    "hi" -> "नाम से संपर्क खोजने के लिए कृपया संपर्क (Contacts) अनुमति प्रदान करें।"
                    "bn" -> "নাম দিয়ে কন্ট্যাক্ট খুঁজতে অনুগ্রহ করে কন্ট্যাক্ট অনুমতি দিন।"
                    else -> "Contacts permission is required to look up \"$contactName\". Tap Grant Contacts Access in the HUD."
                }
            }
            is ContactLookupResult.Found -> {
                _pendingContactAction.value = null
                executeResolvedContact(actionType, lookup.contact, messageBody)
            }
            is ContactLookupResult.MultipleMatches -> {
                _pendingContactAction.value = PendingContactCommand.DisambiguationRequired(
                    actionType = actionType,
                    query = contactName,
                    messageBody = messageBody,
                    candidates = lookup.candidates
                )
                when (lang) {
                    "hi" -> "'$contactName' से मिलते-जुलते ${lookup.candidates.size} संपर्क मिले। कृपया HUD से सही संपर्क चुनें।"
                    "bn" -> "'$contactName' নামে ${lookup.candidates.size}টি কন্ট্যাক্ট পাওয়া গেছে। অনুগ্রহ করে HUD থেকে বেছে নিন।"
                    else -> "Found ${lookup.candidates.size} contacts matching \"$contactName\". Please select the contact in the HUD."
                }
            }
            is ContactLookupResult.NotFound -> {
                _pendingContactAction.value = null
                when (lang) {
                    "hi" -> "आपकी संपर्क सूची में '$contactName' नाम का कोई संपर्क नहीं मिला।"
                    "bn" -> "আপনার কন্ট্যাক্টে '$contactName' নামে কোনো নম্বর পাওয়া যায়নি।"
                    else -> "No contact matching \"$contactName\" was found in your address book, sir."
                }
            }
        }
    }

    private fun executeResolvedContact(
        actionType: ContactCommandType,
        contact: ContactMatch,
        messageBody: String
    ): String {
        val lang = _selectedLanguage.value
        return when (actionType) {
            ContactCommandType.CALL -> {
                val result = deviceManager.makeQuickCall(contact.phoneNumber, contact.displayName)
                when (lang) {
                    "hi" -> "${contact.displayName} (${contact.phoneNumber}) को कॉल शुरू किया जा रहा है।"
                    "bn" -> "${contact.displayName} (${contact.phoneNumber})-কে কল শুরু করা হচ্ছে।"
                    else -> result
                }
            }
            ContactCommandType.MESSAGE -> {
                val result = deviceManager.sendMessage(contact.phoneNumber, messageBody, contact.displayName)
                when (lang) {
                    "hi" -> if (messageBody.isNotBlank()) {
                        "${contact.displayName} को संदेश तैयार है: \"$messageBody\""
                    } else {
                        "${contact.displayName} के लिए संदेश बॉक्स खोला जा रहा है।"
                    }
                    "bn" -> if (messageBody.isNotBlank()) {
                        "${contact.displayName}-কে বার্তা পাঠানো প্রস্তুত: \"$messageBody\""
                    } else {
                        "${contact.displayName}-এর জন্য মেসেজ বক্স খোলা হচ্ছে।"
                    }
                    else -> result
                }
            }
        }
    }

    // Smart Home & MQTT Appliance Controls
    fun saveMqttBrokerConfig(config: MqttBrokerConfig, connectNow: Boolean = true) {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            val res = smartHomeManager.saveBrokerConfig(config, connectNow)
            _statusNotice.value = if (res.isSuccess) {
                if (connectNow && config.isConfigured) {
                    "MQTT broker connected (${config.host}:${config.port})"
                } else {
                    "MQTT broker settings saved"
                }
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to connect MQTT broker"
            }
        }
    }

    fun connectMqttBroker() {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            val res = smartHomeManager.connectBroker()
            _statusNotice.value = if (res.isSuccess) {
                "MQTT broker linked"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "MQTT broker connection failed"
            }
        }
    }

    fun disconnectMqttBroker() {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            smartHomeManager.disconnectBroker()
            _statusNotice.value = "MQTT broker disconnected"
        }
    }

    fun saveSmartDevice(device: FirestoreSmartDevice) {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            val res = smartHomeManager.saveDevice(device)
            _statusNotice.value = if (res.isSuccess) {
                "Smart device '${device.name}' saved"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Unable to save smart device"
            }
        }
    }

    fun deleteSmartDevice(deviceId: String) {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            smartHomeManager.deleteDevice(deviceId)
            _statusNotice.value = "Smart device removed"
        }
    }

    fun toggleSmartLight(device: FirestoreSmartDevice, powerOn: Boolean) {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            val res = smartHomeManager.toggleLight(device, powerOn, _selectedLanguage.value)
            if (res is SmartHomeActionResult.Executed) {
                _statusNotice.value = res.spokenMessage
                ttsManager.speak(res.spokenMessage, _selectedLanguage.value)
            }
        }
    }

    fun setSmartLightBrightness(device: FirestoreSmartDevice, brightnessPercent: Int) {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            val res = smartHomeManager.setLightBrightness(device, brightnessPercent, _selectedLanguage.value)
            if (res is SmartHomeActionResult.Executed) {
                _statusNotice.value = res.spokenMessage
            }
        }
    }

    fun setThermostatTemperature(device: FirestoreSmartDevice, targetTempC: Double) {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            val res = smartHomeManager.setThermostatTemperature(device, targetTempC, _selectedLanguage.value)
            if (res is SmartHomeActionResult.Executed) {
                _statusNotice.value = res.spokenMessage
            }
        }
    }

    fun setThermostatMode(device: FirestoreSmartDevice, mode: ThermostatMode) {
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        viewModelScope.launch {
            val res = smartHomeManager.setThermostatMode(device, mode, _selectedLanguage.value)
            if (res is SmartHomeActionResult.Executed) {
                _statusNotice.value = res.spokenMessage
            }
        }
    }

    fun requestSmartLockToggle(device: FirestoreSmartDevice, targetLocked: Boolean) {
        viewModelScope.launch {
            val res = smartHomeManager.requestLockStateChange(
                device = device,
                targetLocked = targetLocked,
                fromVoice = false,
                lang = _selectedLanguage.value
            )
            when (res) {
                is SmartHomeActionResult.Executed -> {
                    hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
                    _statusNotice.value = res.spokenMessage
                    ttsManager.speak(res.spokenMessage, _selectedLanguage.value)
                }
                is SmartHomeActionResult.RequiresUnlockConfirmation -> {
                    hapticManager.perform(JarvisHapticCue.ERROR_FEEDBACK)
                    _statusNotice.value = res.spokenMessage
                    ttsManager.speak(res.spokenMessage, _selectedLanguage.value)
                }
                is SmartHomeActionResult.NotFoundOrInvalid -> {
                    _statusNotice.value = res.spokenMessage
                }
            }
        }
    }

    fun confirmPendingSmartLockUnlock(activity: FragmentActivity? = null) {
        val requireBio = (hudPreferences.value.biometricHudLockEnabled ||
            hudPreferences.value.biometricSensitiveDataLockEnabled) &&
            activity != null &&
            biometricCapability.value == BiometricCapabilityStatus.AVAILABLE

        if (requireBio) {
            authenticateWithBiometric(
                activity = activity,
                purpose = BiometricAuthPurpose.SENSITIVE_DATA,
                onVerified = { executeConfirmedSmartLockUnlock() }
            )
        } else {
            executeConfirmedSmartLockUnlock()
        }
    }

    private fun executeConfirmedSmartLockUnlock() {
        viewModelScope.launch {
            val res = smartHomeManager.confirmPendingUnlock()
            when (res) {
                is SmartHomeActionResult.Executed -> {
                    hapticManager.perform(JarvisHapticCue.BIOMETRIC_UNLOCK)
                    _statusNotice.value = res.spokenMessage
                    ttsManager.speak(res.spokenMessage, _selectedLanguage.value)
                }
                is SmartHomeActionResult.NotFoundOrInvalid -> {
                    _statusNotice.value = res.spokenMessage
                }
                is SmartHomeActionResult.RequiresUnlockConfirmation -> Unit
            }
        }
    }

    fun cancelPendingSmartLockUnlock() {
        smartHomeManager.cancelPendingUnlock()
        hapticManager.perform(JarvisHapticCue.SYSTEM_INTERACTION)
        _statusNotice.value = "Smart lock unlock cancelled"
    }

    override fun onCleared() {
        super.onCleared()
        wakeWordDetector.destroy()
        speechManager.destroy()
        ttsManager.shutdown()
        deviceManager.cleanup()
        flashlightManager.cleanup()
        batteryMonitor.cleanup()
        pomodoroManager.stop()
        networkMonitor.cleanup()
        stockPriceMonitor.stopMonitoring()
        systemStatusMonitor.cleanup()
        smartHomeManager.cleanup()
    }
}

sealed interface PendingContactCommand {
    data class PermissionRequired(
        val actionType: ContactCommandType,
        val contactName: String,
        val messageBody: String = ""
    ) : PendingContactCommand

    data class DisambiguationRequired(
        val actionType: ContactCommandType,
        val query: String,
        val messageBody: String = "",
        val candidates: List<ContactMatch>
    ) : PendingContactCommand
}
