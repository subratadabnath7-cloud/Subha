package com.example.voice

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "JarvisVoiceInteraction"

data class VoiceInteractionTriggerEvent(
    val source: String,
    val inlineCommand: String? = null,
    val assistContextSummary: String? = null,
    val triggeredAt: Long = System.currentTimeMillis()
)

/**
 * Shared coordinator bridging Android's [VoiceInteractionService] / [VoiceInteractionSession]
 * with the JARVIS Compose UI and ViewModel.
 */
object VoiceInteractionBridge {
    const val EXTRA_WAKE_WORD_TRIGGERED = "com.example.voice.EXTRA_WAKE_WORD_TRIGGERED"
    const val EXTRA_WAKE_COMMAND = "com.example.voice.EXTRA_WAKE_COMMAND"
    const val EXTRA_ASSIST_CONTEXT = "com.example.voice.EXTRA_ASSIST_CONTEXT"

    private val _isSystemServiceReady = MutableStateFlow(false)
    val isSystemServiceReady: StateFlow<Boolean> = _isSystemServiceReady.asStateFlow()

    private val _isSessionVisible = MutableStateFlow(false)
    val isSessionVisible: StateFlow<Boolean> = _isSessionVisible.asStateFlow()

    private val _latestTriggerEvent = MutableStateFlow<VoiceInteractionTriggerEvent?>(null)
    val latestTriggerEvent: StateFlow<VoiceInteractionTriggerEvent?> = _latestTriggerEvent.asStateFlow()

    internal fun setSystemServiceReady(ready: Boolean) {
        _isSystemServiceReady.value = ready
    }

    internal fun setSessionVisible(visible: Boolean) {
        _isSessionVisible.value = visible
    }

    fun emitTrigger(
        source: String,
        inlineCommand: String? = null,
        assistContextSummary: String? = null
    ) {
        _latestTriggerEvent.value = VoiceInteractionTriggerEvent(
            source = source,
            inlineCommand = inlineCommand?.takeIf { it.isNotBlank() },
            assistContextSummary = assistContextSummary?.takeIf { it.isNotBlank() }
        )
    }

    fun clearTriggerEvent() {
        _latestTriggerEvent.value = null
    }

    fun isActiveAssistantService(context: Context): Boolean {
        return try {
            val component = ComponentName(context, JarvisVoiceInteractionService::class.java)
            VoiceInteractionService.isActiveService(context, component)
        } catch (_: Exception) {
            false
        }
    }

    fun isAssistantRoleHeld(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                    if (roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) return true
                }
            } catch (_: Exception) {
                // Fall through to VoiceInteractionService.isActiveService check
            }
        }
        return isActiveAssistantService(context)
    }

    /**
     * Builds the system Intent allowing the user to select JARVIS as Android's default Digital Assistant
     * (`RoleManager.ROLE_ASSISTANT` on Android 10+ or Voice Input Settings fallback).
     */
    fun buildAssistantSelectionIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                    return roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
                }
            } catch (_: Exception) {
                // Fall back to system Voice Input settings
            }
        }
        return Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Builds an Intent targeting [MainActivity] when triggered via Assist / 'Hey Jarvis' wake word.
     */
    fun buildAssistLaunchIntent(
        context: Context,
        inlineCommand: String? = null,
        assistContext: String? = null
    ): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_ASSIST
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_WAKE_WORD_TRIGGERED, true)
            if (!inlineCommand.isNullOrBlank()) {
                putExtra(EXTRA_WAKE_COMMAND, inlineCommand)
            }
            if (!assistContext.isNullOrBlank()) {
                putExtra(EXTRA_ASSIST_CONTEXT, assistContext)
            }
        }
    }
}

/**
 * Android [VoiceInteractionService] implementation enabling JARVIS to act as a system-level
 * Voice Assistant for hands-free "Hey Jarvis" activation and hardware/gesture assist triggers.
 */
class JarvisVoiceInteractionService : VoiceInteractionService() {

    override fun onReady() {
        super.onReady()
        Log.i(TAG, "JarvisVoiceInteractionService ready")
        VoiceInteractionBridge.setSystemServiceReady(true)
    }

    override fun onShutdown() {
        Log.i(TAG, "JarvisVoiceInteractionService shutting down")
        VoiceInteractionBridge.setSystemServiceReady(false)
        super.onShutdown()
    }

    fun launchHandsFreeSession(inlineCommand: String? = null) {
        try {
            val args = Bundle().apply {
                putBoolean(VoiceInteractionBridge.EXTRA_WAKE_WORD_TRIGGERED, true)
                if (!inlineCommand.isNullOrBlank()) {
                    putString(VoiceInteractionBridge.EXTRA_WAKE_COMMAND, inlineCommand)
                }
            }
            showSession(args, VoiceInteractionSession.SHOW_WITH_ASSIST)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to show VoiceInteractionSession directly: ${e.message}")
        }
    }
}

/**
 * Android [VoiceInteractionSessionService] hosting [JarvisVoiceInteractionSession].
 */
class JarvisVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return JarvisVoiceInteractionSession(this)
    }
}

/**
 * Android [VoiceInteractionSession] handling system Assist / 'Hey Jarvis' overlay invocations
 * and forwarding voice capture or screen context seamlessly into JARVIS.
 */
class JarvisVoiceInteractionSession(
    context: Context
) : VoiceInteractionSession(context) {

    private var capturedAssistTitle: String? = null
    private var pendingInlineCommand: String? = null

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        VoiceInteractionBridge.setSessionVisible(true)
        pendingInlineCommand = args?.getString(VoiceInteractionBridge.EXTRA_WAKE_COMMAND)
        Log.i(TAG, "VoiceInteractionSession shown (flags=$showFlags, cmd=$pendingInlineCommand)")
        VoiceInteractionBridge.emitTrigger(
            source = "VoiceInteractionSession",
            inlineCommand = pendingInlineCommand,
            assistContextSummary = capturedAssistTitle
        )
    }

    override fun onHandleAssist(state: AssistState) {
        super.onHandleAssist(state)
        val title = state.assistStructure?.getWindowNodeAt(0)?.title?.toString()?.takeIf { it.isNotBlank() }
        capturedAssistTitle = title
        if (title != null) {
            VoiceInteractionBridge.emitTrigger(
                source = "VoiceInteractionAssist",
                inlineCommand = pendingInlineCommand,
                assistContextSummary = title
            )
        }
    }

    override fun onCreateContentView(): View {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(18), dp(20), dp(20))
            background = GradientDrawable().apply {
                setColor(AndroidColor.parseColor("#EE040812"))
                cornerRadii = floatArrayOf(dp(22).toFloat(), dp(22).toFloat(), dp(22).toFloat(), dp(22).toFloat(), 0f, 0f, 0f, 0f)
                setStroke(dp(1), AndroidColor.parseColor("#00F0FF"))
            }
        }

        val header = TextView(context).apply {
            text = "J.A.R.V.I.S // VOICE INTERACTION SESSION"
            setTextColor(AndroidColor.parseColor("#00F0FF"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(context).apply {
            text = if (!pendingInlineCommand.isNullOrBlank()) {
                "Command: \"$pendingInlineCommand\""
            } else {
                "\"Hey Jarvis\" Hands-Free Channel Active"
            }
            setTextColor(AndroidColor.parseColor("#E6F4FF"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(14))
        }

        val buttonRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val openJarvisBtn = Button(context).apply {
            text = "ACTIVATE JARVIS"
            setTextColor(AndroidColor.parseColor("#001F24"))
            setBackgroundColor(AndroidColor.parseColor("#00F0FF"))
            setOnClickListener {
                val launchIntent = VoiceInteractionBridge.buildAssistLaunchIntent(
                    context = context,
                    inlineCommand = pendingInlineCommand,
                    assistContext = capturedAssistTitle
                )
                startAssistantActivity(launchIntent)
                finish()
            }
        }

        val dismissBtn = Button(context).apply {
            text = "DISMISS"
            setTextColor(AndroidColor.parseColor("#70F8FF"))
            setBackgroundColor(AndroidColor.parseColor("#111E36"))
            setOnClickListener {
                finish()
            }
        }

        buttonRow.addView(openJarvisBtn)
        val spacer = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(10), 1)
        }
        buttonRow.addView(spacer)
        buttonRow.addView(dismissBtn)

        root.addView(header)
        root.addView(subtitle)
        root.addView(buttonRow)
        return root
    }

    override fun onHide() {
        VoiceInteractionBridge.setSessionVisible(false)
        super.onHide()
    }
}
