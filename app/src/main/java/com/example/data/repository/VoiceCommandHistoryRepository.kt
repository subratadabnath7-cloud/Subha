package com.example.data.repository

import android.content.Context
import com.example.data.local.JarvisRoomDatabase
import com.example.data.local.VoiceCommandHistoryDao
import com.example.data.local.VoiceCommandHistoryEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

/**
 * Room-backed repository managing JARVIS's recent voice command history so users
 * can inspect, pin, delete, or replay past commands inside the HUD.
 */
class VoiceCommandHistoryRepository internal constructor(
    private val dao: VoiceCommandHistoryDao
) {
    constructor(context: Context) : this(
        JarvisRoomDatabase.getInstance(context).voiceCommandHistoryDao()
    )

    val recentCommands: Flow<List<VoiceCommandHistoryEntity>> = dao.observeRecentCommands(limit = 30)

    suspend fun getRecentCommandsSnapshot(limit: Int = 30): List<VoiceCommandHistoryEntity> {
        return dao.getRecentCommandsList(limit)
    }

    suspend fun recordCommand(
        commandText: String,
        language: String,
        actionCategory: String,
        responseSummary: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Long {
        val cleanText = commandText.trim()
        if (cleanText.isEmpty()) return -1L

        return try {
            val existing = dao.findByCommandText(cleanText)
            if (existing != null) {
                val updated = existing.copy(
                    commandText = cleanText,
                    language = language,
                    actionCategory = actionCategory,
                    responseSummary = responseSummary.ifBlank { existing.responseSummary },
                    executedCount = existing.executedCount + 1,
                    executedAt = timestamp
                )
                dao.updateCommand(updated)
                existing.id
            } else {
                dao.insertCommand(
                    VoiceCommandHistoryEntity(
                        commandText = cleanText,
                        language = language,
                        actionCategory = actionCategory,
                        responseSummary = responseSummary,
                        executedCount = 1,
                        isPinned = false,
                        executedAt = timestamp
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        }
    }

    suspend fun setPinned(id: Long, pinned: Boolean) {
        dao.setPinned(id, pinned)
    }

    suspend fun deleteEntry(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearHistory() {
        dao.clearHistory()
    }
}
