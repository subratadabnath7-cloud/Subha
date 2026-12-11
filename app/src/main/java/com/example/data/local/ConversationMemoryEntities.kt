package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity storing local multi-turn conversation history between the user and JARVIS
 * for offline continuity and long-term conversational context.
 */
@Entity(tableName = "conversation_history")
data class ConversationTurnEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sessionId: String = "default",
    val userId: String = "local",
    val role: String, // "user" or "jarvis"
    val content: String,
    val language: String = "en", // "en", "hi", "bn"
    val commandType: String = "chat", // "voice_query", "query", "device_control", "chat", "memory"
    val isImportantMemory: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Room entity storing persistent long-term user memories (facts, identity, habits, notes)
 * so JARVIS retains personal context locally across sessions and restarts.
 */
@Entity(tableName = "long_term_memories")
data class LongTermMemoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cloudMemoryId: String = "",
    val memoryKey: String,
    val fact: String,
    val category: String = "Personal",
    val importanceScore: Int = 5, // 1..10 priority for prompt context injection
    val language: String = "en",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
