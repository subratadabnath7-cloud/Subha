package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.JarvisMemory
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val TAG = "JarvisRepository"

class JarvisRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google to access Jarvis core.")
    }

    // ---------------- User Profile ----------------

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    Log.e(TAG, "Error observing user profile: ${error.message}", error)
                    if (error is CancellationException) throw error
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(displayName: String, email: String, language: String, vivoControl: Boolean) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val snapshot = docRef.get().await()

        if (!snapshot.exists()) {
            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName.ifBlank { "Agent" },
                "email" to email,
                "preferredLanguage" to language,
                "vivoControlEnabled" to vivoControl,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        } else {
            val updatePayload = mapOf(
                "displayName" to displayName.ifBlank { "Agent" },
                "email" to email,
                "preferredLanguage" to language,
                "vivoControlEnabled" to vivoControl,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updatePayload).await()
        }
    }

    // ---------------- Long-Term Memories ----------------

    fun observeMemories(): Flow<List<JarvisMemory>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(uid).collection("memories")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(JarvisMemory::class.java) }
                .catch { error ->
                    Log.e(TAG, "Error observing memories: ${error.message}", error)
                    if (error is CancellationException) throw error
                    throw error
                }
        )
    }

    suspend fun addMemory(key: String, fact: String, category: String = "general"): String {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("memories").document()
        val payload = mapOf(
            "userId" to uid,
            "key" to key.take(100),
            "fact" to fact.take(2000),
            "category" to category.take(100),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        return docRef.id
    }

    suspend fun updateMemory(memoryId: String, key: String, fact: String, category: String) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("memories").document(memoryId)
        val payload = mapOf(
            "key" to key.take(100),
            "fact" to fact.take(2000),
            "category" to category.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.update(payload).await()
    }

    suspend fun deleteMemory(memoryId: String) {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("memories").document(memoryId).delete().await()
    }

    suspend fun fetchAllMemoriesList(): List<JarvisMemory> {
        val uid = requireUserId()
        val snapshot = db.collection("users").document(uid).collection("memories")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .await()
        return snapshot.toObjects(JarvisMemory::class.java)
    }

    // ---------------- Chat Transmissions ----------------

    fun observeChatMessages(): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(uid).collection("chat_messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(ChatMessage::class.java) }
                .catch { error ->
                    Log.e(TAG, "Error observing chat messages: ${error.message}", error)
                    if (error is CancellationException) throw error
                    throw error
                }
        )
    }

    suspend fun saveChatMessage(role: String, content: String, language: String, commandType: String = "chat"): String {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("chat_messages").document()
        val payload = mapOf(
            "userId" to uid,
            "role" to role,
            "content" to content.take(10000),
            "language" to language,
            "commandType" to commandType,
            "createdAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        return docRef.id
    }

    suspend fun clearChatHistory() {
        val uid = requireUserId()
        val snapshot = db.collection("users").document(uid).collection("chat_messages").limit(100).get().await()
        val batch = db.batch()
        for (doc in snapshot.documents) {
            batch.delete(doc.reference)
        }
        batch.commit().await()
    }
}
