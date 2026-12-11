package com.example.smarthome

import com.example.data.model.BrokerConnectionStatus
import com.example.data.model.MqttBrokerConfig
import com.example.data.model.SmartHomeTelemetryMessage
import com.hivemq.client.mqtt.MqttClient
import com.hivemq.client.mqtt.datatypes.MqttQos
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Pluggable transport abstraction for JARVIS Smart Home control.
 * Primarily implemented by [HiveMqttSmartHomeTransport] (MQTT 5.0 over TCP/TLS/WebSocket),
 * and structured so a future Matter / Google Home adapter can implement the same contract.
 */
interface SmartHomeTransport {
    val connectionStatus: StateFlow<BrokerConnectionStatus>
    val incomingMessages: Flow<SmartHomeTelemetryMessage>

    suspend fun connect(config: MqttBrokerConfig): Result<Unit>
    suspend fun disconnect()
    suspend fun subscribe(topicFilter: String): Result<Unit>
    suspend fun publish(
        topic: String,
        payload: String,
        qos: Int = 1,
        retained: Boolean = false
    ): Result<Unit>

    fun cleanup()
}

/**
 * Production MQTT 5.0 transport powered by HiveMQ MQTT Client (`com.hivemq:hivemq-mqtt-client`).
 * Executes all network I/O on [Dispatchers.IO] to avoid main-thread blocking.
 */
class HiveMqttSmartHomeTransport : SmartHomeTransport {

    private val _connectionStatus =
        MutableStateFlow<BrokerConnectionStatus>(BrokerConnectionStatus.Disconnected)
    override val connectionStatus: StateFlow<BrokerConnectionStatus> = _connectionStatus.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<SmartHomeTelemetryMessage>(
        replay = 0,
        extraBufferCapacity = 64
    )
    override val incomingMessages: Flow<SmartHomeTelemetryMessage> = _incomingMessages.asSharedFlow()

    @Volatile
    private var mqttClient: Mqtt5AsyncClient? = null

    override suspend fun connect(config: MqttBrokerConfig): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanHost = config.host.trim()
        if (cleanHost.isEmpty()) {
            val err = IllegalArgumentException("MQTT broker host cannot be empty")
            _connectionStatus.value = BrokerConnectionStatus.Error(err.message ?: "Host missing")
            return@withContext Result.failure(err)
        }
        val safePort = config.port.coerceIn(1, 65535)

        disconnectInternal()
        _connectionStatus.value = BrokerConnectionStatus.Connecting

        try {
            val clientId = config.clientId.trim().ifBlank {
                "jarvis-${UUID.randomUUID().toString().take(8)}"
            }
            var builder = MqttClient.builder()
                .useMqttVersion5()
                .identifier(clientId)
                .serverHost(cleanHost)
                .serverPort(safePort)
                .addConnectedListener {
                    _connectionStatus.value = BrokerConnectionStatus.Connected
                }
                .addDisconnectedListener { context ->
                    val causeMsg = context.cause.localizedMessage
                    _connectionStatus.value = if (causeMsg.isNullOrBlank()) {
                        BrokerConnectionStatus.Disconnected
                    } else {
                        BrokerConnectionStatus.Error(causeMsg)
                    }
                }

            if (config.useTls) {
                builder = builder.sslWithDefaultConfig()
            }
            if (config.useWebSocket) {
                builder = builder.webSocketWithDefaultConfig()
            }
            if (config.username.isNotBlank()) {
                val authBuilder = builder.simpleAuth()
                    .username(config.username.trim())
                builder = if (config.password.isNotEmpty()) {
                    authBuilder
                        .password(config.password.toByteArray(StandardCharsets.UTF_8))
                        .applySimpleAuth()
                } else {
                    authBuilder.applySimpleAuth()
                }
            }

            val client = builder.buildAsync()
            mqttClient = client
            client.connect().get(12, TimeUnit.SECONDS)
            _connectionStatus.value = BrokerConnectionStatus.Connected
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.cause?.localizedMessage ?: e.localizedMessage ?: "Failed to connect to MQTT broker"
            _connectionStatus.value = BrokerConnectionStatus.Error(msg)
            mqttClient = null
            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        disconnectInternal()
    }

    private fun disconnectInternal() {
        val existing = mqttClient
        mqttClient = null
        if (existing != null) {
            runCatching {
                existing.disconnect().get(4, TimeUnit.SECONDS)
            }
        }
        _connectionStatus.value = BrokerConnectionStatus.Disconnected
    }

    override suspend fun subscribe(topicFilter: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanTopic = topicFilter.trim()
        if (cleanTopic.isEmpty()) return@withContext Result.success(Unit)
        val client = mqttClient ?: return@withContext Result.failure(
            IllegalStateException("MQTT client is not connected")
        )
        try {
            client.subscribeWith()
                .topicFilter(cleanTopic)
                .qos(MqttQos.AT_LEAST_ONCE)
                .callback { publish ->
                    val payloadBytes = publish.payloadAsBytes
                    val textPayload = String(payloadBytes, StandardCharsets.UTF_8)
                    _incomingMessages.tryEmit(
                        SmartHomeTelemetryMessage(
                            topic = publish.topic.toString(),
                            payload = textPayload
                        )
                    )
                }
                .send()
                .get(8, TimeUnit.SECONDS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.cause?.localizedMessage ?: e.localizedMessage ?: "Subscription failed"
            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun publish(
        topic: String,
        payload: String,
        qos: Int,
        retained: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("MQTT topic cannot be empty"))
        }
        val client = mqttClient ?: return@withContext Result.failure(
            IllegalStateException("MQTT broker not connected")
        )
        val resolvedQos = when (qos) {
            0 -> MqttQos.AT_MOST_ONCE
            2 -> MqttQos.EXACTLY_ONCE
            else -> MqttQos.AT_LEAST_ONCE
        }
        try {
            client.publishWith()
                .topic(cleanTopic)
                .payload(payload.toByteArray(StandardCharsets.UTF_8))
                .qos(resolvedQos)
                .retain(retained)
                .send()
                .get(8, TimeUnit.SECONDS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.cause?.localizedMessage ?: e.localizedMessage ?: "Publish failed"
            Result.failure(Exception(msg, e))
        }
    }

    override fun cleanup() {
        val existing = mqttClient
        mqttClient = null
        if (existing != null) {
            runCatching { existing.disconnect() }
        }
        _connectionStatus.value = BrokerConnectionStatus.Disconnected
    }
}
