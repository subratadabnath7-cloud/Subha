package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FirestoreVoiceInteraction
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Firestore-backed repository for the HUD Voice Interaction History tab.
 * Persists user voice/text command transcripts paired with JARVIS responses under:
 * /users/{uid}/voice_interactions/{interactionId}
 */
class VoiceInteractionFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(db.app)
) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun interactionsCollection(userId: String) =
        db.collection("users").document(userId).collection("voice_interactions")

    fun observeVoiceInteractions(
        userIdOverride: String? = null,
        limitCount: Long = 100L
    ): Flow<List<FirestoreVoiceInteraction>> = flow {
        val targetUid = userIdOverride ?: auth.currentUser?.uid ?: "unauthenticated_probe"
        val path = "users/$targetUid/voice_interactions"
        interactionsCollection(targetUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount.coerceIn(1L, 200L))
            .snapshots()
            .map { snapshot -> snapshot.toObjects(FirestoreVoiceInteraction::class.java) }
            .catch { error ->
                if (error is CancellationException && unwrapFirestoreException(error) == null) {
                    throw error
                }
                handleFirestoreError(error, OperationType.LIST, path, auth)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun recordVoiceInteraction(
        commandTranscript: String,
        jarvisResponse: String,
        language: String = "en",
        actionCategory: String = "chat",
        isPinned: Boolean = false
    ): Result<String> {
        val trimmedCommand = commandTranscript.trim()
        val trimmedResponse = jarvisResponse.trim()
        if (trimmedCommand.isBlank() || trimmedResponse.isBlank()) {
            return Result.failure(IllegalArgumentException("Command transcript and response cannot be blank"))
        }

        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to record voice interaction history.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.CREATE, "users/unauthenticated/voice_interactions", auth)
            return Result.failure(ex)
        }

        val docRef = interactionsCollection(uid).document()
        val path = "users/$uid/voice_interactions/${docRef.id}"
        return try {
            val normalizedLang = when (language.lowercase()) {
                "hi", "bn" -> language.lowercase()
                else -> "en"
            }
            val normalizedCategory = actionCategory.trim().ifBlank { "chat" }.take(50)
            val payload = mapOf(
                "userId" to uid,
                "commandTranscript" to trimmedCommand.take(2000),
                "jarvisResponse" to trimmedResponse.take(10000),
                "language" to normalizedLang,
                "actionCategory" to normalizedCategory,
                "isPinned" to isPinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun getVoiceInteractionById(
        interactionId: String,
        ownerUserIdOverride: String? = null
    ): Result<FirestoreVoiceInteraction?> {
        val targetUid = ownerUserIdOverride ?: auth.currentUser?.uid ?: "unauthenticated_probe"
        val path = "users/$targetUid/voice_interactions/$interactionId"
        return try {
            val snapshot = interactionsCollection(targetUid).document(interactionId).get().await()
            Result.success(if (snapshot.exists()) snapshot.toObject(FirestoreVoiceInteraction::class.java) else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path, auth)
            Result.failure(e)
        }
    }

    suspend fun togglePinned(interactionId: String, isPinned: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to update voice interaction history.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.UPDATE, "users/unauthenticated/voice_interactions/$interactionId", auth)
            return Result.failure(ex)
        }
        val path = "users/$uid/voice_interactions/$interactionId"
        return try {
            interactionsCollection(uid).document(interactionId).update(
                mapOf(
                    "isPinned" to isPinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteVoiceInteraction(interactionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to delete voice interaction history.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.DELETE, "users/unauthenticated/voice_interactions/$interactionId", auth)
            return Result.failure(ex)
        }
        val path = "users/$uid/voice_interactions/$interactionId"
        return try {
            interactionsCollection(uid).document(interactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun clearVoiceInteractions(): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to clear voice interaction history.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.DELETE, "users/unauthenticated/voice_interactions", auth)
            return Result.failure(ex)
        }
        val path = "users/$uid/voice_interactions"
        return try {
            val snapshot = interactionsCollection(uid).limit(100).get().await()
            if (!snapshot.isEmpty) {
                val batch = db.batch()
                snapshot.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }
}
