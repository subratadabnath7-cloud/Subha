package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FirestoreDailyGoal
import com.example.data.model.FirestoreReminder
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TaskDashboardRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(db.app)
) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val todayDateString: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun goalsCollection(userId: String) =
        db.collection("users").document(userId).collection("daily_goals")

    private fun remindersCollection(userId: String) =
        db.collection("users").document(userId).collection("reminders")

    // ---------------- Daily Goals ----------------

    fun observeDailyGoals(userIdOverride: String? = null): Flow<List<FirestoreDailyGoal>> = flow {
        val targetUid = userIdOverride ?: auth.currentUser?.uid ?: "unauthenticated_probe"
        val path = "users/$targetUid/daily_goals"
        goalsCollection(targetUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot -> snapshot.toObjects(FirestoreDailyGoal::class.java) }
            .catch { error ->
                if (error is CancellationException && unwrapFirestoreException(error) == null) {
                    throw error
                }
                handleFirestoreError(error, OperationType.LIST, path, auth)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun addDailyGoal(
        title: String,
        category: String = "Productivity",
        priority: String = "medium",
        dateString: String = todayDateString
    ): Result<String> {
        val trimmed = title.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Goal title cannot be blank"))
        }
        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to add daily goals.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.CREATE, "users/unauthenticated/daily_goals", auth)
            return Result.failure(ex)
        }
        val docRef = goalsCollection(uid).document()
        val path = "users/$uid/daily_goals/${docRef.id}"
        return try {
            val normalizedPriority = when (priority.lowercase()) {
                "low", "medium", "high" -> priority.lowercase()
                else -> "medium"
            }
            val payload = mapOf(
                "userId" to uid,
                "title" to trimmed.take(200),
                "category" to category.ifBlank { "Productivity" }.take(60),
                "isCompleted" to false,
                "dateString" to dateString.take(10).padEnd(10, '0'),
                "priority" to normalizedPriority,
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

    suspend fun getDailyGoalById(
        goalId: String,
        ownerUserIdOverride: String? = null
    ): Result<FirestoreDailyGoal?> {
        val targetUid = ownerUserIdOverride ?: auth.currentUser?.uid ?: "unauthenticated_probe"
        val path = "users/$targetUid/daily_goals/$goalId"
        return try {
            val snapshot = goalsCollection(targetUid).document(goalId).get().await()
            Result.success(if (snapshot.exists()) snapshot.toObject(FirestoreDailyGoal::class.java) else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path, auth)
            Result.failure(e)
        }
    }

    suspend fun toggleDailyGoal(goalId: String, isCompleted: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to update daily goals.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.UPDATE, "users/unauthenticated/daily_goals/$goalId", auth)
            return Result.failure(ex)
        }
        val path = "users/$uid/daily_goals/$goalId"
        return try {
            goalsCollection(uid).document(goalId).update(
                mapOf(
                    "isCompleted" to isCompleted,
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

    suspend fun deleteDailyGoal(goalId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to delete daily goals.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.DELETE, "users/unauthenticated/daily_goals/$goalId", auth)
            return Result.failure(ex)
        }
        val path = "users/$uid/daily_goals/$goalId"
        return try {
            goalsCollection(uid).document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }

    // ---------------- Upcoming Reminders ----------------

    fun observeReminders(userIdOverride: String? = null): Flow<List<FirestoreReminder>> = flow {
        val targetUid = userIdOverride ?: auth.currentUser?.uid ?: "unauthenticated_probe"
        val path = "users/$targetUid/reminders"
        remindersCollection(targetUid)
            .orderBy("dueAtMillis", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot -> snapshot.toObjects(FirestoreReminder::class.java) }
            .catch { error ->
                if (error is CancellationException && unwrapFirestoreException(error) == null) {
                    throw error
                }
                handleFirestoreError(error, OperationType.LIST, path, auth)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun addReminder(
        title: String,
        notes: String = "",
        dueAtMillis: Long = System.currentTimeMillis() + 3_600_000L,
        category: String = "General",
        priority: String = "medium"
    ): Result<String> {
        val trimmed = title.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Reminder title cannot be blank"))
        }
        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to add reminders.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.CREATE, "users/unauthenticated/reminders", auth)
            return Result.failure(ex)
        }
        val docRef = remindersCollection(uid).document()
        val path = "users/$uid/reminders/${docRef.id}"
        return try {
            val normalizedPriority = when (priority.lowercase()) {
                "low", "medium", "high" -> priority.lowercase()
                else -> "medium"
            }
            val payload = mapOf(
                "userId" to uid,
                "title" to trimmed.take(200),
                "notes" to notes.trim().take(1000),
                "dueAtMillis" to dueAtMillis.coerceAtLeast(0L),
                "category" to category.ifBlank { "General" }.take(60),
                "isCompleted" to false,
                "priority" to normalizedPriority,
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

    suspend fun getReminderById(
        reminderId: String,
        ownerUserIdOverride: String? = null
    ): Result<FirestoreReminder?> {
        val targetUid = ownerUserIdOverride ?: auth.currentUser?.uid ?: "unauthenticated_probe"
        val path = "users/$targetUid/reminders/$reminderId"
        return try {
            val snapshot = remindersCollection(targetUid).document(reminderId).get().await()
            Result.success(if (snapshot.exists()) snapshot.toObject(FirestoreReminder::class.java) else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path, auth)
            Result.failure(e)
        }
    }

    suspend fun toggleReminder(reminderId: String, isCompleted: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to update reminders.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.UPDATE, "users/unauthenticated/reminders/$reminderId", auth)
            return Result.failure(ex)
        }
        val path = "users/$uid/reminders/$reminderId"
        return try {
            remindersCollection(uid).document(reminderId).update(
                mapOf(
                    "isCompleted" to isCompleted,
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

    suspend fun deleteReminder(reminderId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            val ex = FirebaseFirestoreException(
                "User must be signed in to delete reminders.",
                FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
            handleFirestoreError(ex, OperationType.DELETE, "users/unauthenticated/reminders/$reminderId", auth)
            return Result.failure(ex)
        }
        val path = "users/$uid/reminders/$reminderId"
        return try {
            remindersCollection(uid).document(reminderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }
}
