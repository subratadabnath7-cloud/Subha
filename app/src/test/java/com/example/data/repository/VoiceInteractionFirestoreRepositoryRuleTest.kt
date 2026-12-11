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

class VoiceInteractionFirestoreRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun recordObservePinAndDeleteVoiceInteractions_authenticatedOwner_emitsRealtimeUpdates() = runBlocking {
        signInTestUser(ALICE_EMAIL)
        val repository = VoiceInteractionFirestoreRepository(firestore, auth)

        val addResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.recordVoiceInteraction(
                commandTranscript = "Analyze NIFTY50 stock",
                jarvisResponse = "NIFTY50 is trading at 24685 with bullish RSI momentum.",
                language = "en",
                actionCategory = "stock_analysis"
            )
        }
        assertTrue("Expected recordVoiceInteraction to succeed: ${addResult.exceptionOrNull()}", addResult.isSuccess)
        val interactionId = addResult.getOrThrow()
        assertTrue(interactionId.isNotEmpty())

        val interactions = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeVoiceInteractions().first { list -> list.any { it.id == interactionId } }
        }
        val created = interactions.firstOrNull { it.id == interactionId }
        assertNotNull(created)
        assertEquals("Analyze NIFTY50 stock", created?.commandTranscript)
        assertEquals("NIFTY50 is trading at 24685 with bullish RSI momentum.", created?.jarvisResponse)
        assertEquals("en", created?.language)
        assertEquals("stock_analysis", created?.actionCategory)
        assertEquals(false, created?.isPinned)

        val pinResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.togglePinned(interactionId, true)
        }
        assertTrue(pinResult.isSuccess)

        val updated = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeVoiceInteractions().first { list ->
                list.any { it.id == interactionId && it.isPinned }
            }
        }
        assertEquals(true, updated.first { it.id == interactionId }.isPinned)

        val deleteResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.deleteVoiceInteraction(interactionId)
        }
        assertTrue(deleteResult.isSuccess)
    }

    @Test
    fun getVoiceInteraction_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = VoiceInteractionFirestoreRepository(firestore, auth)
        val interactionId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.recordVoiceInteraction(
                commandTranscript = "टॉर्च चालू करो",
                jarvisResponse = "टॉर्च चालू कर दी गई है।",
                language = "hi",
                actionCategory = "device_control"
            ).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = VoiceInteractionFirestoreRepository(firestore, auth)

        val crossUserRead = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.getVoiceInteractionById(interactionId, ownerUserIdOverride = aliceUid)
        }
        assertTrue(crossUserRead.isFailure)
        val ex = crossUserRead.exceptionOrNull()?.unwrapFirestoreException()
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, ex?.code)
    }

    @Test
    fun observeVoiceInteractions_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        auth.signOut()
        val repository = VoiceInteractionFirestoreRepository(firestore, auth)

        var caughtError: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeVoiceInteractions(userIdOverride = aliceUid).first()
            }
        } catch (e: Throwable) {
            caughtError = e
        }
        assertNotNull("Expected PERMISSION_DENIED when signed out", caughtError)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            caughtError?.unwrapFirestoreException()?.code
        )
    }

    private companion object {
        const val ALICE_EMAIL = "alice_voice_hist@test.com"
        const val BOB_EMAIL = "bob_voice_hist@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3000L
    }
}
