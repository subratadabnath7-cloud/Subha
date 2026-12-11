package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.MqttBrokerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.smartHomePreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "smart_home_mqtt_prefs"
)

/**
 * Device-local Preferences DataStore manager for MQTT broker connection parameters.
 * Credentials never leave the device and are excluded from Firestore sync.
 */
class MqttBrokerPreferencesManager internal constructor(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.smartHomePreferencesDataStore)

    private object Keys {
        val HOST = stringPreferencesKey("mqtt_broker_host")
        val PORT = intPreferencesKey("mqtt_broker_port")
        val USE_TLS = booleanPreferencesKey("mqtt_broker_use_tls")
        val USE_WEBSOCKET = booleanPreferencesKey("mqtt_broker_use_websocket")
        val CLIENT_ID = stringPreferencesKey("mqtt_broker_client_id")
        val USERNAME = stringPreferencesKey("mqtt_broker_username")
        val PASSWORD = stringPreferencesKey("mqtt_broker_password")
        val BASE_PREFIX = stringPreferencesKey("mqtt_base_topic_prefix")
        val AUTO_CONNECT = booleanPreferencesKey("mqtt_broker_auto_connect")
    }

    val brokerConfigFlow: Flow<MqttBrokerConfig> = dataStore.data
        .catch { exception ->
            if (exception is CancellationException) throw exception
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawPort = prefs[Keys.PORT] ?: 1883
            MqttBrokerConfig(
                host = prefs[Keys.HOST]?.trim().orEmpty(),
                port = if (rawPort in 1..65535) rawPort else 1883,
                useTls = prefs[Keys.USE_TLS] ?: false,
                useWebSocket = prefs[Keys.USE_WEBSOCKET] ?: false,
                clientId = prefs[Keys.CLIENT_ID]?.trim()?.ifBlank { MqttBrokerConfig.DEFAULT_CLIENT_ID }
                    ?: MqttBrokerConfig.DEFAULT_CLIENT_ID,
                username = prefs[Keys.USERNAME].orEmpty(),
                password = prefs[Keys.PASSWORD].orEmpty(),
                baseTopicPrefix = prefs[Keys.BASE_PREFIX]?.trim()?.trim('/')?.ifBlank { "home" } ?: "home",
                autoConnect = prefs[Keys.AUTO_CONNECT] ?: false
            )
        }

    suspend fun saveBrokerConfig(config: MqttBrokerConfig) {
        val safePort = config.port.coerceIn(1, 65535)
        val cleanClientId = config.clientId.trim().ifBlank { MqttBrokerConfig.DEFAULT_CLIENT_ID }
        val cleanPrefix = config.baseTopicPrefix.trim().trim('/').ifBlank { "home" }
        dataStore.edit { prefs ->
            prefs[Keys.HOST] = config.host.trim()
            prefs[Keys.PORT] = safePort
            prefs[Keys.USE_TLS] = config.useTls
            prefs[Keys.USE_WEBSOCKET] = config.useWebSocket
            prefs[Keys.CLIENT_ID] = cleanClientId
            prefs[Keys.USERNAME] = config.username.trim()
            prefs[Keys.PASSWORD] = config.password
            prefs[Keys.BASE_PREFIX] = cleanPrefix
            prefs[Keys.AUTO_CONNECT] = config.autoConnect
        }
    }

    suspend fun clearBrokerCredentials() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.PASSWORD)
        }
    }
}
