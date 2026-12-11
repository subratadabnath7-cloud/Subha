package com.example.data.repository

import android.content.Context
import com.example.data.local.DictionaryMappingEntity
import com.example.data.local.JarvisRoomDatabase
import com.example.data.local.OfflineCommandEntity
import com.example.device.FlashlightManager
import com.example.device.KnownApp
import com.example.device.SettingType
import com.example.device.VivoDeviceManager
import com.example.device.VolumeDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface OfflineExecutionResult {
    data class Success(val message: String, val actionType: String, val command: OfflineCommandEntity) : OfflineExecutionResult
    data class PomodoroTrigger(val minutes: Int, val message: String) : OfflineExecutionResult
    data class StopPomodoro(val message: String) : OfflineExecutionResult
    object NoMatch : OfflineExecutionResult
}

class OfflineCommandRepository(
    private val context: Context,
    private val flashlightManager: FlashlightManager,
    private val deviceManager: VivoDeviceManager
) {
    private val database = JarvisRoomDatabase.getInstance(context)
    private val commandDao = database.offlineCommandDao()
    private val dictionaryDao = database.dictionaryMappingDao()

    val allCommands: Flow<List<OfflineCommandEntity>> = commandDao.getAllCommands()
    val allDictionaryMappings: Flow<List<DictionaryMappingEntity>> = dictionaryDao.getAllMappings()

    init {
        // Ensure database is seeded
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            if (commandDao.countCommands() == 0) {
                JarvisRoomDatabase.seedInitialData(database)
            }
        }
    }

    suspend fun matchAndExecuteOffline(
        recognizedSpeech: String,
        currentLanguage: String
    ): OfflineExecutionResult = withContext(Dispatchers.IO) {
        if (commandDao.countCommands() == 0) {
            JarvisRoomDatabase.seedInitialData(database)
        }
        val clean = recognizedSpeech.trim().lowercase()
        val commands = commandDao.getAllCommandsList()

        // 1. Direct or contains match
        val matched = commands.firstOrNull { cmd ->
            val pat = cmd.pattern.lowercase()
            clean == pat || clean.contains(pat) || pat.contains(clean)
        }

        if (matched != null) {
            executeCommandAction(matched, currentLanguage)
        } else {
            // Check dictionary translation match
            val dictMatches = dictionaryDao.searchDictionary(clean)
            if (dictMatches.isNotEmpty()) {
                val first = dictMatches.first()
                val response = when (currentLanguage) {
                    "hi" -> "शब्दकोश मिलान: ${first.hindiTerm} (${first.category})"
                    "bn" -> "অভিধান মিল: ${first.bengaliTerm} (${first.category})"
                    else -> "Dictionary Match: ${first.englishTerm} (${first.category})"
                }
                OfflineExecutionResult.Success(
                    message = response,
                    actionType = "DICTIONARY",
                    command = OfflineCommandEntity(
                        pattern = clean,
                        language = currentLanguage,
                        actionType = "DICTIONARY",
                        responseTemplate = response
                    )
                )
            } else {
                OfflineExecutionResult.NoMatch
            }
        }
    }

    private fun executeCommandAction(
        command: OfflineCommandEntity,
        language: String
    ): OfflineExecutionResult {
        return when (command.actionType) {
            "FLASHLIGHT_ON" -> {
                val (_, msg) = flashlightManager.setTorchMode(true)
                deviceManager.toggleFlashlight(true)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "FLASHLIGHT_OFF" -> {
                val (_, msg) = flashlightManager.setTorchMode(false)
                deviceManager.toggleFlashlight(false)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "BATTERY" -> {
                val status = deviceManager.deviceStatus.value
                val msg = when (language) {
                    "hi" -> "बैटरी स्तर ${status.batteryLevel}% है। ${if (status.isCharging) "चार्जिंग चालू है।" else "स्टैंडबाय मोड।"}"
                    "bn" -> "বর্তমান ব্যাটারি চার্জ ${status.batteryLevel}%। ${if (status.isCharging) "চার্জ হচ্ছে।" else "স্ট্যান্ডবাই মোড।"}"
                    else -> "Battery is at ${status.batteryLevel}%, currently ${if (status.isCharging) "charging" else "discharging"}."
                }
                OfflineExecutionResult.Success(msg, command.actionType, command)
            }
            "VOLUME_UP" -> {
                val msg = deviceManager.setVolume(VolumeDirection.UP)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "VOLUME_DOWN" -> {
                val msg = deviceManager.setVolume(VolumeDirection.DOWN)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "VOLUME_MUTE" -> {
                val msg = deviceManager.setVolume(VolumeDirection.MUTE)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "VOLUME_UNMUTE" -> {
                val msg = deviceManager.setVolume(VolumeDirection.UNMUTE)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "POMODORO_START" -> {
                val minutes = command.parameter.toIntOrNull() ?: 25
                OfflineExecutionResult.PomodoroTrigger(minutes, command.responseTemplate)
            }
            "POMODORO_STOP" -> {
                OfflineExecutionResult.StopPomodoro(command.responseTemplate)
            }
            "APP_YOUTUBE" -> {
                val msg = deviceManager.openApp(KnownApp.YOUTUBE)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "APP_CAMERA" -> {
                val msg = deviceManager.openApp(KnownApp.CAMERA)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "APP_WHATSAPP" -> {
                val msg = deviceManager.openApp(KnownApp.WHATSAPP)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "APP_SETTINGS" -> {
                val msg = deviceManager.openApp(KnownApp.SETTINGS)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "APP_CHROME" -> {
                val msg = deviceManager.openApp(KnownApp.CHROME)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "APP_DIALER" -> {
                val msg = deviceManager.openApp(KnownApp.DIALER)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "SETTING_WIFI" -> {
                val msg = deviceManager.openSystemSetting(SettingType.WIFI)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "SETTING_BT" -> {
                val msg = deviceManager.openSystemSetting(SettingType.BLUETOOTH)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "VIBRATE" -> {
                val msg = deviceManager.vibratePhone(400L)
                OfflineExecutionResult.Success(command.responseTemplate.ifEmpty { msg }, command.actionType, command)
            }
            "IDENTITY" -> {
                OfflineExecutionResult.Success(command.responseTemplate, command.actionType, command)
            }
            else -> {
                OfflineExecutionResult.Success(command.responseTemplate, command.actionType, command)
            }
        }
    }
}
