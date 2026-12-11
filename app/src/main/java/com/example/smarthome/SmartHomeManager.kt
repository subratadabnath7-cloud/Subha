package com.example.smarthome

import android.content.Context
import com.example.data.local.MqttBrokerPreferencesManager
import com.example.data.model.BrokerConnectionStatus
import com.example.data.model.FirestoreSmartDevice
import com.example.data.model.MqttBrokerConfig
import com.example.data.model.PendingSmartLockUnlock
import com.example.data.model.SmartDeviceType
import com.example.data.model.SmartHomeProtocol
import com.example.data.model.SmartHomeTelemetryMessage
import com.example.data.model.ThermostatMode
import com.example.data.repository.SmartHomePayloadCodec
import com.example.data.repository.SmartHomeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SmartHomeVoiceOperation {
    TURN_ON,
    TURN_OFF,
    SET_BRIGHTNESS,
    SET_TEMPERATURE,
    SET_THERMOSTAT_MODE,
    LOCK,
    UNLOCK,
    STATUS
}

data class SmartHomeVoiceIntent(
    val operation: SmartHomeVoiceOperation,
    val deviceTypeHint: SmartDeviceType? = null,
    val deviceQuery: String = "",
    val brightnessPercent: Int? = null,
    val targetTempC: Double? = null,
    val thermostatMode: ThermostatMode? = null
)

sealed interface SmartHomeActionResult {
    data class Executed(
        val spokenMessage: String,
        val publishedOverMqtt: Boolean,
        val device: FirestoreSmartDevice
    ) : SmartHomeActionResult

    data class RequiresUnlockConfirmation(
        val spokenMessage: String,
        val pendingUnlock: PendingSmartLockUnlock
    ) : SmartHomeActionResult

    data class NotFoundOrInvalid(
        val spokenMessage: String
    ) : SmartHomeActionResult
}

/**
 * Coordinates smart home appliances, MQTT broker sessions, inbound telemetry state sync,
 * and the security safety gate for Smart Lock unlock actions.
 */
class SmartHomeManager(
    private val repository: SmartHomeRepository,
    private val brokerPrefs: MqttBrokerPreferencesManager,
    private val transport: SmartHomeTransport = HiveMqttSmartHomeTransport(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    constructor(context: Context) : this(
        repository = SmartHomeRepository(context.applicationContext),
        brokerPrefs = MqttBrokerPreferencesManager(context.applicationContext)
    )

    val devices: StateFlow<List<FirestoreSmartDevice>> = repository.observeDevices()
        .catch { emit(emptyList()) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val brokerConfig: StateFlow<MqttBrokerConfig> = brokerPrefs.brokerConfigFlow
        .stateIn(scope, SharingStarted.Eagerly, MqttBrokerConfig())

    val connectionStatus: StateFlow<BrokerConnectionStatus> = transport.connectionStatus

    private val _pendingUnlockConfirmation = MutableStateFlow<PendingSmartLockUnlock?>(null)
    val pendingUnlockConfirmation: StateFlow<PendingSmartLockUnlock?> =
        _pendingUnlockConfirmation.asStateFlow()

    private val _lastTelemetryNotice = MutableStateFlow<String?>(null)
    val lastTelemetryNotice: StateFlow<String?> = _lastTelemetryNotice.asStateFlow()

    private val _lastPublishedCommand = MutableStateFlow<SmartHomeTelemetryMessage?>(null)
    val lastPublishedCommand: StateFlow<SmartHomeTelemetryMessage?> =
        _lastPublishedCommand.asStateFlow()

    private var collectorsJob: Job? = null

    init {
        startInternalCollectors()
    }

    private fun startInternalCollectors() {
        collectorsJob?.cancel()
        collectorsJob = scope.launch {
            launch {
                val initialConfig = runCatching { brokerPrefs.brokerConfigFlow.first() }.getOrNull()
                if (initialConfig != null && initialConfig.autoConnect && initialConfig.isConfigured) {
                    connectBroker(initialConfig)
                }
            }

            launch {
                transport.connectionStatus.collect { status ->
                    if (status is BrokerConnectionStatus.Connected) {
                        subscribeAllConfiguredStateTopics(devices.value)
                    }
                }
            }

            launch {
                transport.incomingMessages.collect { message ->
                    handleInboundTelemetry(message)
                }
            }
        }
    }

    private suspend fun subscribeAllConfiguredStateTopics(deviceList: List<FirestoreSmartDevice>) {
        deviceList.asSequence()
            .filter { it.protocolEnum == SmartHomeProtocol.MQTT && it.stateTopic.isNotBlank() }
            .map { it.stateTopic.trim() }
            .distinct()
            .forEach { topic ->
                transport.subscribe(topic)
            }
    }

    internal suspend fun handleInboundTelemetry(message: SmartHomeTelemetryMessage) {
        val currentDevices = devices.value.ifEmpty { repository.getAllDevicesSnapshot() }
        val matching = currentDevices.filter { device ->
            val st = device.stateTopic.trim()
            st.isNotEmpty() && st.equals(message.topic.trim(), ignoreCase = true)
        }
        if (matching.isEmpty()) return

        for (device in matching) {
            val updated = SmartHomePayloadCodec.applyTelemetryPayload(device, message.payload) ?: continue
            repository.updateDeviceState(updated)
            _lastTelemetryNotice.value = "${updated.name} synced from MQTT state"
        }
    }

    suspend fun saveBrokerConfig(config: MqttBrokerConfig, connectNow: Boolean = true): Result<Unit> {
        brokerPrefs.saveBrokerConfig(config)
        return if (connectNow && config.isConfigured) {
            connectBroker(config)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun connectBroker(overrideConfig: MqttBrokerConfig? = null): Result<Unit> {
        val cfg = overrideConfig ?: brokerConfig.value
        if (!cfg.isConfigured) {
            val err = IllegalStateException("Configure an MQTT broker host and port first.")
            _lastTelemetryNotice.value = err.message
            return Result.failure(err)
        }
        val res = transport.connect(cfg)
        if (res.isSuccess) {
            subscribeAllConfiguredStateTopics(devices.value.ifEmpty { repository.getAllDevicesSnapshot() })
            _lastTelemetryNotice.value = "MQTT broker linked (${cfg.host}:${cfg.port})"
        } else {
            _lastTelemetryNotice.value = res.exceptionOrNull()?.localizedMessage ?: "MQTT connection failed"
        }
        return res
    }

    suspend fun disconnectBroker() {
        transport.disconnect()
        _lastTelemetryNotice.value = "MQTT broker disconnected"
    }

    suspend fun saveDevice(device: FirestoreSmartDevice): Result<FirestoreSmartDevice> {
        val res = repository.saveDevice(device)
        res.onSuccess { saved ->
            if (connectionStatus.value.isConnected &&
                saved.protocolEnum == SmartHomeProtocol.MQTT &&
                saved.stateTopic.isNotBlank()
            ) {
                transport.subscribe(saved.stateTopic)
            }
            _lastTelemetryNotice.value = "Saved smart device: ${saved.name}"
        }
        return res
    }

    suspend fun deleteDevice(deviceId: String): Result<Unit> {
        val res = repository.deleteDevice(deviceId)
        if (res.isSuccess && _pendingUnlockConfirmation.value?.deviceId == deviceId) {
            _pendingUnlockConfirmation.value = null
        }
        return res
    }

    suspend fun toggleLight(
        device: FirestoreSmartDevice,
        powerOn: Boolean,
        lang: String = "en"
    ): SmartHomeActionResult {
        val updated = device.copy(powerOn = powerOn)
        val payload = SmartHomePayloadCodec.buildLightCommandPayload(
            format = device.payloadFormatEnum,
            powerOn = powerOn,
            brightnessPercent = if (powerOn) updated.brightnessPercent else null
        )
        return dispatchCommandAndPersist(
            device = device,
            updated = updated,
            payload = payload,
            spokenEn = "${device.name} turned ${if (powerOn) "ON" else "OFF"}.",
            spokenHi = "${device.name} ${if (powerOn) "चालू" else "बंद"} कर दी गई है।",
            spokenBn = "${device.name} ${if (powerOn) "চালু" else "বন্ধ"} করা হয়েছে।",
            lang = lang
        )
    }

    suspend fun setLightBrightness(
        device: FirestoreSmartDevice,
        brightnessPercent: Int,
        lang: String = "en"
    ): SmartHomeActionResult {
        val safePct = brightnessPercent.coerceIn(0, 100)
        val powerOn = safePct > 0
        val updated = device.copy(powerOn = powerOn, brightnessPercent = safePct)
        val payload = SmartHomePayloadCodec.buildLightCommandPayload(
            format = device.payloadFormatEnum,
            powerOn = powerOn,
            brightnessPercent = safePct
        )
        return dispatchCommandAndPersist(
            device = device,
            updated = updated,
            payload = payload,
            spokenEn = "${device.name} brightness set to $safePct%.",
            spokenHi = "${device.name} की चमक $safePct% पर सेट कर दी गई है।",
            spokenBn = "${device.name}-এর উজ্জ্বলতা $safePct% নির্ধারণ করা হয়েছে।",
            lang = lang
        )
    }

    suspend fun setThermostatTemperature(
        device: FirestoreSmartDevice,
        targetTempC: Double,
        lang: String = "en"
    ): SmartHomeActionResult {
        val clamped = targetTempC.coerceIn(10.0, 38.0)
        val activeMode = if (device.thermostatModeEnum == ThermostatMode.OFF) {
            ThermostatMode.AUTO
        } else {
            device.thermostatModeEnum
        }
        val updated = device.copy(
            targetTempC = clamped,
            thermostatMode = activeMode.name,
            powerOn = activeMode != ThermostatMode.OFF
        )
        val payload = SmartHomePayloadCodec.buildThermostatCommandPayload(
            format = device.payloadFormatEnum,
            targetTempC = clamped,
            mode = activeMode
        )
        val tempLabel = if (clamped % 1.0 == 0.0) "${clamped.toInt()}°C" else String.format(java.util.Locale.US, "%.1f°C", clamped)
        return dispatchCommandAndPersist(
            device = device,
            updated = updated,
            payload = payload,
            spokenEn = "${device.name} target set to $tempLabel.",
            spokenHi = "${device.name} का तापमान $tempLabel पर सेट किया गया।",
            spokenBn = "${device.name}-এর তাপমাত্রা $tempLabel সেট করা হয়েছে।",
            lang = lang
        )
    }

    suspend fun setThermostatMode(
        device: FirestoreSmartDevice,
        mode: ThermostatMode,
        lang: String = "en"
    ): SmartHomeActionResult {
        val updated = device.copy(
            thermostatMode = mode.name,
            powerOn = mode != ThermostatMode.OFF
        )
        val payload = SmartHomePayloadCodec.buildThermostatCommandPayload(
            format = device.payloadFormatEnum,
            targetTempC = device.targetTempC,
            mode = mode
        )
        return dispatchCommandAndPersist(
            device = device,
            updated = updated,
            payload = payload,
            spokenEn = "${device.name} switched to ${mode.displayLabel} mode.",
            spokenHi = "${device.name} को ${mode.displayLabel} मोड में बदला गया।",
            spokenBn = "${device.name} ${mode.displayLabel} মোডে পরিবর্তন করা হয়েছে।",
            lang = lang
        )
    }

    /**
     * Security-sensitive Smart Lock rule:
     * - Locking executes immediately.
     * - Unlocking is held behind an explicit confirmation gate ([pendingUnlockConfirmation])
     *   until the user confirms via dialog (and BiometricPrompt when enabled).
     */
    suspend fun requestLockStateChange(
        device: FirestoreSmartDevice,
        targetLocked: Boolean,
        fromVoice: Boolean = false,
        lang: String = "en"
    ): SmartHomeActionResult {
        if (!targetLocked) {
            val pending = PendingSmartLockUnlock(
                deviceId = device.id,
                deviceName = device.name,
                room = device.room,
                requestedViaVoice = fromVoice,
                languageCode = lang
            )
            _pendingUnlockConfirmation.value = pending
            val prompt = when (lang) {
                "hi" -> "सुरक्षा जांच: ${device.name} को अनलॉक करने के लिए कृपया HUD पर पुष्टि करें।"
                "bn" -> "নিরাপত্তা যাচাই: ${device.name} আনলক করতে অনুগ্রহ করে HUD থেকে নিশ্চিত করুন।"
                else -> "Security confirmation required before unlocking ${device.name}. Confirm on the HUD to proceed."
            }
            _lastTelemetryNotice.value = prompt
            return SmartHomeActionResult.RequiresUnlockConfirmation(prompt, pending)
        }

        val updated = device.copy(locked = true)
        val payload = SmartHomePayloadCodec.buildLockCommandPayload(
            format = device.payloadFormatEnum,
            locked = true
        )
        return dispatchCommandAndPersist(
            device = device,
            updated = updated,
            payload = payload,
            spokenEn = "${device.name} is now locked.",
            spokenHi = "${device.name} लॉक कर दिया गया है।",
            spokenBn = "${device.name} লক করা হয়েছে।",
            lang = lang
        )
    }

    suspend fun confirmPendingUnlock(): SmartHomeActionResult {
        val pending = _pendingUnlockConfirmation.value
            ?: return SmartHomeActionResult.NotFoundOrInvalid("No pending smart lock unlock request.")
        val currentList = devices.value.ifEmpty { repository.getAllDevicesSnapshot() }
        val device = currentList.firstOrNull { it.id == pending.deviceId }
            ?: run {
                _pendingUnlockConfirmation.value = null
                return SmartHomeActionResult.NotFoundOrInvalid("Smart lock ${pending.deviceName} no longer exists.")
            }

        _pendingUnlockConfirmation.value = null
        val updated = device.copy(locked = false)
        val payload = SmartHomePayloadCodec.buildLockCommandPayload(
            format = device.payloadFormatEnum,
            locked = false
        )
        return dispatchCommandAndPersist(
            device = device,
            updated = updated,
            payload = payload,
            spokenEn = "Security verified. ${device.name} unlocked.",
            spokenHi = "सुरक्षा सत्यापित। ${device.name} अनलॉक हो गया है।",
            spokenBn = "নিরাপত্তা যাচাই সম্পন্ন। ${device.name} আনলক করা হয়েছে।",
            lang = pending.languageCode
        )
    }

    fun cancelPendingUnlock() {
        val pending = _pendingUnlockConfirmation.value
        _pendingUnlockConfirmation.value = null
        if (pending != null) {
            _lastTelemetryNotice.value = "Unlock cancelled for ${pending.deviceName}"
        }
    }

    private suspend fun dispatchCommandAndPersist(
        device: FirestoreSmartDevice,
        updated: FirestoreSmartDevice,
        payload: String,
        spokenEn: String,
        spokenHi: String,
        spokenBn: String,
        lang: String
    ): SmartHomeActionResult {
        var deliveredMqtt = false
        var mqttFailureReason: String? = null

        if (device.protocolEnum == SmartHomeProtocol.MQTT) {
            if (connectionStatus.value.isConnected) {
                val pubRes = transport.publish(device.commandTopic, payload, qos = 1, retained = false)
                if (pubRes.isSuccess) {
                    deliveredMqtt = true
                    _lastPublishedCommand.value = SmartHomeTelemetryMessage(
                        topic = device.commandTopic,
                        payload = payload
                    )
                } else {
                    mqttFailureReason = pubRes.exceptionOrNull()?.localizedMessage
                }
            }
        }

        repository.updateDeviceState(updated)

        val baseReply = when (lang) {
            "hi" -> spokenHi
            "bn" -> spokenBn
            else -> spokenEn
        }
        val suffix = when {
            deliveredMqtt -> ""
            mqttFailureReason != null -> when (lang) {
                "hi" -> " (MQTT त्रुटि: $mqttFailureReason)"
                "bn" -> " (MQTT ত্রুটি: $mqttFailureReason)"
                else -> " (MQTT publish failed: $mqttFailureReason)"
            }
            device.protocolEnum == SmartHomeProtocol.MQTT -> when (lang) {
                "hi" -> " (स्थानीय स्थिति सहेजी गई — लाइव सिग्नल भेजने के लिए MQTT ब्रोकर कनेक्ट करें)"
                "bn" -> " (স্থানীয় অবস্থা সংরক্ষিত — সিগন্যাল পাঠাতে MQTT ব্রোকার সংযুক্ত করুন)"
                else -> " (State saved locally — connect MQTT broker in Smart Home panel to transmit live)"
            }
            else -> ""
        }
        val fullMessage = baseReply + suffix
        _lastTelemetryNotice.value = fullMessage
        return SmartHomeActionResult.Executed(
            spokenMessage = fullMessage,
            publishedOverMqtt = deliveredMqtt,
            device = updated
        )
    }

    fun findBestMatchingDevice(
        deviceList: List<FirestoreSmartDevice>,
        query: String,
        typeHint: SmartDeviceType?
    ): FirestoreSmartDevice? {
        val candidates = if (typeHint != null) {
            deviceList.filter { it.typeEnum == typeHint }
        } else {
            deviceList
        }
        if (candidates.isEmpty()) return null
        val cleanQuery = query.trim().lowercase()
        if (cleanQuery.isBlank()) {
            return candidates.firstOrNull()
        }

        val queryTokens = cleanQuery.split(Regex("\\s+")).filter { it.length >= 2 }
        return candidates.maxByOrNull { device ->
            val nameLower = device.name.lowercase()
            val roomLower = device.room.lowercase()
            var score = 0
            if (cleanQuery.contains(nameLower)) score += 100
            if (cleanQuery.contains(roomLower)) score += 60
            for (token in queryTokens) {
                if (nameLower.contains(token)) score += 20
                if (roomLower.contains(token)) score += 15
            }
            score
        }?.takeIf { matched ->
            if (candidates.size == 1) true
            else {
                val combined = "${matched.name} ${matched.room}".lowercase()
                queryTokens.any { combined.contains(it) } ||
                    cleanQuery.contains(matched.name.lowercase()) ||
                    cleanQuery.contains(matched.room.lowercase())
            }
        } ?: candidates.firstOrNull()
    }

    suspend fun executeVoiceIntent(
        intent: SmartHomeVoiceIntent,
        lang: String
    ): SmartHomeActionResult {
        val allDevices = devices.value.ifEmpty { repository.getAllDevicesSnapshot() }
        if (allDevices.isEmpty()) {
            val msg = when (lang) {
                "hi" -> "अभी कोई स्मार्ट होम डिवाइस जोड़ा नहीं गया है। HUD में Smart Home टैब से अपनी लाइट, थर्मोस्टेट या लॉक जोड़ें।"
                "bn" -> "এখনো কোনো স্মার্ট হোম ডিভাইস যোগ করা হয়নি। HUD-এর Smart Home প্যানেল থেকে ডিভাইস যোগ করুন।"
                else -> "No smart home appliances are configured yet. Add a light, thermostat, or smart lock in the Smart Home panel."
            }
            return SmartHomeActionResult.NotFoundOrInvalid(msg)
        }

        val target = findBestMatchingDevice(allDevices, intent.deviceQuery, intent.deviceTypeHint)
            ?: run {
                val typeLabel = intent.deviceTypeHint?.displayLabel ?: "smart home device"
                val msg = when (lang) {
                    "hi" -> "कोई $typeLabel नहीं मिला। कृपया Smart Home पैनल में डिवाइस जोड़ें।"
                    "bn" -> "কোনো $typeLabel খুঁজে পাওয়া যায়নি। অনুগ্রহ করে Smart Home প্যানেলে যোগ করুন।"
                    else -> "No matching $typeLabel was found. Check your Smart Home panel."
                }
                return SmartHomeActionResult.NotFoundOrInvalid(msg)
            }

        return when (intent.operation) {
            SmartHomeVoiceOperation.TURN_ON -> {
                when (target.typeEnum) {
                    SmartDeviceType.LIGHT -> toggleLight(target, powerOn = true, lang = lang)
                    SmartDeviceType.THERMOSTAT -> setThermostatMode(target, ThermostatMode.AUTO, lang = lang)
                    SmartDeviceType.SMART_LOCK -> requestLockStateChange(target, targetLocked = true, fromVoice = true, lang = lang)
                }
            }
            SmartHomeVoiceOperation.TURN_OFF -> {
                when (target.typeEnum) {
                    SmartDeviceType.LIGHT -> toggleLight(target, powerOn = false, lang = lang)
                    SmartDeviceType.THERMOSTAT -> setThermostatMode(target, ThermostatMode.OFF, lang = lang)
                    SmartDeviceType.SMART_LOCK -> requestLockStateChange(target, targetLocked = false, fromVoice = true, lang = lang)
                }
            }
            SmartHomeVoiceOperation.SET_BRIGHTNESS -> {
                val pct = intent.brightnessPercent ?: 50
                setLightBrightness(target, pct, lang = lang)
            }
            SmartHomeVoiceOperation.SET_TEMPERATURE -> {
                val temp = intent.targetTempC ?: target.targetTempC
                setThermostatTemperature(target, temp, lang = lang)
            }
            SmartHomeVoiceOperation.SET_THERMOSTAT_MODE -> {
                val mode = intent.thermostatMode ?: ThermostatMode.AUTO
                setThermostatMode(target, mode, lang = lang)
            }
            SmartHomeVoiceOperation.LOCK -> {
                requestLockStateChange(target, targetLocked = true, fromVoice = true, lang = lang)
            }
            SmartHomeVoiceOperation.UNLOCK -> {
                requestLockStateChange(target, targetLocked = false, fromVoice = true, lang = lang)
            }
            SmartHomeVoiceOperation.STATUS -> {
                val summary = when (target.typeEnum) {
                    SmartDeviceType.LIGHT -> "${target.name} (${target.room}) is ${if (target.powerOn) "ON at ${target.brightnessPercent}%" else "OFF"}."
                    SmartDeviceType.THERMOSTAT -> "${target.name} (${target.room}) is in ${target.thermostatModeEnum.displayLabel} mode, target ${target.targetTempC.toInt()}°C (current ${target.currentTempC.toInt()}°C)."
                    SmartDeviceType.SMART_LOCK -> "${target.name} (${target.room}) is currently ${if (target.locked) "LOCKED" else "UNLOCKED"}."
                }
                SmartHomeActionResult.Executed(summary, publishedOverMqtt = false, device = target)
            }
        }
    }

    fun cleanup() {
        collectorsJob?.cancel()
        collectorsJob = null
        transport.cleanup()
        try {
            scope.cancel()
        } catch (_: CancellationException) {
            // ignore
        }
    }
}
