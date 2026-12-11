package com.example.data.repository

import android.content.Context
import com.example.data.local.ConversationHistoryDao
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.JarvisRoomDatabase
import com.example.data.local.LongTermMemoryDao
import com.example.data.local.LongTermMemoryEntity
import com.example.data.local.UserPreferenceDao
import com.example.data.local.UserPreferenceEntity
import com.example.data.model.JarvisMemory
import kotlinx.coroutines.flow.Flow

/**
 * Room-backed Repository abstracting local conversation history, user preferences,
 * and long-term user memories so JARVIS maintains continuous context offline and across restarts.
 */
class LocalMemoryRepository(
    private val conversationHistoryDao: ConversationHistoryDao,
    private val longTermMemoryDao: LongTermMemoryDao,
    private val userPreferenceDao: UserPreferenceDao
) {
    constructor(context: Context) : this(
        conversationHistoryDao = JarvisRoomDatabase.getInstance(context).conversationHistoryDao(),
        longTermMemoryDao = JarvisRoomDatabase.getInstance(context).longTermMemoryDao(),
        userPreferenceDao = JarvisRoomDatabase.getInstance(context).userPreferenceDao()
    )

    val conversationHistory: Flow<List<ConversationTurnEntity>> =
        conversationHistoryDao.observeConversationHistory()

    val longTermMemories: Flow<List<LongTermMemoryEntity>> =
        longTermMemoryDao.observeMemories()

    val userPreferences: Flow<List<UserPreferenceEntity>> =
        userPreferenceDao.observeAllPreferences()

    fun observeSessionHistory(sessionId: String): Flow<List<ConversationTurnEntity>> =
        conversationHistoryDao.observeSessionHistory(sessionId)

    fun searchConversationHistory(query: String): Flow<List<ConversationTurnEntity>> =
        conversationHistoryDao.searchConversationHistory(query)

    fun searchMemories(query: String): Flow<List<LongTermMemoryEntity>> =
        longTermMemoryDao.searchMemories(query)

    suspend fun recordConversationTurn(
        role: String,
        content: String,
        language: String,
        commandType: String = "chat",
        sessionId: String = "default",
        userId: String = "local",
        isImportantMemory: Boolean = false,
        timestamp: Long = System.currentTimeMillis()
    ): Long {
        val trimmed = content.trim()
        if (trimmed.isBlank()) return -1L
        return conversationHistoryDao.insertTurn(
            ConversationTurnEntity(
                sessionId = sessionId,
                userId = userId,
                role = role,
                content = trimmed.take(10_000),
                language = language,
                commandType = commandType,
                isImportantMemory = isImportantMemory,
                createdAt = timestamp
            )
        )
    }

    suspend fun getRecentConversationTurns(limit: Int = 8): List<ConversationTurnEntity> {
        return conversationHistoryDao.getRecentTurnsSnapshot(limit).reversed()
    }

    suspend fun buildConversationContextSummary(limit: Int = 6): String {
        val turns = getRecentConversationTurns(limit)
        if (turns.isEmpty()) return ""
        return turns.joinToString("\n") { turn ->
            val speaker = if (turn.role == "user") "User" else "JARVIS"
            "$speaker (${turn.language}): ${turn.content.take(240)}"
        }
    }

    suspend fun deleteConversationTurn(id: Long) {
        conversationHistoryDao.deleteTurnById(id)
    }

    suspend fun clearConversationHistory() {
        conversationHistoryDao.clearConversationHistory()
    }

    suspend fun upsertLongTermMemory(
        key: String,
        fact: String,
        category: String = "Personal",
        importanceScore: Int = 5,
        language: String = "en",
        cloudMemoryId: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Long {
        val normalizedKey = key.trim().ifBlank { "Memory Note" }.take(100)
        val normalizedFact = fact.trim().take(2000)
        if (normalizedFact.isBlank()) return -1L

        val existing = longTermMemoryDao.findByKey(normalizedKey)
        val entity = if (existing != null) {
            existing.copy(
                fact = normalizedFact,
                category = category.trim().ifBlank { existing.category }.take(100),
                importanceScore = importanceScore.coerceIn(1, 10),
                language = language,
                cloudMemoryId = cloudMemoryId.ifBlank { existing.cloudMemoryId },
                updatedAt = timestamp
            )
        } else {
            LongTermMemoryEntity(
                cloudMemoryId = cloudMemoryId,
                memoryKey = normalizedKey,
                fact = normalizedFact,
                category = category.trim().ifBlank { "Personal" }.take(100),
                importanceScore = importanceScore.coerceIn(1, 10),
                language = language,
                createdAt = timestamp,
                updatedAt = timestamp
            )
        }
        return longTermMemoryDao.upsertMemory(entity)
    }

    suspend fun getTopMemoriesList(limit: Int = 25): List<LongTermMemoryEntity> {
        return longTermMemoryDao.getTopMemoriesList(limit)
    }

    suspend fun getMergedMemories(cloudMemories: List<JarvisMemory>): List<JarvisMemory> {
        val localMemories = longTermMemoryDao.getTopMemoriesList(30).map { entity ->
            JarvisMemory(
                id = entity.cloudMemoryId.ifBlank { "room_${entity.id}" },
                userId = "local",
                key = entity.memoryKey,
                fact = entity.fact,
                category = entity.category
            )
        }
        val combined = LinkedHashMap<String, JarvisMemory>()
        for (mem in cloudMemories) {
            combined["${mem.key.trim().lowercase()}|${mem.fact.trim().lowercase()}"] = mem
        }
        for (mem in localMemories) {
            val compositeKey = "${mem.key.trim().lowercase()}|${mem.fact.trim().lowercase()}"
            if (!combined.containsKey(compositeKey)) {
                combined[compositeKey] = mem
            }
        }
        return combined.values.toList()
    }

    suspend fun deleteLongTermMemory(id: Long) {
        longTermMemoryDao.deleteMemoryById(id)
    }

    suspend fun deleteLongTermMemoryByCloudId(cloudMemoryId: String) {
        if (cloudMemoryId.startsWith("room_")) {
            val localId = cloudMemoryId.removePrefix("room_").toLongOrNull()
            if (localId != null) {
                longTermMemoryDao.deleteMemoryById(localId)
            }
        } else if (cloudMemoryId.isNotBlank()) {
            longTermMemoryDao.deleteByCloudId(cloudMemoryId)
        }
    }

    suspend fun setUserPreference(key: String, value: String) {
        userPreferenceDao.setPreference(UserPreferenceEntity(key.trim(), value))
    }

    suspend fun getUserPreference(key: String): String? {
        return userPreferenceDao.getPreference(key.trim())
    }

    suspend fun getAllUserPreferences(): List<UserPreferenceEntity> {
        return userPreferenceDao.getAllPreferencesList()
    }

    suspend fun deleteUserPreference(key: String) {
        userPreferenceDao.deletePreference(key.trim())
    }

    suspend fun clearAllUserPreferences() {
        userPreferenceDao.clearPreferences()
    }
}
