package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskDashboardRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun addAndObserveDailyGoals_authenticatedOwner_emitsRealtimeUpdates() = runBlocking {
        signInTestUser(ALICE_EMAIL)
        val repository = TaskDashboardRepository(firestore, auth)

        val addResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addDailyGoal(
                title = "Verify Jarvis HUD Task Sync",
                category = "Engineering",
                priority = "high"
            )
        }
        assertTrue("Expected addDailyGoal to succeed: ${addResult.exceptionOrNull()}", addResult.isSuccess)
        val goalId = addResult.getOrThrow()
        assertTrue(goalId.isNotEmpty())

        val goals = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeDailyGoals().first { list -> list.any { it.id == goalId } }
        }
        val created = goals.firstOrNull { it.id == goalId }
        assertNotNull(created)
        assertEquals("Verify Jarvis HUD Task Sync", created?.title)
        assertEquals("high", created?.priority)

        val toggleResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.toggleDailyGoal(goalId, true)
        }
        assertTrue(toggleResult.isSuccess)

        val updatedGoals = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeDailyGoals().first { list -> list.any { it.id == goalId && it.isCompleted } }
        }
        assertEquals(true, updatedGoals.first { it.id == goalId }.isCompleted)

        val deleteResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.deleteDailyGoal(goalId)
        }
        assertTrue(deleteResult.isSuccess)
    }

    @Test
    fun addAndObserveReminders_authenticatedOwner_emitsOrderedUpdates() = runBlocking {
        signInTestUser(ALICE_EMAIL)
        val repository = TaskDashboardRepository(firestore, auth)

        val dueMillis = System.currentTimeMillis() + 7_200_000L
        val addResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addReminder(
                title = "Review Portfolio Thresholds",
                notes = "Check RELIANCE & NIFTY50",
                dueAtMillis = dueMillis,
                category = "Market",
                priority = "high"
            )
        }
        assertTrue("Expected addReminder to succeed: ${addResult.exceptionOrNull()}", addResult.isSuccess)
        val reminderId = addResult.getOrThrow()

        val reminders = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeReminders().first { list -> list.any { it.id == reminderId } }
        }
        val created = reminders.firstOrNull { it.id == reminderId }
        assertNotNull(created)
        assertEquals("Review Portfolio Thresholds", created?.title)
        assertEquals(dueMillis, created?.dueAtMillis)

        val toggleResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.toggleReminder(reminderId, true)
        }
        assertTrue(toggleResult.isSuccess)

        val updatedReminders = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeReminders().first { list -> list.any { it.id == reminderId && it.isCompleted } }
        }
        assertEquals(true, updatedReminders.first { it.id == reminderId }.isCompleted)

        val deleteResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.deleteReminder(reminderId)
        }
        assertTrue(deleteResult.isSuccess)
    }

    @Test
    fun getGoalAndReminder_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = TaskDashboardRepository(firestore, auth)
        val goalId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.addDailyGoal("Alice Secret Objective").getOrThrow()
        }
        val reminderId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.addReminder("Alice Private Reminder").getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = TaskDashboardRepository(firestore, auth)

        val goalRead = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.getDailyGoalById(goalId, ownerUserIdOverride = aliceUid)
        }
        assertTrue(goalRead.isFailure)
        val goalFirestoreEx = goalRead.exceptionOrNull()?.unwrapFirestoreException()
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, goalFirestoreEx?.code)

        val reminderRead = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.getReminderById(reminderId, ownerUserIdOverride = aliceUid)
        }
        assertTrue(reminderRead.isFailure)
        val reminderFirestoreEx = reminderRead.exceptionOrNull()?.unwrapFirestoreException()
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, reminderFirestoreEx?.code)
    }

    @Test
    fun observeDashboardStreams_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        auth.signOut()
        val repository = TaskDashboardRepository(firestore, auth)

        var caughtGoalError: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeDailyGoals(userIdOverride = aliceUid).first()
            }
        } catch (e: Throwable) {
            caughtGoalError = e
        }
        assertNotNull("Expected PERMISSION_DENIED when observing goals signed out", caughtGoalError)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            caughtGoalError?.unwrapFirestoreException()?.code
        )

        var caughtReminderError: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeReminders(userIdOverride = aliceUid).first()
            }
        } catch (e: Throwable) {
            caughtReminderError = e
        }
        assertNotNull("Expected PERMISSION_DENIED when observing reminders signed out", caughtReminderError)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            caughtReminderError?.unwrapFirestoreException()?.code
        )
    }

    private companion object {
        const val ALICE_EMAIL = "alice_task_dash@test.com"
        const val BOB_EMAIL = "bob_task_dash@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3000L
    }
}
