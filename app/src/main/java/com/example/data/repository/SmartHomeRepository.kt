package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.local.JarvisRoomDatabase
import com.example.data.local.SmartDeviceDao
import com.example.data.local.SmartDeviceEntity
import com.example.data.model.FirestoreSmartDevice
import com.example.data.model.MqttPayloadFormat
import com.example.data.model.SmartDeviceType
import com.example.data.model.SmartHomeProtocol
import com.example.data.model.ThermostatMode
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.UUID

/**
 * Dual-backed repository for JARVIS Smart Home devices:
 * - Room `smart_devices` table provides instant offline persistence and local-only operation when signed out.
 * - Firestore `/users/{uid}/smart_devices/{deviceId}` synchronizes configured appliances across devices.
 *
 * Notice: Broker credentials/passwords are NEVER stored here; they live exclusively in local DataStore.
 */
class SmartHomeRepository(
    private val smartDeviceDao: SmartDeviceDao,
    private val db: FirebaseFirestore? = null,
    private val auth: FirebaseAuth? = db?.let { FirebaseAuth.getInstance(it.app) }
) {
    constructor(context: Context) : this(
        smartDeviceDao = JarvisRoomDatabase.getInstance(context.applicationContext).smartDeviceDao(),
        db = createFirestore(context.applicationContext)
    )

    companion object {
        private fun createFirestore(appContext: Context): FirebaseFirestore? = try {
            FirebaseFirestore.getInstance(
                appContext.getString(R.string.firestore_database_id)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun devicesCollection(userId: String) =
        db?.collection("users")?.document(userId)?.collection("smart_devices")

    fun observeDevices(userIdOverride: String? = null): Flow<List<FirestoreSmartDevice>> = flow {
        val targetUid = userIdOverride ?: auth?.currentUser?.uid
        val col = if (!targetUid.isNullOrBlank()) devicesCollection(targetUid) else null
        if (col == null) {
            emitAll(
                smartDeviceDao.observeAllDevices().map { list -> list.map { it.toDomain() } }
            )
        } else {
            val path = "users/$targetUid/smart_devices"
            col.orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    val devices = snapshot.toObjects(FirestoreSmartDevice::class.java)
                    smartDeviceDao.upsertDevices(devices.map { SmartDeviceEntity.fromDomain(it) })
                    devices
                }
                .catch { error ->
                    if (error is CancellationException && unwrapFirestoreException(error) == null) {
                        throw error
                    }
                    if (auth != null) {
                        handleFirestoreError(error, OperationType.LIST, path, auth)
                    }
                    emit(smartDeviceDao.getAllDevicesOnce().map { it.toDomain() })
                }
                .collect { emit(it) }
        }
    }

    suspend fun getAllDevicesSnapshot(): List<FirestoreSmartDevice> {
        return smartDeviceDao.getAllDevicesOnce().map { it.toDomain() }
    }

    suspend fun saveDevice(device: FirestoreSmartDevice): Result<FirestoreSmartDevice> {
        val cleanName = device.name.trim().take(80)
        val cleanRoom = device.room.trim().ifBlank { "Living Room" }.take(60)
        val cleanCmdTopic = device.commandTopic.trim().take(200)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Device name cannot be blank"))
        }
        if (cleanCmdTopic.isBlank()) {
            return Result.failure(IllegalArgumentException("MQTT command topic cannot be blank"))
        }

        val normalizedType = SmartDeviceType.fromRaw(device.deviceType).name
        val normalizedProtocol = SmartHomeProtocol.fromRaw(device.protocol).name
        val normalizedFormat = MqttPayloadFormat.fromRaw(device.payloadFormat).name
        val normalizedMode = ThermostatMode.fromRaw(device.thermostatMode).name
        val safeBrightness = device.brightnessPercent.coerceIn(0, 100)
        val safeTargetTemp = device.targetTempC.coerceIn(10.0, 38.0)
        val safeCurrentTemp = device.currentTempC.coerceIn(-20.0, 60.0)
        val cleanStateTopic = device.stateTopic.trim().take(200)

        val uid = auth?.currentUser?.uid
        val col = if (uid != null) devicesCollection(uid) else null

        if (uid == null || col == null) {
            val assignedId = device.id.ifBlank { "local_${UUID.randomUUID().toString().take(12)}" }
            val saved = device.copy(
                id = assignedId,
                userId = "local",
                name = cleanName,
                room = cleanRoom,
                deviceType = normalizedType,
                protocol = normalizedProtocol,
                commandTopic = cleanCmdTopic,
                stateTopic = cleanStateTopic,
                payloadFormat = normalizedFormat,
                brightnessPercent = safeBrightness,
                targetTempC = safeTargetTemp,
                currentTempC = safeCurrentTemp,
                thermostatMode = normalizedMode
            )
            smartDeviceDao.upsertDevice(SmartDeviceEntity.fromDomain(saved))
            return Result.success(saved)
        }

        val docRef = if (device.id.isNotBlank() && !device.id.startsWith("local_")) {
            col.document(device.id)
        } else {
            col.document()
        }
        val path = "users/$uid/smart_devices/${docRef.id}"

        return try {
            val isNew = device.id.isBlank() || device.id.startsWith("local_")
            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "room" to cleanRoom,
                    "deviceType" to normalizedType,
                    "protocol" to normalizedProtocol,
                    "commandTopic" to cleanCmdTopic,
                    "stateTopic" to cleanStateTopic,
                    "payloadFormat" to normalizedFormat,
                    "powerOn" to device.powerOn,
                    "brightnessPercent" to safeBrightness,
                    "targetTempC" to safeTargetTemp,
                    "currentTempC" to safeCurrentTemp,
                    "thermostatMode" to normalizedMode,
                    "locked" to device.locked,
                    "online" to device.online,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "name" to cleanName,
                    "room" to cleanRoom,
                    "deviceType" to normalizedType,
                    "protocol" to normalizedProtocol,
                    "commandTopic" to cleanCmdTopic,
                    "stateTopic" to cleanStateTopic,
                    "payloadFormat" to normalizedFormat,
                    "powerOn" to device.powerOn,
                    "brightnessPercent" to safeBrightness,
                    "targetTempC" to safeTargetTemp,
                    "currentTempC" to safeCurrentTemp,
                    "thermostatMode" to normalizedMode,
                    "locked" to device.locked,
                    "online" to device.online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            val saved = device.copy(
                id = docRef.id,
                userId = uid,
                name = cleanName,
                room = cleanRoom,
                deviceType = normalizedType,
                protocol = normalizedProtocol,
                commandTopic = cleanCmdTopic,
                stateTopic = cleanStateTopic,
                payloadFormat = normalizedFormat,
                brightnessPercent = safeBrightness,
                targetTempC = safeTargetTemp,
                currentTempC = safeCurrentTemp,
                thermostatMode = normalizedMode
            )
            smartDeviceDao.upsertDevice(SmartDeviceEntity.fromDomain(saved))
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth != null) {
                handleFirestoreError(
                    e,
                    if (device.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
                    path,
                    auth
                )
            }
            Result.failure(e)
        }
    }

    suspend fun updateDeviceState(updated: FirestoreSmartDevice): Result<Unit> {
        val safeUpdated = updated.copy(
            brightnessPercent = updated.brightnessPercent.coerceIn(0, 100),
            targetTempC = updated.targetTempC.coerceIn(10.0, 38.0),
            currentTempC = updated.currentTempC.coerceIn(-20.0, 60.0),
            thermostatMode = ThermostatMode.fromRaw(updated.thermostatMode).name
        )
        smartDeviceDao.upsertDevice(SmartDeviceEntity.fromDomain(safeUpdated))

        val uid = auth?.currentUser?.uid
        val col = if (uid != null && !safeUpdated.id.startsWith("local_") && safeUpdated.id.isNotBlank()) {
            devicesCollection(uid)
        } else {
            null
        }
        if (col == null) return Result.success(Unit)

        val path = "users/$uid/smart_devices/${safeUpdated.id}"
        return try {
            col.document(safeUpdated.id).update(
                mapOf(
                    "powerOn" to safeUpdated.powerOn,
                    "brightnessPercent" to safeUpdated.brightnessPercent,
                    "targetTempC" to safeUpdated.targetTempC,
                    "currentTempC" to safeUpdated.currentTempC,
                    "thermostatMode" to safeUpdated.thermostatMode,
                    "locked" to safeUpdated.locked,
                    "online" to safeUpdated.online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth != null) {
                handleFirestoreError(e, OperationType.UPDATE, path, auth)
            }
            Result.failure(e)
        }
    }

    suspend fun deleteDevice(deviceId: String): Result<Unit> {
        smartDeviceDao.deleteDeviceById(deviceId)
        val uid = auth?.currentUser?.uid
        val col = if (uid != null && !deviceId.startsWith("local_") && deviceId.isNotBlank()) {
            devicesCollection(uid)
        } else {
            null
        }
        if (col == null) return Result.success(Unit)

        val path = "users/$uid/smart_devices/$deviceId"
        return try {
            col.document(deviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth != null) {
                handleFirestoreError(e, OperationType.DELETE, path, auth)
            }
            Result.failure(e)
        }
    }
}

/**
 * Encodes outbound MQTT command payloads and decodes inbound MQTT state telemetry payloads
 * across JSON (Home Assistant / Zigbee2MQTT) and RAW (Tasmota / simple endpoints) formats.
 */
object SmartHomePayloadCodec {

    fun buildLightCommandPayload(
        format: MqttPayloadFormat,
        powerOn: Boolean,
        brightnessPercent: Int? = null
    ): String {
        val safeBrightness = brightnessPercent?.coerceIn(0, 100)
        return when (format) {
            MqttPayloadFormat.RAW -> {
                if (safeBrightness != null && powerOn) {
                    "$safeBrightness"
                } else {
                    if (powerOn) "ON" else "OFF"
                }
            }
            MqttPayloadFormat.JSON -> {
                JSONObject().apply {
                    put("state", if (powerOn) "ON" else "OFF")
                    if (safeBrightness != null) {
                        put("brightness", (safeBrightness * 255) / 100)
                        put("brightness_pct", safeBrightness)
                    }
                }.toString()
            }
        }
    }

    fun buildThermostatCommandPayload(
        format: MqttPayloadFormat,
        targetTempC: Double? = null,
        mode: ThermostatMode? = null
    ): String {
        return when (format) {
            MqttPayloadFormat.RAW -> {
                when {
                    targetTempC != null -> String.format(java.util.Locale.US, "%.1f", targetTempC.coerceIn(10.0, 38.0))
                    mode != null -> mode.name
                    else -> "AUTO"
                }
            }
            MqttPayloadFormat.JSON -> {
                JSONObject().apply {
                    if (targetTempC != null) {
                        put("target_temp", String.format(java.util.Locale.US, "%.1f", targetTempC.coerceIn(10.0, 38.0)).toDouble())
                        put("temperature", String.format(java.util.Locale.US, "%.1f", targetTempC.coerceIn(10.0, 38.0)).toDouble())
                    }
                    if (mode != null) {
                        put("mode", mode.name.lowercase())
                        put("hvac_mode", mode.name)
                    }
                }.toString()
            }
        }
    }

    fun buildLockCommandPayload(
        format: MqttPayloadFormat,
        locked: Boolean
    ): String {
        return when (format) {
            MqttPayloadFormat.RAW -> if (locked) "LOCK" else "UNLOCK"
            MqttPayloadFormat.JSON -> JSONObject().apply {
                put("state", if (locked) "LOCK" else "UNLOCK")
                put("locked", locked)
            }.toString()
        }
    }

    fun applyTelemetryPayload(
        device: FirestoreSmartDevice,
        rawPayload: String
    ): FirestoreSmartDevice? {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return null

        return if (trimmed.startsWith("{")) {
            parseJsonTelemetry(device, trimmed)
        } else {
            parseRawTelemetry(device, trimmed)
        }
    }

    private fun parseJsonTelemetry(
        device: FirestoreSmartDevice,
        jsonText: String
    ): FirestoreSmartDevice? {
        val obj = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        var updated = device.copy(online = true)
        var changed = false

        when (device.typeEnum) {
            SmartDeviceType.LIGHT -> {
                if (obj.has("state")) {
                    val st = obj.optString("state").uppercase()
                    if (st == "ON" || st == "TRUE" || st == "1") {
                        updated = updated.copy(powerOn = true)
                        changed = true
                    } else if (st == "OFF" || st == "FALSE" || st == "0") {
                        updated = updated.copy(powerOn = false)
                        changed = true
                    }
                } else if (obj.has("powerOn")) {
                    updated = updated.copy(powerOn = obj.optBoolean("powerOn", updated.powerOn))
                    changed = true
                }
                if (obj.has("brightness_pct")) {
                    val pct = obj.optInt("brightness_pct", updated.brightnessPercent).coerceIn(0, 100)
                    updated = updated.copy(brightnessPercent = pct, powerOn = pct > 0 && updated.powerOn)
                    changed = true
                } else if (obj.has("brightness")) {
                    val raw = obj.optInt("brightness", 255)
                    val pct = if (raw > 100) ((raw * 100) / 255).coerceIn(0, 100) else raw.coerceIn(0, 100)
                    updated = updated.copy(brightnessPercent = pct)
                    changed = true
                }
            }
            SmartDeviceType.THERMOSTAT -> {
                val targetKey = listOf("target_temp", "temperature", "targetTempC").firstOrNull { obj.has(it) }
                if (targetKey != null) {
                    val t = obj.optDouble(targetKey, updated.targetTempC)
                    if (!t.isNaN()) {
                        updated = updated.copy(targetTempC = t.coerceIn(10.0, 38.0))
                        changed = true
                    }
                }
                val currentKey = listOf("current_temp", "current_temperature", "currentTempC", "ambient_temp").firstOrNull { obj.has(it) }
                if (currentKey != null) {
                    val c = obj.optDouble(currentKey, updated.currentTempC)
                    if (!c.isNaN()) {
                        updated = updated.copy(currentTempC = c.coerceIn(-20.0, 60.0))
                        changed = true
                    }
                }
                val modeKey = listOf("hvac_mode", "mode", "thermostatMode").firstOrNull { obj.has(it) }
                if (modeKey != null) {
                    val mode = ThermostatMode.fromRaw(obj.optString(modeKey))
                    updated = updated.copy(thermostatMode = mode.name, powerOn = mode != ThermostatMode.OFF)
                    changed = true
                }
            }
            SmartDeviceType.SMART_LOCK -> {
                if (obj.has("locked")) {
                    updated = updated.copy(locked = obj.optBoolean("locked", updated.locked))
                    changed = true
                } else if (obj.has("state")) {
                    val st = obj.optString("state").uppercase()
                    when (st) {
                        "LOCK", "LOCKED" -> {
                            updated = updated.copy(locked = true)
                            changed = true
                        }
                        "UNLOCK", "UNLOCKED" -> {
                            updated = updated.copy(locked = false)
                            changed = true
                        }
                    }
                }
            }
        }

        if (obj.has("online")) {
            updated = updated.copy(online = obj.optBoolean("online", true))
            changed = true
        }
        return if (changed) updated else null
    }

    private fun parseRawTelemetry(
        device: FirestoreSmartDevice,
        raw: String
    ): FirestoreSmartDevice? {
        val upper = raw.uppercase()
        return when (device.typeEnum) {
            SmartDeviceType.LIGHT -> {
                val pct = raw.toIntOrNull()
                when {
                    upper == "ON" || upper == "TRUE" -> device.copy(powerOn = true, online = true)
                    upper == "OFF" || upper == "FALSE" -> device.copy(powerOn = false, online = true)
                    pct != null -> device.copy(brightnessPercent = pct.coerceIn(0, 100), powerOn = pct > 0, online = true)
                    else -> null
                }
            }
            SmartDeviceType.THERMOSTAT -> {
                val temp = raw.toDoubleOrNull()
                when {
                    temp != null -> device.copy(currentTempC = temp.coerceIn(-20.0, 60.0), online = true)
                    upper in listOf("COOL", "HEAT", "AUTO", "OFF") ->
                        device.copy(thermostatMode = upper, powerOn = upper != "OFF", online = true)
                    else -> null
                }
            }
            SmartDeviceType.SMART_LOCK -> {
                when (upper) {
                    "LOCK", "LOCKED", "TRUE" -> device.copy(locked = true, online = true)
                    "UNLOCK", "UNLOCKED", "FALSE" -> device.copy(locked = false, online = true)
                    else -> null
                }
            }
        }
    }
}
