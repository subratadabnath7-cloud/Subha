package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationHistoryDao {
    @Query("SELECT * FROM conversation_history ORDER BY createdAt ASC, id ASC LIMIT :limit")
    fun observeConversationHistory(limit: Int = 200): Flow<List<ConversationTurnEntity>>

    @Query("SELECT * FROM conversation_history WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    fun observeSessionHistory(sessionId: String): Flow<List<ConversationTurnEntity>>

    @Query("SELECT * FROM conversation_history ORDER BY createdAt DESC, id DESC LIMIT :limit")
    suspend fun getRecentTurnsSnapshot(limit: Int = 12): List<ConversationTurnEntity>

    @Query("SELECT * FROM conversation_history WHERE LOWER(content) LIKE '%' || LOWER(:query) || '%' ORDER BY createdAt DESC")
    fun searchConversationHistory(query: String): Flow<List<ConversationTurnEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTurn(turn: ConversationTurnEntity): Long

    @Query("DELETE FROM conversation_history WHERE id = :id")
    suspend fun deleteTurnById(id: Long)

    @Query("DELETE FROM conversation_history WHERE sessionId = :sessionId")
    suspend fun clearSession(sessionId: String)

    @Query("DELETE FROM conversation_history")
    suspend fun clearConversationHistory()

    @Query("SELECT COUNT(*) FROM conversation_history")
    suspend fun countTurns(): Int
}

@Dao
interface LongTermMemoryDao {
    @Query("SELECT * FROM long_term_memories ORDER BY importanceScore DESC, updatedAt DESC")
    fun observeMemories(): Flow<List<LongTermMemoryEntity>>

    @Query(
        "SELECT * FROM long_term_memories " +
            "WHERE LOWER(memoryKey) LIKE '%' || LOWER(:query) || '%' " +
            "OR LOWER(fact) LIKE '%' || LOWER(:query) || '%' " +
            "OR LOWER(category) LIKE '%' || LOWER(:query) || '%' " +
            "ORDER BY importanceScore DESC, updatedAt DESC"
    )
    fun searchMemories(query: String): Flow<List<LongTermMemoryEntity>>

    @Query("SELECT * FROM long_term_memories ORDER BY importanceScore DESC, updatedAt DESC LIMIT :limit")
    suspend fun getTopMemoriesList(limit: Int = 25): List<LongTermMemoryEntity>

    @Query("SELECT * FROM long_term_memories WHERE LOWER(TRIM(memoryKey)) = LOWER(TRIM(:key)) LIMIT 1")
    suspend fun findByKey(key: String): LongTermMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: LongTermMemoryEntity): Long

    @Query("DELETE FROM long_term_memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM long_term_memories WHERE cloudMemoryId = :cloudMemoryId")
    suspend fun deleteByCloudId(cloudMemoryId: String)

    @Query("DELETE FROM long_term_memories")
    suspend fun clearMemories()

    @Query("SELECT COUNT(*) FROM long_term_memories")
    suspend fun countMemories(): Int
}
