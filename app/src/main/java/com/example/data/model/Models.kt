package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val preferredLanguage: String = "en",
    val vivoControlEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class JarvisMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val key: String = "",
    val fact: String = "",
    val category: String = "general",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user", // "user" or "jarvis"
    val content: String = "",
    val language: String = "en", // "en", "hi", "bn"
    val commandType: String = "chat", // "chat", "device_control", "web_search", "memory"
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class VivoDeviceStatus(
    val batteryLevel: Int = 100,
    val isCharging: Boolean = false,
    val isTorchOn: Boolean = false,
    val currentVolume: Int = 5,
    val maxVolume: Int = 15,
    val isMuted: Boolean = false,
    val manufacturer: String = "Vivo",
    val modelName: String = "Device",
    val isVivoDevice: Boolean = false
)

data class SearchWebResult(
    val query: String,
    val title: String,
    val snippet: String,
    val url: String,
    val source: String = "DuckDuckGo"
)

@IgnoreExtraProperties
data class FirestoreDailyGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Productivity",
    @get:PropertyName("isCompleted") val isCompleted: Boolean = false,
    val dateString: String = "",
    val priority: String = "medium",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class FirestoreReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val dueAtMillis: Long = 0L,
    val category: String = "General",
    @get:PropertyName("isCompleted") val isCompleted: Boolean = false,
    val priority: String = "medium",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class FirestoreVoiceInteraction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val commandTranscript: String = "",
    val jarvisResponse: String = "",
    val language: String = "en",
    val actionCategory: String = "chat",
    @get:PropertyName("isPinned") val isPinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
