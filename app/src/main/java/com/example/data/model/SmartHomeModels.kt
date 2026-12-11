package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
enum class SmartDeviceType(val displayLabel: String) {
    LIGHT("Smart Light"),
    THERMOSTAT("Thermostat"),
    SMART_LOCK("Smart Lock");

    companion object {
        fun fromRaw(raw: String?): SmartDeviceType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LIGHT
    }
}

@Keep
enum class SmartHomeProtocol(val displayLabel: String) {
    MQTT("MQTT"),
    GOOGLE_HOME("Google Home");

    companion object {
        fun fromRaw(raw: String?): SmartHomeProtocol =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MQTT
    }
}

@Keep
enum class MqttPayloadFormat(val displayLabel: String) {
    JSON("JSON"),
    RAW("RAW");

    companion object {
        fun fromRaw(raw: String?): MqttPayloadFormat =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: JSON
    }
}

@Keep
enum class ThermostatMode(val displayLabel: String) {
    COOL("Cool"),
    HEAT("Heat"),
    AUTO("Auto"),
    OFF("Off");

    companion object {
        fun fromRaw(raw: String?): ThermostatMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

enum class SmartHomePreset(
    val displayLabel: String,
    val defaultFormat: MqttPayloadFormat
) {
    HOME_ASSISTANT("Home Assistant", MqttPayloadFormat.JSON),
    ZIGBEE2MQTT("Zigbee2MQTT", MqttPayloadFormat.JSON),
    TASMOTA("Tasmota", MqttPayloadFormat.RAW),
    CUSTOM("Custom", MqttPayloadFormat.JSON);

    fun defaultTopics(
        basePrefix: String,
        room: String,
        name: String,
        type: SmartDeviceType
    ): Pair<String, String> {
        val cleanBase = basePrefix.trim().trim('/').ifBlank { "home" }
        val roomSlug = room.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "main" }
        val nameSlug = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank {
            type.name.lowercase()
        }
        return when (this) {
            HOME_ASSISTANT -> "$cleanBase/$roomSlug/$nameSlug/set" to "$cleanBase/$roomSlug/$nameSlug/state"
            ZIGBEE2MQTT -> "zigbee2mqtt/$nameSlug/set" to "zigbee2mqtt/$nameSlug"
            TASMOTA -> "cmnd/$nameSlug/POWER" to "stat/$nameSlug/POWER"
            CUSTOM -> "$cleanBase/$roomSlug/$nameSlug/cmd" to "$cleanBase/$roomSlug/$nameSlug/status"
        }
    }
}

sealed interface BrokerConnectionStatus {
    data object Disconnected : BrokerConnectionStatus
    data object Connecting : BrokerConnectionStatus
    data object Connected : BrokerConnectionStatus
    data class Error(val message: String) : BrokerConnectionStatus

    val isConnected: Boolean
        get() = this is Connected

    val label: String
        get() = when (this) {
            Disconnected -> "OFFLINE"
            Connecting -> "CONNECTING..."
            Connected -> "MQTT LINKED"
            is Error -> "BROKER ERROR"
        }
}

/**
 * Device-local MQTT broker connection settings. Password stays strictly local in DataStore
 * and is never synced to Firestore.
 */
data class MqttBrokerConfig(
    val host: String = "",
    val port: Int = 1883,
    val useTls: Boolean = false,
    val useWebSocket: Boolean = false,
    val clientId: String = DEFAULT_CLIENT_ID,
    val username: String = "",
    val password: String = "",
    val baseTopicPrefix: String = "home",
    val autoConnect: Boolean = false
) {
    val isConfigured: Boolean
        get() = host.trim().isNotEmpty() && port in 1..65535

    companion object {
        const val DEFAULT_CLIENT_ID = "jarvis-android-hud"
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreSmartDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val room: String = "Living Room",
    val deviceType: String = SmartDeviceType.LIGHT.name,
    val protocol: String = SmartHomeProtocol.MQTT.name,
    val commandTopic: String = "",
    val stateTopic: String = "",
    val payloadFormat: String = MqttPayloadFormat.JSON.name,
    val powerOn: Boolean = false,
    val brightnessPercent: Int = 100,
    val targetTempC: Double = 22.0,
    val currentTempC: Double = 24.0,
    val thermostatMode: String = ThermostatMode.AUTO.name,
    val locked: Boolean = true,
    val online: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: SmartDeviceType
        get() = SmartDeviceType.fromRaw(deviceType)

    val protocolEnum: SmartHomeProtocol
        get() = SmartHomeProtocol.fromRaw(protocol)

    val payloadFormatEnum: MqttPayloadFormat
        get() = MqttPayloadFormat.fromRaw(payloadFormat)

    val thermostatModeEnum: ThermostatMode
        get() = ThermostatMode.fromRaw(thermostatMode)
}

data class PendingSmartLockUnlock(
    val deviceId: String,
    val deviceName: String,
    val room: String,
    val requestedViaVoice: Boolean,
    val languageCode: String = "en"
)

data class SmartHomeTelemetryMessage(
    val topic: String,
    val payload: String,
    val receivedAtMillis: Long = System.currentTimeMillis()
)
