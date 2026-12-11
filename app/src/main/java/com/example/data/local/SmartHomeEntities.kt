package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.data.model.FirestoreSmartDevice
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "smart_devices")
data class SmartDeviceEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val room: String,
    val deviceType: String,
    val protocol: String,
    val commandTopic: String,
    val stateTopic: String,
    val payloadFormat: String,
    val powerOn: Boolean,
    val brightnessPercent: Int,
    val targetTempC: Double,
    val currentTempC: Double,
    val thermostatMode: String,
    val locked: Boolean,
    val online: Boolean,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): FirestoreSmartDevice = FirestoreSmartDevice(
        id = id,
        userId = userId,
        name = name,
        room = room,
        deviceType = deviceType,
        protocol = protocol,
        commandTopic = commandTopic,
        stateTopic = stateTopic,
        payloadFormat = payloadFormat,
        powerOn = powerOn,
        brightnessPercent = brightnessPercent.coerceIn(0, 100),
        targetTempC = targetTempC.coerceIn(10.0, 38.0),
        currentTempC = currentTempC.coerceIn(-20.0, 60.0),
        thermostatMode = thermostatMode,
        locked = locked,
        online = online
    )

    companion object {
        fun fromDomain(device: FirestoreSmartDevice): SmartDeviceEntity = SmartDeviceEntity(
            id = device.id,
            userId = device.userId,
            name = device.name,
            room = device.room,
            deviceType = device.deviceType,
            protocol = device.protocol,
            commandTopic = device.commandTopic,
            stateTopic = device.stateTopic,
            payloadFormat = device.payloadFormat,
            powerOn = device.powerOn,
            brightnessPercent = device.brightnessPercent.coerceIn(0, 100),
            targetTempC = device.targetTempC.coerceIn(10.0, 38.0),
            currentTempC = device.currentTempC.coerceIn(-20.0, 60.0),
            thermostatMode = device.thermostatMode,
            locked = device.locked,
            online = device.online,
            updatedAtMillis = System.currentTimeMillis()
        )
    }
}

@Dao
interface SmartDeviceDao {
    @Query("SELECT * FROM smart_devices ORDER BY room ASC, name ASC")
    fun observeAllDevices(): Flow<List<SmartDeviceEntity>>

    @Query("SELECT * FROM smart_devices ORDER BY room ASC, name ASC")
    suspend fun getAllDevicesOnce(): List<SmartDeviceEntity>

    @Query("SELECT * FROM smart_devices WHERE id = :id LIMIT 1")
    suspend fun getDeviceById(id: String): SmartDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: SmartDeviceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevices(devices: List<SmartDeviceEntity>)

    @Query("DELETE FROM smart_devices WHERE id = :id")
    suspend fun deleteDeviceById(id: String)

    @Query("DELETE FROM smart_devices")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM smart_devices")
    suspend fun countDevices(): Int
}
