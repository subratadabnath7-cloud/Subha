package com.example.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.model.FirestoreReminder
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "ProactiveContextSvc"

data class IncomingMessageContext(
    val id: String = UUID.randomUUID().toString(),
    val sender: String,
    val body: String,
    val channel: String = "Message",
    val receivedAtMillis: Long = System.currentTimeMillis()
)

data class CalendarEventSnapshot(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val location: String = "",
    val organizer: String = ""
)

enum class ProactiveSuggestionType {
    QUICK_REPLY,
    VOICE_PROMPT
}

enum class ProactiveUrgency {
    HIGH,
    MEDIUM,
    LOW
}

data class ProactiveSuggestion(
    val id: String,
    val type: ProactiveSuggestionType,
    val urgency: ProactiveUrgency,
    val title: String,
    val rationale: String,
    val replyRecipient: String = "",
    val replyText: String = "",
    val voicePrompt: String = "",
    val sourceTag: String = "SMART"
)

data class ProactiveContextSnapshot(
    val incomingMessages: List<IncomingMessageContext> = emptyList(),
    val upcomingEvents: List<CalendarEventSnapshot> = emptyList(),
    val suggestions: List<ProactiveSuggestion> = emptyList(),
    val hasCalendarPermission: Boolean = false,
    val isAnalyzing: Boolean = false,
    val lastAnalyzedMillis: Long = 0L,
    val statusMessage: String = "Standing by for incoming messages or calendar events."
)

/**
 * Analyzes incoming messages and device calendar events (via READ_CALENDAR / CalendarContract)
 * using deterministic context heuristics enhanced with Firebase AI Logic (Gemini structured JSON)
 * to proactively suggest quick-reply actions and context-aware JARVIS voice prompts in the HUD.
 */
class ProactiveContextService(
    private val context: Context,
    private val customAiJsonProvider: (suspend (String) -> String?)? = null,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val _snapshot = MutableStateFlow(
        ProactiveContextSnapshot(hasCalendarPermission = hasReadCalendarPermission())
    )
    val snapshot: StateFlow<ProactiveContextSnapshot> = _snapshot.asStateFlow()

    private val dismissedIds = mutableSetOf<String>()

    private val suggestionSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(listOf("QUICK_REPLY", "VOICE_PROMPT")),
                        "urgency" to Schema.enumeration(listOf("HIGH", "MEDIUM", "LOW")),
                        "title" to Schema.string(description = "Short action title"),
                        "rationale" to Schema.string(description = "One sentence explanation"),
                        "replyRecipient" to Schema.string(description = "Recipient name or number for QUICK_REPLY"),
                        "replyText" to Schema.string(description = "Concise reply text for QUICK_REPLY"),
                        "voicePrompt" to Schema.string(description = "Executable JARVIS voice command for VOICE_PROMPT")
                    ),
                    optionalProperties = listOf("replyRecipient", "replyText", "voicePrompt")
                )
            )
        )
    )

    private val aiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = suggestionSchema
            }
        )
    }

    fun hasReadCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshPermissionState(): Boolean {
        val granted = hasReadCalendarPermission()
        _snapshot.value = _snapshot.value.copy(hasCalendarPermission = granted)
        return granted
    }

    fun fetchUpcomingCalendarEvents(windowHours: Int = 24): List<CalendarEventSnapshot> {
        if (!hasReadCalendarPermission()) return emptyList()

        val now = timeProvider()
        val windowStart = now - 15 * 60_000L
        val windowEnd = now + windowHours * 3_600_000L

        val projection = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.DTEND,
            CalendarContract.Events.EVENT_LOCATION,
            CalendarContract.Events.ORGANIZER
        )
        val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
        val selectionArgs = arrayOf(windowStart.toString(), windowEnd.toString())

        val events = mutableListOf<CalendarEventSnapshot>()
        return try {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Events.DTSTART} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CalendarContract.Events._ID)
                val titleIdx = cursor.getColumnIndex(CalendarContract.Events.TITLE)
                val startIdx = cursor.getColumnIndex(CalendarContract.Events.DTSTART)
                val endIdx = cursor.getColumnIndex(CalendarContract.Events.DTEND)
                val locIdx = cursor.getColumnIndex(CalendarContract.Events.EVENT_LOCATION)
                val orgIdx = cursor.getColumnIndex(CalendarContract.Events.ORGANIZER)

                while (cursor.moveToNext() && events.size < 10) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else events.size.toLong() + 1L
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty().trim() else ""
                    val startMillis = if (startIdx >= 0) cursor.getLong(startIdx) else now
                    val endMillis = if (endIdx >= 0) cursor.getLong(endIdx) else startMillis + 3_600_000L
                    val location = if (locIdx >= 0) cursor.getString(locIdx).orEmpty().trim() else ""
                    val organizer = if (orgIdx >= 0) cursor.getString(orgIdx).orEmpty().trim() else ""

                    if (title.isNotBlank() && startMillis in windowStart..windowEnd) {
                        events.add(
                            CalendarEventSnapshot(
                                id = id,
                                title = title,
                                startMillis = startMillis,
                                endMillis = if (endMillis >= startMillis) endMillis else startMillis + 1_800_000L,
                                location = location,
                                organizer = organizer
                            )
                        )
                    }
                }
            }
            events.sortedBy { it.startMillis }
        } catch (e: SecurityException) {
            Log.w(TAG, "Calendar permission rejected: ${e.message}")
            emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Failed querying calendar events: ${e.message}", e)
            emptyList()
        }
    }

    fun ingestIncomingMessage(
        sender: String,
        body: String,
        channel: String = "Message"
    ): IncomingMessageContext {
        val cleanSender = sender.trim().ifBlank { "Contact" }
        val cleanBody = body.trim()
        val msg = IncomingMessageContext(
            sender = cleanSender,
            body = cleanBody,
            channel = channel.trim().ifBlank { "Message" },
            receivedAtMillis = timeProvider()
        )
        val updated = (listOf(msg) + _snapshot.value.incomingMessages).take(10)
        _snapshot.value = _snapshot.value.copy(incomingMessages = updated)
        return msg
    }

    fun clearIncomingMessages() {
        _snapshot.value = _snapshot.value.copy(
            incomingMessages = emptyList(),
            suggestions = emptyList(),
            statusMessage = "Message queue cleared."
        )
    }

    fun dismissSuggestion(suggestionId: String) {
        dismissedIds.add(suggestionId)
        val remaining = _snapshot.value.suggestions.filterNot { it.id == suggestionId }
        _snapshot.value = _snapshot.value.copy(suggestions = remaining)
    }

    suspend fun refreshAndAnalyze(
        language: String = "en",
        firestoreReminders: List<FirestoreReminder> = emptyList(),
        useAiEnhancement: Boolean = true
    ): List<ProactiveSuggestion> {
        val calendarGranted = hasReadCalendarPermission()
        _snapshot.value = _snapshot.value.copy(
            hasCalendarPermission = calendarGranted,
            isAnalyzing = true,
            statusMessage = "Analyzing messages & calendar events..."
        )

        val calendarEvents = fetchUpcomingCalendarEvents()
        val now = timeProvider()
        val messages = _snapshot.value.incomingMessages

        // Also treat near-term uncompleted Firestore reminders as calendar/schedule signals when needed
        val combinedEvents = (calendarEvents + firestoreReminders
            .filter { !it.isCompleted && it.dueAtMillis >= now - 15 * 60_000L && it.dueAtMillis <= now + 24 * 3_600_000L }
            .mapIndexed { index, rem ->
                CalendarEventSnapshot(
                    id = 900_000L + index,
                    title = rem.title,
                    startMillis = rem.dueAtMillis,
                    endMillis = rem.dueAtMillis + 1_800_000L,
                    location = "Task Reminder",
                    organizer = ""
                )
            })
            .distinctBy { "${it.title.lowercase()}_${it.startMillis / 60_000L}" }
            .sortedBy { it.startMillis }

        val deterministic = buildDeterministicSuggestions(
            messages = messages,
            events = combinedEvents,
            nowMillis = now,
            language = language
        )

        val aiSuggestions = if (useAiEnhancement && (messages.isNotEmpty() || combinedEvents.isNotEmpty())) {
            tryFetchAiSuggestions(messages, combinedEvents, now, language)
        } else {
            emptyList()
        }

        val merged = (aiSuggestions + deterministic)
            .distinctBy { "${it.type.name}_${it.title.lowercase()}_${it.replyRecipient.lowercase()}" }
            .filterNot { dismissedIds.contains(it.id) }
            .take(6)

        val statusMsg = when {
            merged.isNotEmpty() -> "${merged.size} proactive suggestion(s) ready from ${messages.size} msg(s) & ${combinedEvents.size} event(s)."
            !calendarGranted && messages.isEmpty() -> "Grant Calendar access or analyze an incoming message to generate proactive HUD suggestions."
            else -> "No urgent messages or imminent calendar events detected."
        }

        _snapshot.value = _snapshot.value.copy(
            upcomingEvents = combinedEvents,
            suggestions = merged,
            hasCalendarPermission = calendarGranted,
            isAnalyzing = false,
            lastAnalyzedMillis = now,
            statusMessage = statusMsg
        )

        return merged
    }

    internal fun buildDeterministicSuggestions(
        messages: List<IncomingMessageContext>,
        events: List<CalendarEventSnapshot>,
        nowMillis: Long,
        language: String
    ): List<ProactiveSuggestion> {
        val results = mutableListOf<ProactiveSuggestion>()
        val nextEvent = events.firstOrNull { it.endMillis >= nowMillis }

        // 1. Analyze Incoming Messages for Quick Replies & Voice Actions
        messages.take(3).forEach { msg ->
            val lower = msg.body.lowercase()
            val sender = msg.sender

            val asksEtaOrLocation = lower.contains("where are you") || lower.contains("eta") ||
                lower.contains("running late") || lower.contains("reach") || lower.contains("on your way") ||
                lower.contains("कहां हो") || lower.contains("কখন আসবে") || lower.contains("কোথায়")

            val asksCall = lower.contains("call me") || lower.contains("ring me") ||
                lower.contains("talk now") || lower.contains("urgent") || lower.contains("asap") ||
                lower.contains("कॉल करो") || lower.contains("ফোন করো") || lower.contains("কল করো")

            val mentionsMeeting = lower.contains("meeting") || lower.contains("sync") ||
                lower.contains("standup") || lower.contains("zoom") || lower.contains("meet") ||
                lower.contains("join") || lower.contains("मीटिंग") || lower.contains("মিটিং")

            when {
                asksEtaOrLocation -> {
                    val replyBody = when (language) {
                        "hi" -> "मैं रास्ते में हूं, लगभग 10 मिनट में पहुंच जाऊंगा।"
                        "bn" -> "আমি আসছি, প্রায় ১০ মিনিটের মধ্যে পৌঁছে যাব।"
                        else -> if (nextEvent != null) {
                            "On my way — wrapping up ${nextEvent.title}, arriving in ~10 mins."
                        } else {
                            "On my way now, I will reach in about 10 minutes."
                        }
                    }
                    results.add(
                        ProactiveSuggestion(
                            id = "reply_eta_${msg.id}",
                            type = ProactiveSuggestionType.QUICK_REPLY,
                            urgency = ProactiveUrgency.HIGH,
                            title = "Quick Reply to $sender (ETA)",
                            rationale = "$sender asked for your status/location in ${msg.channel}.",
                            replyRecipient = sender,
                            replyText = replyBody
                        )
                    )
                }
                asksCall -> {
                    val busyNote = if (nextEvent != null && nextEvent.startMillis - nowMillis in 0..3_600_000L) {
                        "I'm heading into ${nextEvent.title} shortly — calling you in 15 mins."
                    } else {
                        "Got your message, calling you shortly."
                    }
                    results.add(
                        ProactiveSuggestion(
                            id = "reply_call_${msg.id}",
                            type = ProactiveSuggestionType.QUICK_REPLY,
                            urgency = ProactiveUrgency.HIGH,
                            title = "Reply to $sender",
                            rationale = "$sender requested an urgent callback.",
                            replyRecipient = sender,
                            replyText = busyNote
                        )
                    )
                    results.add(
                        ProactiveSuggestion(
                            id = "voice_call_${msg.id}",
                            type = ProactiveSuggestionType.VOICE_PROMPT,
                            urgency = ProactiveUrgency.HIGH,
                            title = "Call $sender",
                            rationale = "Initiate a hands-free dialer call to $sender.",
                            voicePrompt = "Call $sender"
                        )
                    )
                }
                mentionsMeeting -> {
                    val replyText = when (language) {
                        "hi" -> "संदेश मिल गया, मैं 5 मिनट में मीटिंग ज्वाइन कर रहा हूं।"
                        "bn" -> "মেসেজ পেয়েছি, আমি ৫ মিনিটের মধ্যে মিটিংয়ে যোগ দিচ্ছি।"
                        else -> "Thanks for the heads up — joining the meeting in 5 minutes."
                    }
                    results.add(
                        ProactiveSuggestion(
                            id = "reply_meet_${msg.id}",
                            type = ProactiveSuggestionType.QUICK_REPLY,
                            urgency = ProactiveUrgency.MEDIUM,
                            title = "Confirm Meeting to $sender",
                            rationale = "$sender mentioned an upcoming meeting or sync.",
                            replyRecipient = sender,
                            replyText = replyText
                        )
                    )
                    results.add(
                        ProactiveSuggestion(
                            id = "voice_rem_meet_${msg.id}",
                            type = ProactiveSuggestionType.VOICE_PROMPT,
                            urgency = ProactiveUrgency.MEDIUM,
                            title = "Set Meeting Reminder",
                            rationale = "Schedule a reminder from $sender's message.",
                            voicePrompt = "Remind me to follow up with $sender about meeting in 15 mins"
                        )
                    )
                }
                else -> {
                    val ackText = when (language) {
                        "hi" -> "जी, मुझे आपका संदेश मिल गया है। थोड़ी देर में उत्तर देता हूं।"
                        "bn" -> "হ্যাঁ, মেসেজ পেয়েছি। একটু পরেই উত্তর দিচ্ছি।"
                        else -> "Received, thanks $sender — will follow up shortly."
                    }
                    results.add(
                        ProactiveSuggestion(
                            id = "reply_ack_${msg.id}",
                            type = ProactiveSuggestionType.QUICK_REPLY,
                            urgency = ProactiveUrgency.LOW,
                            title = "Quick Ack to $sender",
                            rationale = "Send a concise confirmation to $sender.",
                            replyRecipient = sender,
                            replyText = ackText
                        )
                    )
                    results.add(
                        ProactiveSuggestion(
                            id = "voice_goal_${msg.id}",
                            type = ProactiveSuggestionType.VOICE_PROMPT,
                            urgency = ProactiveUrgency.LOW,
                            title = "Add Follow-Up Goal",
                            rationale = "Log follow-up with $sender into your Task Dashboard.",
                            voicePrompt = "Add goal Follow up with $sender"
                        )
                    )
                }
            }
        }

        // 2. Analyze Upcoming Calendar Events for Context-Aware Prompts
        events.take(2).forEach { event ->
            val minsUntil = ((event.startMillis - nowMillis) / 60_000L).toInt()
            val timeStr = SimpleDateFormat("h:mm a", Locale.US).format(Date(event.startMillis))

            if (minsUntil in -15..120) {
                val locNote = if (event.location.isNotBlank()) " at ${event.location}" else ""
                results.add(
                    ProactiveSuggestion(
                        id = "voice_focus_event_${event.id}",
                        type = ProactiveSuggestionType.VOICE_PROMPT,
                        urgency = if (minsUntil <= 30) ProactiveUrgency.HIGH else ProactiveUrgency.MEDIUM,
                        title = "Prep Focus: ${event.title}",
                        rationale = "Starts around $timeStr$locNote. Start a 25-min focus timer.",
                        voicePrompt = "Start focus timer for 25 minutes"
                    )
                )

                results.add(
                    ProactiveSuggestion(
                        id = "voice_mute_event_${event.id}",
                        type = ProactiveSuggestionType.VOICE_PROMPT,
                        urgency = ProactiveUrgency.MEDIUM,
                        title = "Mute Audio for Event",
                        rationale = "Silence device media audio ahead of \"${event.title}\".",
                        voicePrompt = "Mute"
                    )
                )
            } else {
                results.add(
                    ProactiveSuggestion(
                        id = "voice_rem_event_${event.id}",
                        type = ProactiveSuggestionType.VOICE_PROMPT,
                        urgency = ProactiveUrgency.LOW,
                        title = "Remind: ${event.title}",
                        rationale = "Calendar event scheduled at $timeStr.",
                        voicePrompt = "Remind me to prepare for ${event.title} in 30 mins"
                    )
                )
            }
        }

        return results
    }

    private suspend fun tryFetchAiSuggestions(
        messages: List<IncomingMessageContext>,
        events: List<CalendarEventSnapshot>,
        nowMillis: Long,
        language: String
    ): List<ProactiveSuggestion> {
        val msgSummary = messages.take(4).joinToString("\n") {
            "- From ${it.sender} (${it.channel}): \"${it.body}\""
        }.ifBlank { "None" }

        val eventSummary = events.take(4).joinToString("\n") {
            val mins = ((it.startMillis - nowMillis) / 60_000L)
            "- \"${it.title}\" in ${mins}m (Location: ${it.location.ifBlank { "N/A" }})"
        }.ifBlank { "None" }

        val prompt = """
            Analyze these incoming messages and upcoming calendar events for Subrata Nath and generate up to 3 proactive HUD suggestions (either QUICK_REPLY or VOICE_PROMPT).
            Respond in concise JSON matching the schema. Language preference: $language.
            For VOICE_PROMPT, voicePrompt should be a short actionable command JARVIS understands (e.g., "Call <Name>", "Send message to <Name> saying ...", "Remind me to ...", "Start focus timer for 25 minutes", "Pause music").

            Incoming Messages:
            $msgSummary

            Upcoming Calendar Events:
            $eventSummary
        """.trimIndent()

        return try {
            val jsonText = if (customAiJsonProvider != null) {
                customAiJsonProvider.invoke(prompt)
            } else {
                withTimeout(25_000L) {
                    aiModel.generateContent(prompt).text
                }
            }
            if (jsonText.isNullOrBlank()) return emptyList()
            parseAiSuggestionsJson(jsonText)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI context enhancement fallback to deterministic rules: ${e.message}")
            emptyList()
        }
    }

    internal fun parseAiSuggestionsJson(jsonText: String): List<ProactiveSuggestion> {
        return try {
            val root = JSONObject(jsonText)
            val arr = root.optJSONArray("suggestions") ?: return emptyList()
            val out = mutableListOf<ProactiveSuggestion>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val typeStr = obj.optString("type", "VOICE_PROMPT")
                val type = if (typeStr == "QUICK_REPLY") {
                    ProactiveSuggestionType.QUICK_REPLY
                } else {
                    ProactiveSuggestionType.VOICE_PROMPT
                }
                val urgency = when (obj.optString("urgency", "MEDIUM")) {
                    "HIGH" -> ProactiveUrgency.HIGH
                    "LOW" -> ProactiveUrgency.LOW
                    else -> ProactiveUrgency.MEDIUM
                }
                val title = obj.optString("title", "").trim()
                val rationale = obj.optString("rationale", "").trim()
                val replyRecipient = obj.optString("replyRecipient", "").trim()
                val replyText = obj.optString("replyText", "").trim()
                val voicePrompt = obj.optString("voicePrompt", "").trim()

                val valid = if (type == ProactiveSuggestionType.QUICK_REPLY) {
                    title.isNotBlank() && replyRecipient.isNotBlank() && replyText.isNotBlank()
                } else {
                    title.isNotBlank() && voicePrompt.isNotBlank()
                }

                if (valid) {
                    out.add(
                        ProactiveSuggestion(
                            id = "ai_${i}_${title.hashCode()}",
                            type = type,
                            urgency = urgency,
                            title = title,
                            rationale = rationale.ifBlank { "Context-aware AI suggestion" },
                            replyRecipient = replyRecipient,
                            replyText = replyText,
                            voicePrompt = voicePrompt,
                            sourceTag = "GEMINI AI"
                        )
                    )
                }
            }
            out
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing AI proactive JSON: ${e.message}")
            emptyList()
        }
    }
}
