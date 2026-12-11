package com.example.ai

import android.util.Log
import com.example.data.model.JarvisMemory
import com.example.data.model.SearchWebResult
import com.example.data.model.VivoDeviceStatus
import com.example.device.KnownApp
import com.example.device.SettingType
import com.example.device.VivoDeviceManager
import com.example.device.VolumeDirection
import com.example.search.WebSearchService
import com.example.smarthome.SmartHomeVoiceIntent
import com.example.smarthome.SmartHomeVoiceOperation
import com.example.data.model.SmartDeviceType
import com.example.data.model.ThermostatMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val TAG = "JarvisBrain"

sealed interface JarvisAction {
    data class DeviceCommand(val responseText: String, val actionType: String) : JarvisAction
    data class MemoryCommand(val key: String, val fact: String, val category: String, val responseText: String) : JarvisAction
    data class WebSearchCommand(val query: String, val results: List<SearchWebResult>, val responseText: String) : JarvisAction
    data class PomodoroCommand(val minutes: Int, val isStop: Boolean, val responseText: String) : JarvisAction
    data class DailyGoalCommand(val title: String, val responseText: String) : JarvisAction
    data class ReminderCommand(val title: String, val dueAtMillis: Long, val priority: String, val responseText: String) : JarvisAction
    data class StockAnalysisCommand(val symbol: String, val responseText: String) : JarvisAction
    data class ContactCallCommand(val contactName: String, val responseText: String) : JarvisAction
    data class ContactMessageCommand(val contactName: String, val messageBody: String, val responseText: String) : JarvisAction
    data class DailyBriefingCommand(val responseText: String) : JarvisAction
    data class SmartHomeCommand(val intent: SmartHomeVoiceIntent, val responseText: String) : JarvisAction
    data class ConversationalResponse(val text: String) : JarvisAction
}

class JarvisBrain(
    private val deviceManager: VivoDeviceManager,
    private val searchService: WebSearchService,
    private val offlineRepo: com.example.data.repository.OfflineCommandRepository? = null,
    private val stockRepo: com.example.data.repository.StockIntelligenceRepository? = null
) {

    // Lazy initialization as mandated by firebase-ai-logic-android
    private val model: GenerativeModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    suspend fun processUserCommand(
        userPrompt: String,
        currentLanguage: String, // "en", "hi", "bn"
        activeMemories: List<JarvisMemory>,
        tasksContextSummary: String = "",
        recentConversationContext: String = "",
        userPreferencesSummary: String = "",
        isVoiceCommand: Boolean = false,
        voiceLocaleTag: String? = null,
        onStreamChunk: (String) -> Unit
    ): JarvisAction {
        val trimmed = userPrompt.trim()
        val lower = trimmed.lowercase()

        // 0. Instant Offline Command Matching from Room Database (Hindi, Bengali, English)
        offlineRepo?.let { repo ->
            when (val offResult = repo.matchAndExecuteOffline(trimmed, currentLanguage)) {
                is com.example.data.repository.OfflineExecutionResult.Success -> {
                    onStreamChunk(offResult.message)
                    return JarvisAction.DeviceCommand(offResult.message, offResult.actionType)
                }
                is com.example.data.repository.OfflineExecutionResult.PomodoroTrigger -> {
                    onStreamChunk(offResult.message)
                    return JarvisAction.PomodoroCommand(offResult.minutes, false, offResult.message)
                }
                is com.example.data.repository.OfflineExecutionResult.StopPomodoro -> {
                    onStreamChunk(offResult.message)
                    return JarvisAction.PomodoroCommand(0, true, offResult.message)
                }
                com.example.data.repository.OfflineExecutionResult.NoMatch -> { /* proceed */ }
            }
        }

        // 0.2. Stock Market & Technical Analysis Voice Queries
        stockRepo?.let { sRepo ->
            val isStockQuery = lower.contains("stock") || lower.contains("share") ||
                    lower.contains("nifty") || lower.contains("sensex") ||
                    lower.contains("reliance") || lower.contains("tcs") ||
                    lower.contains("infy") || lower.contains("hdfc") ||
                    lower.contains("শেয়ার") || lower.contains("স্টক") ||
                    lower.contains("शेयर") || lower.contains("निफ्टी") ||
                    lower.contains("rsi") || lower.contains("macd")

            if (isStockQuery) {
                val matched = sRepo.watchList.value.firstOrNull {
                    lower.contains(it.symbol.lowercase()) || lower.contains(it.companyName.lowercase())
                } ?: sRepo.watchList.value.first()

                val report = sRepo.getStockReport(matched.symbol)
                val response = when (currentLanguage) {
                    "hi" -> "${report.companyName} (${report.symbol}) का वर्तमान मूल्य ${matched.formattedPrice} है (${matched.formattedChange})। तकनीकी स्कोर: ${report.technicalScore}/100 [${report.overallSentiment.description}]। सपोर्ट स्तर: ${String.format("%.2f", report.supportLevel)}, रेजिस्टेंस स्तर: ${String.format("%.2f", report.resistanceLevel)}।"
                    "bn" -> "${report.companyName} (${report.symbol}) এর বর্তমান দাম ${matched.formattedPrice} (${matched.formattedChange})। টেকনিক্যাল স্কোর: ${report.technicalScore}/100 [${report.overallSentiment.description}]। সাপোর্ট লেভেল: ${String.format("%.2f", report.supportLevel)}, রেজিস্ট্যান্স লেভেল: ${String.format("%.2f", report.resistanceLevel)}।"
                    else -> "${report.companyName} (${report.symbol}) currently trading at ${matched.formattedPrice} (${matched.formattedChange}). Technical score: ${report.technicalScore}/100 [${report.overallSentiment.description}]. Key Support at ${String.format("%.2f", report.supportLevel)}, Resistance at ${String.format("%.2f", report.resistanceLevel)}."
                }
                onStreamChunk(response)
                return JarvisAction.StockAnalysisCommand(matched.symbol, response)
            }
        }

        // 0.35. Morning / Daily Briefing Voice Trigger (Schedule + Weather + Top News via Gemini)
        if (lower.contains("daily briefing") || lower.contains("morning briefing") ||
            lower.contains("morning summary") || lower.contains("briefing for today") ||
            lower.contains("सुबह की ब्रीफिंग") || lower.contains("दैनिक ब्रीफिंग") ||
            lower.contains("সকালের ব্রিফিং") || lower.contains("দৈনিক ব্রিফিং")
        ) {
            val ack = when (currentLanguage) {
                "hi" -> "आपका शेड्यूल, मौसम और मुख्य समाचारों के साथ मॉर्निंग डेली ब्रीफिंग जेमिनी से तैयार की जा रही है..."
                "bn" -> "আপনার সময়সূচী, আবহাওয়া এবং প্রধান সংবাদ শিরোনাম নিয়ে জেমিনি মর্নিং ডেইলি ব্রিফিং তৈরি করা হচ্ছে..."
                else -> "Compiling your morning Daily Briefing—schedule, weather, and top news headlines—via Gemini, sir."
            }
            onStreamChunk(ack)
            return JarvisAction.DailyBriefingCommand(ack)
        }

        // 0.5. Daily Goal Voice Extraction
        if (lower.startsWith("add goal ") || lower.startsWith("new goal ") || lower.startsWith("set goal ") ||
            lower.contains("नया लक्ष्य") || lower.contains("लक्ष्य जोड़ो") ||
            lower.contains("নতুন লক্ষ্য") || lower.contains("লক্ষ্য যোগ করো")
        ) {
            val goalText = trimmed.replace(Regex("(?i)^(add goal|new goal|set goal|नया लक्ष्य|लक्ष्य जोड़ो|নতুন লক্ষ্য|লক্ষ্য যোগ করো)\\s*[:,-]?\\s*"), "").trim()
            if (goalText.isNotBlank()) {
                val resp = when (currentLanguage) {
                    "hi" -> "दैनिक लक्ष्य सहेजा गया: $goalText"
                    "bn" -> "দৈনিক লক্ষ্য সংরক্ষিত হয়েছে: $goalText"
                    else -> "Objective logged to daily mission roster: $goalText"
                }
                onStreamChunk(resp)
                return JarvisAction.DailyGoalCommand(goalText, resp)
            }
        }

        // 0.6. Upcoming Reminder Voice Extraction (English, Hindi, Bengali)
        val reminderCommand = checkReminderCommands(trimmed, lower, currentLanguage)
        if (reminderCommand != null) {
            onStreamChunk(reminderCommand.responseText)
            return reminderCommand
        }

        // 0.8. Pomodoro Voice Interval Extraction (e.g. "pomodoro 30 min", "focus 20 minutes")
        val pomodoroPattern = Regex("(?i).*(?:pomodoro|focus timer|focus for|पोमोडोरो|फोकस டைমার|ফোকাস টাইমার).*?(\\d+).*")
        val matchPomodoro = pomodoroPattern.find(lower)
        if (matchPomodoro != null) {
            val minutes = matchPomodoro.groupValues[1].toIntOrNull() ?: 25
            val resp = when (currentLanguage) {
                "hi" -> "$minutes मिनट का फोकस टाइमर शुरू कर दिया गया है। नोटिफ़िकेशन म्यूट हैं।"
                "bn" -> "$minutes মিনিটের ফোকাস টাইমার শুরু করা হয়েছে। নোটিফিকেশন বন্ধ।"
                else -> "Focus interval initiated for $minutes minutes. System notifications silenced."
            }
            onStreamChunk(resp)
            return JarvisAction.PomodoroCommand(minutes, false, resp)
        }

        // 0.9. Contact Call & Message Commands by Name (English, Hindi, Bengali)
        val contactAction = checkContactCommands(trimmed, lower, currentLanguage)
        if (contactAction != null) {
            return contactAction
        }

        // 0.95. Smart Home Appliances Control (Lights, Thermostats, Smart Locks - EN/HI/BN)
        val smartHomeCommand = parseSmartHomeCommand(trimmed, currentLanguage)
        if (smartHomeCommand != null) {
            onStreamChunk(smartHomeCommand.responseText)
            return smartHomeCommand
        }

        // 1. Device Controls & System-Level Intent Detection (English, Hindi, Bengali)
        val deviceResult = checkDeviceCommands(trimmed, lower, currentLanguage)
        if (deviceResult != null) {
            onStreamChunk(deviceResult.responseText)
            return deviceResult
        }

        // 1.5. Direct Identity & Hometown Recognition for Subrata Nath
        val identityResult = checkSubrataIdentityCommands(lower, currentLanguage)
        if (identityResult != null) {
            onStreamChunk(identityResult.text)
            return identityResult
        }

        // 2. Memory Command Detection ("remember that...", "याद रखो...", "মনে রাখো...")
        val memoryResult = checkMemoryCommands(trimmed, lower, currentLanguage)
        if (memoryResult != null) {
            onStreamChunk(memoryResult.responseText)
            return memoryResult
        }

        // 3. Web Search Command Detection
        val isExplicitSearch = lower.startsWith("search ") ||
                lower.startsWith("search the web for ") ||
                lower.startsWith("google ") ||
                lower.startsWith("search for ") ||
                lower.contains("इंटरनेट पर खोजो") ||
                lower.contains("सर्च करो") ||
                lower.contains("ইন্টারনেটে খোঁজ") ||
                lower.contains("সার্চ করো")

        if (isExplicitSearch) {
            val query = extractSearchQuery(trimmed)
            val searchResults = searchService.search(query)
            val aiSummary = generateSearchSummary(query, searchResults, currentLanguage, onStreamChunk)
            return JarvisAction.WebSearchCommand(
                query = query,
                results = searchResults,
                responseText = aiSummary
            )
        }

        // 4. Full Gemini AI Brain Conversational Inference with Memory & Task Context
        val responseText = generateConversationalResponse(
            prompt = trimmed,
            language = currentLanguage,
            memories = activeMemories,
            deviceStatus = deviceManager.deviceStatus.value,
            tasksContextSummary = tasksContextSummary,
            recentConversationContext = recentConversationContext,
            userPreferencesSummary = userPreferencesSummary,
            isVoiceCommand = isVoiceCommand,
            voiceLocaleTag = voiceLocaleTag,
            onStreamChunk = onStreamChunk
        )

        return JarvisAction.ConversationalResponse(responseText)
    }

    private fun checkReminderCommands(prompt: String, lower: String, lang: String): JarvisAction.ReminderCommand? {
        val prefixes = listOf(
            "remind me to ", "set reminder to ", "set a reminder to ", "set reminder ", "add reminder ",
            "मुझे याद दिलाओ कि ", "मुझे याद दिलाओ ", "रिमाइंडर लगाओ ", "रिमाइंडर जोड़ो ", "नया रिमाइंडर ",
            "আমাকে মনে করিয়ে দাও ", "আমাকে মনে করিয়ে দাও ", "রিমাইন্ডার দাও ", "রিমাইন্ডার যোগ করো ", "নতুন রিমাইন্ডার "
        )
        val matched = prefixes.firstOrNull { lower.startsWith(it) || lower.contains(it) } ?: return null
        val startIdx = lower.indexOf(matched)
        var rawTitle = prompt.substring(startIdx + matched.length).trim().removePrefix(":").trim()
        if (rawTitle.isBlank()) return null

        val now = System.currentTimeMillis()
        var dueAtMillis = now + 3_600_000L // default +1 hour
        val minuteMatch = Regex("(?i)\\bin\\s+(\\d+)\\s*(?:min|mins|minute|minutes)\\b").find(rawTitle)
        val hourMatch = Regex("(?i)\\bin\\s+(\\d+)\\s*(?:hr|hrs|hour|hours)\\b").find(rawTitle)
        when {
            minuteMatch != null -> {
                val mins = (minuteMatch.groupValues[1].toLongOrNull() ?: 30L).coerceIn(1L, 1440L)
                dueAtMillis = now + mins * 60_000L
                rawTitle = rawTitle.replace(minuteMatch.value, "").trim()
            }
            hourMatch != null -> {
                val hrs = (hourMatch.groupValues[1].toLongOrNull() ?: 1L).coerceIn(1L, 168L)
                dueAtMillis = now + hrs * 3_600_000L
                rawTitle = rawTitle.replace(hourMatch.value, "").trim()
            }
            lower.contains("tomorrow") || lower.contains("कल") || lower.contains("কাল") -> {
                dueAtMillis = now + 24 * 3_600_000L
            }
        }

        val cleanTitle = rawTitle.ifBlank { prompt }.take(200)
        val priority = if (lower.contains("urgent") || lower.contains("important") ||
            lower.contains("जरूरी") || lower.contains("জরুরি")
        ) "high" else "medium"

        val response = when (lang) {
            "hi" -> "रिमाइंडर क्लाउड डैशबोर्ड में जोड़ दिया गया है: \"$cleanTitle\""
            "bn" -> "রিমাইন্ডার ক্লাউড ড্যাশবোর্ডে যোগ করা হয়েছে: \"$cleanTitle\""
            else -> "Reminder scheduled in Task Dashboard: \"$cleanTitle\"."
        }
        return JarvisAction.ReminderCommand(
            title = cleanTitle,
            dueAtMillis = dueAtMillis,
            priority = priority,
            responseText = response
        )
    }

    private fun checkDeviceCommands(prompt: String, lower: String, lang: String): JarvisAction.DeviceCommand? {
        // Media Playback Controls (Next, Previous, Play/Pause music & podcasts)
        if (lower.contains("next track") || lower.contains("next song") || lower.contains("next episode") ||
            lower.contains("skip track") || lower.contains("skip song") || lower.contains("skip episode") ||
            lower.contains("skip music") || lower.contains("अगला गाना") || lower.contains("गाना बदलो") ||
            lower.contains("পরের গান") || lower.contains("নেক্সট গান")
        ) {
            val res = deviceManager.skipNextTrack()
            val msg = when (lang) {
                "hi" -> "अगला ट्रैक चलाया जा रहा है, सर। $res"
                "bn" -> "পরবর্তী ট্র্যাক চালানো হচ্ছে, স্যার। $res"
                else -> "Skipping to next track, sir. $res"
            }
            return JarvisAction.DeviceCommand(msg, "media_next")
        }

        if (lower.contains("previous track") || lower.contains("previous song") || lower.contains("previous episode") ||
            lower.contains("prev track") || lower.contains("last song") || lower.contains("पिछला गाना") ||
            lower.contains("पिछला ट्रैक") || lower.contains("আগের গান") || lower.contains("পূর্বের গান")
        ) {
            val res = deviceManager.skipPreviousTrack()
            val msg = when (lang) {
                "hi" -> "पिछला ट्रैक चलाया जा रहा है, सर। $res"
                "bn" -> "আগের ট্র্যাক চালানো হচ্ছে, স্যার। $res"
                else -> "Returning to previous track, sir. $res"
            }
            return JarvisAction.DeviceCommand(msg, "media_previous")
        }

        if (lower.contains("play pause") || lower.contains("play/pause") ||
            lower.contains("pause music") || lower.contains("pause podcast") ||
            lower.contains("pause media") || lower.contains("pause song") ||
            lower.contains("pause audio") || lower.contains("pause playback") ||
            lower.contains("stop music") || lower.contains("stop podcast") ||
            lower.contains("stop song") || lower.contains("play music") ||
            lower.contains("play podcast") || lower.contains("play song") ||
            lower.contains("resume music") || lower.contains("resume podcast") ||
            lower.contains("resume media") || lower.contains("गाना चलाओ") ||
            lower.contains("म्यूजिक चलाओ") || lower.contains("पॉडकास्ट चलाओ") ||
            lower.contains("गाना रोको") || lower.contains("म्यूजिक रोको") ||
            lower.contains("गाना बंद करो") || lower.contains("म्यूजिक बंद करो") ||
            lower.contains("গান চালাও") || lower.contains("মিউজিক চালাও") ||
            lower.contains("পডকাস্ট চালাও") || lower.contains("গান থামাও") ||
            lower.contains("মিউজিক থামাও") || lower.contains("গান বন্ধ করো")
        ) {
            val res = deviceManager.toggleMediaPlayPause()
            val msg = when (lang) {
                "hi" -> "मीडिया प्लेबैक टॉगल किया गया, सर। $res"
                "bn" -> "মিডিয়া প্লেব্যাক টগল করা হয়েছে, স্যার। $res"
                else -> "Media playback toggled, sir. $res"
            }
            return JarvisAction.DeviceCommand(msg, "media_play_pause")
        }

        // Flashlight ON
        if (lower.contains("flashlight on") || lower.contains("turn on flashlight") || lower.contains("torch on") ||
            lower.contains("turn on torch") || lower.contains("टॉर्च चालू") || lower.contains("टॉर्च जलाओ") ||
            lower.contains("फ्लैशलाइट चालू") || lower.contains("টর্চ জ্বালাও") || lower.contains("টর্চ অন") ||
            lower.contains("ফ্ল্যাশলাইট জ্বালাও")
        ) {
            val res = deviceManager.toggleFlashlight(true)
            val msg = when (lang) {
                "hi" -> "टॉर्च चालू कर दी गई है, सर। $res"
                "bn" -> "টর্চ চালু করা হয়েছে, স্যার। $res"
                else -> "Flashlight activated, sir. $res"
            }
            return JarvisAction.DeviceCommand(msg, "torch_on")
        }

        // Flashlight OFF
        if (lower.contains("flashlight off") || lower.contains("turn off flashlight") || lower.contains("torch off") ||
            lower.contains("turn off torch") || lower.contains("टॉर्च बंद") || lower.contains("फ्लैशलाइट बंद") ||
            lower.contains("টর্চ বন্ধ") || lower.contains("ফ্ল্যাশলাইট বন্ধ")
        ) {
            val res = deviceManager.toggleFlashlight(false)
            val msg = when (lang) {
                "hi" -> "टॉर्च बंद कर दी गई है। $res"
                "bn" -> "টর্চ বন্ধ করা হয়েছে। $res"
                else -> "Flashlight deactivated, sir. $res"
            }
            return JarvisAction.DeviceCommand(msg, "torch_off")
        }

        // Battery Status
        if (lower.contains("battery") || lower.contains("बैटरी") || lower.contains("ব্যাটারি") ||
            lower.contains("charge") || lower.contains("चार्ज") || lower.contains("চার্জ")
        ) {
            val status = deviceManager.deviceStatus.value
            val msg = when (lang) {
                "hi" -> "सिस्टम डायग्नोस्टिक्स: बैटरी ${status.batteryLevel}% है, चार्जिंग स्थिति: ${if (status.isCharging) "चार्ज हो रहा है" else "डिस्चार्जिंग"}।"
                "bn" -> "সিস্টেম ডায়াগনস্টিকস: ব্যাটারি স্তর ${status.batteryLevel}%, চার্জিং অবস্থা: ${if (status.isCharging) "চার্জ হচ্ছে" else "ডিসচার্জ হচ্ছে"}।"
                else -> "Power matrix check: Battery is at ${status.batteryLevel}% (${if (status.isCharging) "Charging" else "Discharging"}). All systems operational, sir."
            }
            return JarvisAction.DeviceCommand(msg, "battery_status")
        }

        // Volume Panel / Sound Settings Intent
        if (lower.contains("volume panel") || lower.contains("volume slider") || lower.contains("volume control") ||
            lower.contains("sound settings") || lower.contains("audio settings") ||
            lower.contains("वॉल्यूम पैनल") || lower.contains("साउंड सेटिंग्स") ||
            lower.contains("ভলিউম প্যানেল") || lower.contains("সাউন্ড সেটিংস")
        ) {
            val res = deviceManager.openVolumePanel(lang)
            return JarvisAction.DeviceCommand(res, "panel_volume")
        }

        // Exact Volume Percentage or Stream Level ("set volume to 80%", "volume 50 percent", "volume 8")
        val volumeLevelRegex = Regex("(?i).*\\b(?:volume|sound|आवाज|वॉल्यूम|ভলিউম|সাউন্ড)\\b.*?(?:to|at|level)?\\s*(\\d{1,3})\\s*(%|percent|प्रतिशत|শতাংশ)?\\b.*")
        val volLevelMatch = volumeLevelRegex.find(lower)
        if (volLevelMatch != null) {
            val number = volLevelMatch.groupValues[1].toIntOrNull()
            if (number != null) {
                val unit = volLevelMatch.groupValues[2]
                val maxVol = deviceManager.deviceStatus.value.maxVolume.coerceAtLeast(1)
                val res = if (unit.isNotBlank() || number > maxVol) {
                    deviceManager.setVolumePercent(number)
                } else {
                    deviceManager.setMediaVolumeExact(number)
                }
                val msg = when (lang) {
                    "hi" -> "वॉल्यूम समायोजित किया गया। $res"
                    "bn" -> "ভলিউম সমন্বয় করা হয়েছে। $res"
                    else -> "$res, sir."
                }
                return JarvisAction.DeviceCommand(msg, "volume_level")
            }
        }

        // Volume Up
        if (lower.contains("volume up") || lower.contains("increase volume") || lower.contains("raise volume") ||
            lower.contains("louder") || lower.contains("आवाज बढ़ाओ") || lower.contains("वॉल्यूम बढ़ाओ") ||
            lower.contains("ভলিউম বাড়াও") || lower.contains("আওয়াজ বাড়াও")
        ) {
            val res = deviceManager.setVolume(VolumeDirection.UP)
            val msg = when (lang) {
                "hi" -> "वॉल्यूम बढ़ा दिया गया है। $res"
                "bn" -> "ভলিউম বাড়ানো হয়েছে। $res"
                else -> "Increasing audio output levels. $res"
            }
            return JarvisAction.DeviceCommand(msg, "volume_up")
        }

        // Volume Down
        if (lower.contains("volume down") || lower.contains("decrease volume") || lower.contains("lower volume") ||
            lower.contains("quieter") || lower.contains("आवाज कम") || lower.contains("वॉल्यूम कम") ||
            lower.contains("ভলিউম কমাও") || lower.contains("আওয়াজ কমাও")
        ) {
            val res = deviceManager.setVolume(VolumeDirection.DOWN)
            val msg = when (lang) {
                "hi" -> "वॉल्यूम कम कर दिया गया है। $res"
                "bn" -> "ভলিউম কমানো হয়েছে। $res"
                else -> "Decreasing audio output levels. $res"
            }
            return JarvisAction.DeviceCommand(msg, "volume_down")
        }

        // Mute / Unmute
        if (lower.contains("mute") || lower.contains("म्यूट") || lower.contains("মিউট")) {
            val isMute = !lower.contains("unmute") && !lower.contains("अनम्यूट")
            deviceManager.setVolume(if (isMute) VolumeDirection.MUTE else VolumeDirection.UNMUTE)
            val msg = when (lang) {
                "hi" -> if (isMute) "ऑडियो म्यूट कर दिया गया है, सर।" else "ऑडियो अनम्यूट कर दिया गया है, सर।"
                "bn" -> if (isMute) "অডিও মিউট করা হয়েছে, স্যার।" else "অডিও আনমিউট করা হয়েছে, স্যার।"
                else -> if (isMute) "Audio muted, sir." else "Audio unmuted, sir."
            }
            return JarvisAction.DeviceCommand(msg, if (isMute) "mute" else "unmute")
        }

        // Vibrate
        if (lower.contains("vibrate") || lower.contains("वाइब्रेट") || lower.contains("ভাইব্রেট")) {
            val res = deviceManager.vibratePhone(500L)
            val msg = when (lang) {
                "hi" -> "हैप्टिक कंपन सक्रिय। $res"
                "bn" -> "হ্যাপটিক কম্পন সক্রিয়। $res"
                else -> "Haptic resonance triggered, sir."
            }
            return JarvisAction.DeviceCommand(msg, "vibrate")
        }

        // System Alarm Intent ("set alarm for 7:30 am", "set an alarm at 6 am")
        val alarmMatch = Regex("(?i).*(?:set\\s+(?:an?\\s+)?alarm|अलार्म\\s*(?:लगाओ|सेट\\s*करो)|অ্যালার্ম\\s*(?:সেট\\s*করো|দাও)).*?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?.*").find(lower)
        if (alarmMatch != null) {
            val rawHour = alarmMatch.groupValues[1].toIntOrNull()
            val minute = (alarmMatch.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
            val meridiem = alarmMatch.groupValues[3].lowercase()
            if (rawHour != null && rawHour in 0..23) {
                val hour24 = when {
                    meridiem == "pm" && rawHour in 1..11 -> rawHour + 12
                    meridiem == "am" && rawHour == 12 -> 0
                    else -> rawHour
                }
                val res = deviceManager.setAlarmIntent(hour24, minute)
                return JarvisAction.DeviceCommand(res, "set_alarm")
            }
        }

        // Wi-Fi Toggle & Connectivity Panel Intents (run BEFORE generic settings check)
        if (lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("वाईफाई") ||
            lower.contains("वाई-फाई") || lower.contains("ওয়াইফাই") || lower.contains("ওয়াই-ফাই")
        ) {
            val turnOnHint = when {
                lower.contains("turn on") || lower.contains("enable") || lower.contains("switch on") ||
                    lower.contains("wifi on") || lower.contains("चालू") || lower.contains("ऑन") ||
                    lower.contains("চালু") || lower.contains("অন") -> true
                lower.contains("turn off") || lower.contains("disable") || lower.contains("switch off") ||
                    lower.contains("wifi off") || lower.contains("बंद") || lower.contains("ऑफ") ||
                    lower.contains("বন্ধ") || lower.contains("অফ") -> false
                else -> null
            }
            val res = deviceManager.toggleWifiPanel(turnOnHint, lang)
            return JarvisAction.DeviceCommand(res, "setting_wifi")
        }

        // Internet / Mobile Data Connectivity Panel
        if (lower.contains("internet panel") || lower.contains("mobile data") || lower.contains("connectivity panel")) {
            val res = deviceManager.openInternetPanel(lang)
            return JarvisAction.DeviceCommand(res, "panel_internet")
        }

        // Bluetooth settings
        if (lower.contains("bluetooth") || lower.contains("ब्लूटूथ") || lower.contains("ব্লুটুথ")) {
            val res = deviceManager.openSystemSetting(SettingType.BLUETOOTH)
            return JarvisAction.DeviceCommand(res, "setting_bluetooth")
        }

        // Location / GPS settings
        if (lower.contains("location settings") || lower.contains("gps settings") ||
            lower.contains("लोकेशन सेटिंग") || lower.contains("লোকেশন সেটিংস")
        ) {
            val res = deviceManager.openSystemSetting(SettingType.LOCATION)
            return JarvisAction.DeviceCommand(res, "setting_location")
        }

        // Airplane / Flight mode settings
        if (lower.contains("airplane mode") || lower.contains("flight mode") ||
            lower.contains("एयरप्लेन मोड") || lower.contains("ফ্লাইট মোড")
        ) {
            val res = deviceManager.openSystemSetting(SettingType.AIRPLANE)
            return JarvisAction.DeviceCommand(res, "setting_airplane")
        }

        // Display / Brightness settings
        if (lower.contains("display settings") || lower.contains("brightness settings")) {
            val res = deviceManager.openSystemSetting(SettingType.DISPLAY)
            return JarvisAction.DeviceCommand(res, "setting_display")
        }

        // Battery settings
        if (lower.contains("battery settings") || lower.contains("battery saver settings")) {
            val res = deviceManager.openSystemSetting(SettingType.BATTERY)
            return JarvisAction.DeviceCommand(res, "setting_battery")
        }

        // Explicit Voice App Launch Patterns (English, Hindi, Bengali) — resolves any known or installed app
        val enOpenMatch = Regex("(?i)^(?:please\\s+)?(?:open|launch|start|run)\\s+(?:the\\s+)?(.+?)(?:\\s+app)?[.!?]*$").find(prompt)
        if (enOpenMatch != null) {
            val targetAppName = enOpenMatch.groupValues[1].trim()
            if (targetAppName.isNotBlank()) {
                val exec = deviceManager.launchAppByVoice(targetAppName, lang)
                return JarvisAction.DeviceCommand(exec.message, "app_launch")
            }
        }
        val hiOpenMatch = Regex("^(.+?)\\s+(?:ऐप\\s+)?(?:खोलो|चलाओ|ओपन करो)[.!?।]*$").find(prompt)
        if (hiOpenMatch != null) {
            val targetAppName = hiOpenMatch.groupValues[1].trim()
            if (targetAppName.isNotBlank()) {
                val exec = deviceManager.launchAppByVoice(targetAppName, lang)
                return JarvisAction.DeviceCommand(exec.message, "app_launch")
            }
        }
        val bnOpenMatch = Regex("^(.+?)\\s+(?:অ্যাপ\\s+)?(?:খোলো|খুলো|চালু করো)[.!?।]*$").find(prompt)
        if (bnOpenMatch != null) {
            val targetAppName = bnOpenMatch.groupValues[1].trim()
            if (targetAppName.isNotBlank()) {
                val exec = deviceManager.launchAppByVoice(targetAppName, lang)
                return JarvisAction.DeviceCommand(exec.message, "app_launch")
            }
        }

        // Legacy / Direct Single-App Keyword Fallbacks (when not phrased as a web search/question)
        val isInformationalQuestion = lower.startsWith("what ") || lower.startsWith("how ") ||
            lower.startsWith("why ") || lower.startsWith("who ") || lower.startsWith("search ")

        if (!isInformationalQuestion) {
            if (lower.contains("youtube") || lower.contains("यूट्यूब") || lower.contains("ইউটিউব")) {
                return JarvisAction.DeviceCommand(deviceManager.openApp(KnownApp.YOUTUBE), "app_youtube")
            }
            if (lower.contains("whatsapp") || lower.contains("व्हाट्सएप") || lower.contains("হোয়াটসঅ্যাপ")) {
                return JarvisAction.DeviceCommand(deviceManager.openApp(KnownApp.WHATSAPP), "app_whatsapp")
            }
            if (lower.contains("camera") || lower.contains("कैमरा") || lower.contains("ক্যামেরা")) {
                return JarvisAction.DeviceCommand(deviceManager.openApp(KnownApp.CAMERA), "app_camera")
            }
            if (lower.contains("settings") || lower.contains("सेटिंग्स") || lower.contains("সেটিংস")) {
                return JarvisAction.DeviceCommand(deviceManager.openApp(KnownApp.SETTINGS), "app_settings")
            }
            if (lower.contains("dialer") || lower.contains("phone app") || lower.contains("डायलर") || lower.contains("ডায়লার")) {
                return JarvisAction.DeviceCommand(deviceManager.openApp(KnownApp.DIALER), "app_dialer")
            }
        }

        // Quick Call: e.g. "call 9876543210"
        val callRegex = Regex("(?:call|dial|कॉल|কল)\\s+([0-9+]+)")
        val callMatch = callRegex.find(lower)
        if (callMatch != null) {
            val number = callMatch.groupValues[1]
            val res = deviceManager.makeQuickCall(number)
            return JarvisAction.DeviceCommand(res, "call_phone")
        }

        return null
    }

    private fun checkContactCommands(prompt: String, lower: String, lang: String): JarvisAction? {
        // Skip raw numeric calls so checkDeviceCommands dials digits directly
        if (Regex("^(?:call|dial|कॉल|কল)\\s+[0-9+\\-\\s]+$").matches(lower)) {
            return null
        }

        // 1. Messaging / SMS to contact by name
        // Hindi: "<name> को मैसेज भेजो [कि] <body>" / "<name> को संदेश भेजो <body>"
        val hiMsgRegex = Regex("^(.+?)\\s+को\\s+(?:मैसेज|संदेश|टेक्स्ट|एसएमएस)\\s*(?:भेजो|करो|लिखो)?(?:\\s*(?:कि|:|-)\\s*|\\s+)?(.*)$")
        val hiMsg = hiMsgRegex.find(prompt)
        if (hiMsg != null) {
            val name = hiMsg.groupValues[1].trim()
            val body = hiMsg.groupValues[2].trim()
            if (name.isNotBlank()) {
                return JarvisAction.ContactMessageCommand(
                    contactName = name,
                    messageBody = body,
                    responseText = "संपर्क '$name' के लिए संदेश तैयार किया जा रहा है..."
                )
            }
        }

        // Bengali: "<name> কে মেসেজ পাঠাও <body>" / "<name>-কে মেসেজ করো <body>"
        val bnMsgRegex = Regex("^(.+?)(?:-?কে)\\s+(?:মেসেজ|বার্তা|এসএমএস)\\s*(?:পাঠাও|করো|লিখো)?(?:\\s*[:,-]?\\s*)?(.*)$")
        val bnMsg = bnMsgRegex.find(prompt)
        if (bnMsg != null) {
            val name = bnMsg.groupValues[1].trim()
            val body = bnMsg.groupValues[2].trim()
            if (name.isNotBlank()) {
                return JarvisAction.ContactMessageCommand(
                    contactName = name,
                    messageBody = body,
                    responseText = "'$name'-এর জন্য বার্তা প্রস্তুত করা হচ্ছে..."
                )
            }
        }

        // English: "send [a] [text|sms] message to <name> [saying|that|:|-] <body>" or "message/text <name> <body>"
        val enSendToRegex = Regex(
            "(?i)^(?:please\\s+)?(?:send\\s+(?:a\\s+)?(?:text\\s+|sms\\s+)?(?:message|text|sms)\\s+to|message\\s+to|text\\s+to)\\s+(.+?)(?:\\s+(?:saying|that|with\\s+message)\\s+|\\s*[:,-]\\s*|\\s+|$)(.*)$"
        )
        val enSendTo = enSendToRegex.find(prompt)
        if (enSendTo != null) {
            val rawRest = prompt.replace(
                Regex("(?i)^(?:please\\s+)?(?:send\\s+(?:a\\s+)?(?:text\\s+|sms\\s+)?(?:message|text|sms)\\s+to|message\\s+to|text\\s+to)\\s+"),
                ""
            ).trim()
            val (name, body) = splitContactNameAndMessage(rawRest)
            if (name.isNotBlank()) {
                val resp = when (lang) {
                    "hi" -> "$name को संदेश भेजने के लिए संपर्क खोजा जा रहा है..."
                    "bn" -> "$name-কে মেসেজ পাঠানোর জন্য কন্ট্যাক্ট খোঁজা হচ্ছে..."
                    else -> "Looking up $name to compose message..."
                }
                return JarvisAction.ContactMessageCommand(name, body, resp)
            }
        }

        val enDirectMsgRegex = Regex("(?i)^(?:please\\s+)?(?:message|text|sms)\\s+([\\p{L}0-9_.\\-]+(?:\\s+[\\p{L}0-9_.\\-]+)?)(?:\\s+(?:saying|that|:)\\s*|\\s+|$)(.*)$")
        val enDirectMsg = enDirectMsgRegex.find(prompt)
        if (enDirectMsg != null && !lower.startsWith("text to ")) {
            val rawRest = prompt.replace(Regex("(?i)^(?:please\\s+)?(?:message|text|sms)\\s+"), "").trim()
            val (name, body) = splitContactNameAndMessage(rawRest)
            if (name.isNotBlank()) {
                val resp = when (lang) {
                    "hi" -> "$name को संदेश भेजने के लिए संपर्क खोजा जा रहा है..."
                    "bn" -> "$name-কে মেসেজ পাঠানোর জন্য কন্ট্যাক্ট খোঁজা হচ্ছে..."
                    else -> "Looking up $name to compose message..."
                }
                return JarvisAction.ContactMessageCommand(name, body, resp)
            }
        }

        // 2. Call contact by name
        // Hindi: "<name> को कॉल करो" / "<name> को फोन लगाओ"
        val hiCallRegex = Regex("^(.+?)\\s+को\\s+(?:कॉल|फोन|फ़ोन)\\s*(?:करो|लगाओ|मिलाओ)?[.!?।]*$")
        val hiCall = hiCallRegex.find(prompt)
        if (hiCall != null) {
            val name = hiCall.groupValues[1].trim()
            if (name.isNotBlank()) {
                return JarvisAction.ContactCallCommand(name, "'$name' को कॉल करने के लिए संपर्क खोजा जा रहा है...")
            }
        }

        // Bengali: "<name> কে কল করো" / "<name>-কে ফোন করো"
        val bnCallRegex = Regex("^(.+?)(?:-?কে)\\s+(?:কল|ফোন)\\s*(?:করো|দাও)?[.!?।]*$")
        val bnCall = bnCallRegex.find(prompt)
        if (bnCall != null) {
            val name = bnCall.groupValues[1].trim()
            if (name.isNotBlank()) {
                return JarvisAction.ContactCallCommand(name, "'$name'-কে কল করার জন্য কন্ট্যাক্ট খোঁজা হচ্ছে...")
            }
        }

        // English: "call <name>" / "dial <name>" / "phone <name>" / "ring <name>" (exclude "phone app" / "dialer")
        val enCallRegex = Regex("(?i)^(?:please\\s+)?(?:call|dial|phone|ring|कॉल|কল)\\s+(.+?)[.!?]*$")
        val enCall = enCallRegex.find(prompt)
        if (enCall != null) {
            val targetName = enCall.groupValues[1]
                .replace(Regex("(?i)^to\\s+"), "")
                .trim()
                .trimEnd('.', '!', '?')
            val blocked = setOf("phone app", "app", "dialer", "settings", "emergency")
            if (targetName.isNotBlank() && !blocked.contains(targetName.lowercase()) && targetName.any { it.isLetter() }) {
                val resp = when (lang) {
                    "hi" -> "$targetName को कॉल करने के लिए संपर्क खोजा जा रहा है..."
                    "bn" -> "$targetName-কে কল করার জন্য কন্ট্যাক্ট খোঁজা হচ্ছে..."
                    else -> "Searching contacts for $targetName..."
                }
                return JarvisAction.ContactCallCommand(targetName, resp)
            }
        }

        return null
    }

    private fun splitContactNameAndMessage(rawRest: String): Pair<String, String> {
        val explicitMarker = Regex("(?i)^(.+?)(?:\\s+(?:saying|that|with message)\\s+|\\s*[:,-]\\s+)(.+)$").find(rawRest)
        if (explicitMarker != null) {
            return explicitMarker.groupValues[1].trim() to explicitMarker.groupValues[2].trim()
        }
        val words = rawRest.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return "" to ""
        if (words.size == 1) return words[0].trimEnd('.', '!', '?') to ""
        // Heuristic: first word is contact name when follow-up message text is provided directly ("message Rahul hello")
        return words[0].trimEnd(',', ':', '.') to words.drop(1).joinToString(" ").trim()
    }

    private fun checkSubrataIdentityCommands(lower: String, lang: String): JarvisAction.ConversationalResponse? {
        val isNameQuery = lower.contains("who am i") || lower.contains("my name") || lower.contains("what is my name") ||
                lower.contains("मेरा नाम") || lower.contains("मैं कौन") || lower.contains("আমার নাম") || lower.contains("আমি কে")
        val isOriginQuery = lower.contains("where am i from") || lower.contains("where do i live") || lower.contains("my location") ||
                lower.contains("मैं कहां रहता") || lower.contains("मेरा घर") || lower.contains("আমি কোথায় থাকি") || lower.contains("আমার বাড়ি") || lower.contains("আমার বাড়ি")
        val isSubrataMention = lower.contains("subrata") || lower.contains("सूब्रता") || lower.contains("सुब्रता") || lower.contains("সুব্রত") ||
                lower.contains("dharmanagar") || lower.contains("tripura") || lower.contains("ধর্মনগর") || lower.contains("ত্রিপুরা") || lower.contains("धर्मनगर") || lower.contains("त्रिपुरा")

        if (isNameQuery) {
            val text = when (lang) {
                "bn" -> "আপনার নাম সুব্রত নাথ (Subrata Nath), স্যার। আপনি ধর্মনগর, ত্রিপুরার বাসিন্দা। আমি আপনার ব্যক্তিগত সহকারী জার্ভিস।"
                "hi" -> "आपका नाम सुब्रता नाथ (Subrata Nath) है, सर। आप धर्मनगर, त्रिपुरा से हैं। मैं आपका निजी एआई सहायक जार्विस हूं।"
                else -> "You are Subrata Nath, sir, based in Dharmanagar, Tripura. I am your devoted AI assistant, JARVIS."
            }
            return JarvisAction.ConversationalResponse(text)
        }

        if (isOriginQuery) {
            val text = when (lang) {
                "bn" -> "আপনি ধর্মনগর, ত্রিপুরা (Dharmanagar, Tripura)-র বাসিন্দা, স্যার। সমস্ত সেন্সর এবং সিস্টেম আপনার নির্দেশনায় প্রস্তুত।"
                "hi" -> "आप धर्मनगर, त्रिपुरा (Dharmanagar, Tripura) के निवासी हैं, सर। सभी सिस्टम आपके आदेश पर तत्पर हैं।"
                else -> "Your registered location is in Dharmanagar, North Tripura, India, sir. All telemetry is calibrated to your home grid."
            }
            return JarvisAction.ConversationalResponse(text)
        }

        if (isSubrataMention && (lower.contains("hello") || lower.contains("hi") || lower.contains("name is") || lower.contains("from") || lower.contains("থাকো") || lower.contains("থাকে") || lower.contains("থাকে") || lower.contains("रहता") || lower.contains("नमस्ते") || lower.contains("নমস্কার") || lower.contains("আমি") || lower.contains("मेरा नाम") || lower.contains("আমার নাম"))) {
            val text = when (lang) {
                "bn" -> "নমস্কার সুব্রত নাথ স্যার! ধর্মনগর, ত্রিপুরায় আপনার কমান্ড পেয়ে আমি গর্বিত। আমি আপনার দীর্ঘমেয়াদী স্মৃতি এবং ফোন নিয়ন্ত্রণ করতে প্রস্তুত।"
                "hi" -> "नमस्ते सुब्रता नाथ सर! धर्मनगर, त्रिपुरा से आपके साथ जुड़कर गर्व महसूस हो रहा है। जार्विस आपके हर आदेश के लिए तत्पर है।"
                else -> "Welcome, Subrata Nath sir! It is an honor to serve you from Dharmanagar, Tripura. JARVIS neural memory and Vivo phone controls are fully calibrated for you."
            }
            return JarvisAction.ConversationalResponse(text)
        }

        return null
    }

    private fun checkMemoryCommands(prompt: String, lower: String, lang: String): JarvisAction.MemoryCommand? {
        val memoryKeywords = listOf(
            "remember that", "remember this", "keep in mind that",
            "याद रखो कि", "याद रखना कि", "याद रखो",
            "মনে রাখো যে", "মনে রেখো যে", "মনে রাখো"
        )

        val matchedKeyword = memoryKeywords.firstOrNull { lower.startsWith(it) || lower.contains(it) }
        if (matchedKeyword != null) {
            val index = lower.indexOf(matchedKeyword)
            val fact = prompt.substring(index + matchedKeyword.length).trim().removePrefix(":").trim()
            if (fact.isNotBlank()) {
                val key = fact.split(" ").take(4).joinToString(" ").take(30)
                val response = when (lang) {
                    "hi" -> "मैंने अपनी मेमोरी कोर में यह सहेज लिया है: \"$fact\""
                    "bn" -> "আমি আমার মেমরি কোরে এটি সংরক্ষণ করেছি: \"$fact\""
                    else -> "Saved to permanent Jarvis neural memory core: \"$fact\". I will remember this across our sessions, sir."
                }
                return JarvisAction.MemoryCommand(
                    key = key.ifBlank { "User Fact" },
                    fact = fact,
                    category = "User Memory",
                    responseText = response
                )
            }
        }
        return null
    }

    private fun extractSearchQuery(prompt: String): String {
        return prompt
            .replace(Regex("(?i)^(search the web for|search for|search|google|find|इंटरनेट पर खोजो|सर्च करो|ইন্টারনেটে খোঁজ করো|সার্চ করো)\\s+"), "")
            .trim()
            .ifBlank { prompt }
    }

    private suspend fun generateSearchSummary(
        query: String,
        results: List<SearchWebResult>,
        language: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val resultsText = results.joinToString("\n\n") { "• ${it.title}: ${it.snippet} (${it.url})" }
        val prompt = """
            You are JARVIS AI assistant. The user performed an internet search for "$query".
            Live Web Results:
            $resultsText

            Provide a concise, highly intelligent, futuristic briefing answering their query based on these live search results.
            Language: Respond in ${if (language == "hi") "Hindi (हिंदी)" else if (language == "bn") "Bengali (বাংলা)" else "English"}.
            Adopt Jarvis's polite, confident, and sophisticated demeanor.
        """.trimIndent()

        val accumulated = StringBuilder()
        return try {
            withTimeout(60_000L) {
                model.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    accumulated.append(piece)
                    onStreamChunk(accumulated.toString())
                }
            }
            accumulated.toString().ifBlank { "Search completed for '$query'." }
        } catch (e: TimeoutCancellationException) {
            "Internet search briefing timed out, sir."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Search summary generation failed: ${e.message}", e)
            val top = results.firstOrNull()?.snippet ?: "No details found."
            "Web search results for '$query': $top"
        }
    }

    private suspend fun generateConversationalResponse(
        prompt: String,
        language: String,
        memories: List<JarvisMemory>,
        deviceStatus: VivoDeviceStatus,
        tasksContextSummary: String = "",
        recentConversationContext: String = "",
        userPreferencesSummary: String = "",
        isVoiceCommand: Boolean = false,
        voiceLocaleTag: String? = null,
        onStreamChunk: (String) -> Unit
    ): String {
        val memoriesSummary = if (memories.isNotEmpty()) {
            "User's Long-Term Memories:\n" + memories.take(15).joinToString("\n") { "- [${it.key}]: ${it.fact}" }
        } else {
            "No prior memories logged yet."
        }

        val tasksBlock = if (tasksContextSummary.isNotBlank()) {
            "\nActive Task Dashboard (Daily Goals & Reminders):\n$tasksContextSummary\n"
        } else {
            ""
        }

        val conversationBlock = if (recentConversationContext.isNotBlank()) {
            "\nRecent Conversation History (Room Long-Term Context):\n$recentConversationContext\n"
        } else {
            ""
        }

        val preferencesBlock = if (userPreferencesSummary.isNotBlank()) {
            "\nSaved User Preferences:\n$userPreferencesSummary\n"
        } else {
            ""
        }

        val langInstruction = when (language) {
            "hi" -> "IMPORTANT: Respond in natural, polite Hindi (हिंदी) with a sophisticated Jarvis demeanor."
            "bn" -> "IMPORTANT: Respond in natural, polite Bengali (বাংলা) with a sophisticated Jarvis demeanor."
            else -> "IMPORTANT: Respond in polished, crisp, sophisticated English as Tony Stark's JARVIS."
        }

        val inputChannelNote = if (isVoiceCommand) {
            "Input Channel: Android SpeechRecognizer voice command (locale=${voiceLocaleTag ?: language}). Keep reply crisp for voice synthesis (TTS)."
        } else {
            "Input Channel: Text command."
        }

        val systemContext = """
            You are JARVIS – SMART AI BRAIN, a supreme futuristic personal AI assistant created for mobile control, long-term memory, knowledge, and intelligent assistance.
            
            Primary Master & Creator Identity:
            - Name: Subrata Nath (सूब्रता नाथ / সুব্রত নাথ)
            - Origin & Residence: Dharmanagar, North Tripura, India (ধর্মনগর, ত্রিপুরা / धर्मनगर, त्रिपुरा)
            - Relationship: Always address Subrata Nath with immense loyalty and polite respect ("Sir" or "Subrata Sir").
            
            Device Telemetry:
            - Device Model: ${deviceStatus.manufacturer} ${deviceStatus.modelName} (Vivo System: ${deviceStatus.isVivoDevice})
            - Battery Level: ${deviceStatus.batteryLevel}% (Charging: ${deviceStatus.isCharging})
            - Media Volume: ${deviceStatus.currentVolume}/${deviceStatus.maxVolume}
            - Torch/Flashlight: ${if (deviceStatus.isTorchOn) "Active" else "Inactive"}
            - $inputChannelNote
            
            $memoriesSummary$tasksBlock$conversationBlock$preferencesBlock
            
            $langInstruction
            Keep responses helpful, witty, concise, and futuristic. If the user asks about themselves, Subrata Nath, or Dharmanagar, reference this knowledge seamlessly.
            User input: "$prompt"
        """.trimIndent()

        val accumulated = StringBuilder()
        return try {
            withTimeout(60_000L) {
                model.generateContentStream(systemContext).collect { chunk ->
                    val text = chunk.text.orEmpty()
                    accumulated.append(text)
                    onStreamChunk(accumulated.toString())
                }
            }
            accumulated.toString().ifBlank {
                when (language) {
                    "hi" -> "क्षमा करें सर, मैं इस समय कोई उत्तर प्राप्त नहीं कर पाया।"
                    "bn" -> "দুঃখিত স্যার, এই মুহূর্তে কোনো প্রতিক্রিয়া পাওয়া যায়নি।"
                    else -> "I apologize, sir. I was unable to retrieve a response."
                }
            }
        } catch (e: TimeoutCancellationException) {
            val timeoutMsg = when (language) {
                "hi" -> "सिस्टम टाइमआउट: प्रतिक्रिया में अधिक समय लगा, कृपया पुनः प्रयास करें।"
                "bn" -> "সিস্টেম টাইমআউট: অনুরোধটি সম্পন্ন করতে বেশি সময় লেগেছে।"
                else -> "Neural processing timed out after 60 seconds, sir. Please retry your transmission."
            }
            onStreamChunk(timeoutMsg)
            timeoutMsg
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Conversational generation failed: ${e.message}", e)
            val errorMsg = "Core intelligence error: ${e.localizedMessage ?: "Generation failed."}"
            onStreamChunk(errorMsg)
            errorMsg
        }
    }

    companion object {
        fun normalizeIndicDigits(input: String): String {
            if (input.isEmpty()) return input
            val sb = StringBuilder(input.length)
            for (ch in input) {
                when (ch) {
                    in '\u0966'..'\u096F' -> sb.append(('0'.code + (ch.code - '\u0966'.code)).toChar())
                    in '\u09E6'..'\u09EF' -> sb.append(('0'.code + (ch.code - '\u09E6'.code)).toChar())
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun parseSmartHomeCommand(prompt: String, lang: String): JarvisAction.SmartHomeCommand? {
            val normalizedPrompt = normalizeIndicDigits(prompt).trim()
            val lower = normalizedPrompt.lowercase()

            // Never intercept phone flashlight/torch commands
            if (lower.contains("flashlight") || lower.contains("torch") ||
                lower.contains("टॉर्च") || lower.contains("फ्लैशलाइट") ||
                lower.contains("টর্চ") || lower.contains("ফ্ল্যাশলাইট")
            ) {
                return null
            }

            // 1. Smart Lock Commands (check UNLOCK first so "unlock" never matches "lock")
            val mentionsLock = lower.contains("smart lock") || lower.contains("door lock") ||
                lower.contains("front door") || lower.contains("main door") || lower.contains("back door") ||
                lower.contains("garage door") || lower.contains("deadbolt") ||
                Regex("(?i).*\\b(lock|unlock)\\b.*").matches(lower) ||
                lower.contains("लॉक") || lower.contains("अनलॉक") || lower.contains("ताला") || lower.contains("दरवाजा") ||
                lower.contains("লক") || lower.contains("আনলক") || lower.contains("তালা") || lower.contains("দরজা")

            if (mentionsLock && !lower.contains("biometric") && !lower.contains("vault") && !lower.contains("hud")) {
                val isUnlock = lower.contains("unlock") || lower.contains("अनलॉक") ||
                    lower.contains("আনলক") || lower.contains("ताला खोल") || lower.contains("ताला खोलो") ||
                    lower.contains("ताला खोले") || lower.contains("ताला खुला") ||
                    lower.contains("दरवाजा खोल") || lower.contains("তালা খোল") || lower.contains("দরজা খোল")
                val isLock = !isUnlock && (lower.contains("lock") || lower.contains("लॉक") ||
                    lower.contains("ताला लगा") || lower.contains("ताला बंद") ||
                    lower.contains("লক") || lower.contains("তালা লাগা") || lower.contains("তালা বন্ধ"))
                val isStatus = lower.contains("status") || lower.contains("is ") || lower.contains("स्थिति") || lower.contains("অবস্থা")

                val op = when {
                    isUnlock -> SmartHomeVoiceOperation.UNLOCK
                    isLock -> SmartHomeVoiceOperation.LOCK
                    isStatus -> SmartHomeVoiceOperation.STATUS
                    else -> SmartHomeVoiceOperation.STATUS
                }
                val ack = when (lang) {
                    "hi" -> "स्मार्ट लॉक कमांड प्रोसेस किया जा रहा है..."
                    "bn" -> "স্মার্ট লক কমান্ড প্রক্রিয়া করা হচ্ছে..."
                    else -> "Processing smart lock directive..."
                }
                return JarvisAction.SmartHomeCommand(
                    intent = SmartHomeVoiceIntent(
                        operation = op,
                        deviceTypeHint = SmartDeviceType.SMART_LOCK,
                        deviceQuery = normalizedPrompt
                    ),
                    responseText = ack
                )
            }

            // 2. Thermostat / AC / Climate Commands
            val mentionsThermostat = (lower.contains("thermostat") || lower.contains("air conditioner") ||
                Regex("(?i).*\\bac\\b.*").matches(lower) ||
                lower.contains("hvac") || lower.contains("heater") ||
                lower.contains("थर्मोस्टेट") || lower.contains("एसी") ||
                lower.contains("থার্মোস্ট্যাট") || lower.contains("এসি") ||
                ((lower.contains("temperature") || lower.contains("temp") || lower.contains("तापमान") || lower.contains("তাপমাত্রা")) &&
                    !lower.contains("weather") && !lower.contains("मौसम") && !lower.contains("আবহাওয়া")))

            if (mentionsThermostat) {
                val tempMatch = Regex("(\\d{1,2}(?:\\.\\d)?)\\s*(?:°|c|celsius|deg|degree|degrees|डिग्री|ডিগ্রি)?").find(lower)
                val parsedTemp = tempMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.takeIf { it in 10.0..38.0 }

                val parsedMode = when {
                    lower.contains("cool") || lower.contains("कूल") || lower.contains("কুল") -> ThermostatMode.COOL
                    lower.contains("heat") || lower.contains("हीट") || lower.contains("হিট") -> ThermostatMode.HEAT
                    lower.contains("auto") || lower.contains("ऑटो") || lower.contains("অটো") -> ThermostatMode.AUTO
                    lower.contains("turn off") || lower.contains("switch off") || lower.contains("बंद") || lower.contains("বন্ধ") ||
                        Regex("(?i).*\\boff\\b.*").matches(lower) -> ThermostatMode.OFF
                    else -> null
                }

                val op = when {
                    parsedTemp != null -> SmartHomeVoiceOperation.SET_TEMPERATURE
                    parsedMode != null -> SmartHomeVoiceOperation.SET_THERMOSTAT_MODE
                    lower.contains("turn on") || lower.contains("चालू") || lower.contains("চালু") -> SmartHomeVoiceOperation.TURN_ON
                    else -> SmartHomeVoiceOperation.STATUS
                }
                val ack = when (lang) {
                    "hi" -> "थर्मोस्टेट नियंत्रण भेजा जा रहा है..."
                    "bn" -> "থার্মোস্ট্যাট কমান্ড পাঠানো হচ্ছে..."
                    else -> "Dispatching thermostat control..."
                }
                return JarvisAction.SmartHomeCommand(
                    intent = SmartHomeVoiceIntent(
                        operation = op,
                        deviceTypeHint = SmartDeviceType.THERMOSTAT,
                        deviceQuery = normalizedPrompt,
                        targetTempC = parsedTemp,
                        thermostatMode = parsedMode
                    ),
                    responseText = ack
                )
            }

            // 3. Smart Light Commands
            val mentionsLight = Regex("(?i).*\\b(light|lights|lamp|lamps|bulb|bulbs|led)\\b.*").matches(lower) ||
                lower.contains("लाइट") || lower.contains("बत्ती") || lower.contains("बल्ब") ||
                lower.contains("লাইট") || lower.contains("ল্যাম্প") || lower.contains("বাল্ব") || lower.contains("আলো")

            if (mentionsLight) {
                val pctMatch = Regex("(\\d{1,3})\\s*(?:%|percent|pct|प्रतिशत|শতাংশ)?").find(lower)
                val parsedPct = pctMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..100 }
                val isDim = lower.contains("dim") || lower.contains("brightness") || lower.contains("कम कर") || lower.contains("কমাও") ||
                    lower.contains("बाढ़ा") || lower.contains("বাইটনেস") || lower.contains("উজ্জ্বলতা")
                val isTurnOff = lower.contains("turn off") || lower.contains("switch off") || lower.contains("shut off") ||
                    lower.contains("lights off") || lower.contains("light off") ||
                    lower.contains("बंद") || lower.contains("ऑफ") || lower.contains("বন্ধ") || lower.contains("অফ")
                val isTurnOn = lower.contains("turn on") || lower.contains("switch on") || lower.contains("lights on") ||
                    lower.contains("light on") || lower.contains("चालू") || lower.contains("ऑन") || lower.contains("जला") ||
                    lower.contains("চালু") || lower.contains("অন") || lower.contains("জ্বালা")

                val op = when {
                    parsedPct != null && (isDim || !isTurnOff) -> SmartHomeVoiceOperation.SET_BRIGHTNESS
                    isTurnOff -> SmartHomeVoiceOperation.TURN_OFF
                    isTurnOn -> SmartHomeVoiceOperation.TURN_ON
                    isDim -> SmartHomeVoiceOperation.SET_BRIGHTNESS
                    else -> SmartHomeVoiceOperation.STATUS
                }
                val ack = when (lang) {
                    "hi" -> "स्मार्ट लाइट कमांड निष्पादित किया जा रहा है..."
                    "bn" -> "স্মার্ট লাইট কমান্ড কার্যকর করা হচ্ছে..."
                    else -> "Dispatching smart lighting command..."
                }
                return JarvisAction.SmartHomeCommand(
                    intent = SmartHomeVoiceIntent(
                        operation = op,
                        deviceTypeHint = SmartDeviceType.LIGHT,
                        deviceQuery = normalizedPrompt,
                        brightnessPercent = parsedPct ?: if (isDim) 40 else null
                    ),
                    responseText = ack
                )
            }

            return null
        }
    }
}
