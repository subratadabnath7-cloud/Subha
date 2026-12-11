package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.appcheck.configureAppCheck
import com.example.ui.JarvisViewModel
import com.example.ui.screens.JarvisMainScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.theme.JarvisTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : FragmentActivity() {

    private val viewModel: JarvisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandated App Check wiring with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        handleIncomingShareIntent(intent)

        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        viewModel.refreshBiometricCapability()
                        viewModel.refreshVoiceAssistantStatus()
                    }
                    Lifecycle.Event.ON_STOP -> viewModel.relockOnBackground()
                    else -> Unit
                }
            }
        )

        enableEdgeToEdge()

        setContent {
            val hudPrefs by viewModel.hudPreferences.collectAsState()
            JarvisTheme(hudThemeStyle = hudPrefs.themeStyle) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    JarvisAppContent(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedBody = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
            val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim()
            if (sharedBody.isNotBlank()) {
                viewModel.handleSharedIncomingText(
                    sender = sharedSubject.ifBlank { "Shared Contact" },
                    body = sharedBody
                )
            }
        } else if (intent.action == Intent.ACTION_ASSIST ||
            intent.getBooleanExtra(com.example.voice.VoiceInteractionBridge.EXTRA_WAKE_WORD_TRIGGERED, false)
        ) {
            val inlineCommand = intent.getStringExtra(com.example.voice.VoiceInteractionBridge.EXTRA_WAKE_COMMAND)
            viewModel.onWakeWordTriggered(
                matchedPhrase = "Hey Jarvis",
                inlineCommand = inlineCommand
            )
        }
    }
}

@Composable
fun JarvisAppContent(viewModel: JarvisViewModel) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    if (currentUser == null) {
        SignInScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = currentUser!!.uid
        // Key by uid so switching accounts resets Compose state cleanly
        key(uid) {
            JarvisMainScreen(
                viewModel = viewModel,
                onSignOut = {
                    currentUser = null
                }
            )
        }
    }
}
