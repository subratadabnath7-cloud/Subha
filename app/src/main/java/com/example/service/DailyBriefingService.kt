package com.example.service

import android.content.Context
import android.util.Log
import com.example.data.model.FirestoreDailyGoal
import com.example.data.model.FirestoreReminder
import com.example.ui.components.WeatherBriefingSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "DailyBriefingService"
private const val PREFS_NAME = "jarvis_daily_briefing_cache"
private const val KEY_WEATHER_TEMP = "weather_temp_c"
private const val KEY_WEATHER_CONDITION = "weather_condition"
private const val KEY_WEATHER_HUMIDITY = "weather_humidity"
private const val KEY_WEATHER_WIND = "weather_wind"
private const val KEY_WEATHER_LOCATION = "weather_location"
private const val KEY_WEATHER_UPDATED_AT = "weather_updated_at"
private const val KEY_CACHED_NEWS_JSON = "cached_news_headlines_json"

data class NewsHeadlineItem(
    val title: String,
    val source: String = "Top Stories",
    val category: String = "World",
    val summary: String = "",
    val publishedLabel: String = "Today",
    val isCached: Boolean = false
)

data class GeminiMorningBriefing(
    val greeting: String,
    val executiveSummary: String,
    val scheduleSummary: String,
    val weatherSummary: String,
    val newsSummary: String,
    val priorityAction: String,
    val headlines: List<NewsHeadlineItem>,
    val language: String = "en",
    val generatedAtMillis: Long = System.currentTimeMillis(),
    val modelName: String = "gemini-3.8-flash"
)

sealed interface GeminiBriefingUiState {
    data object Idle : GeminiBriefingUiState
    data object Loading : GeminiBriefingUiState
    data class Success(val briefing: GeminiMorningBriefing) : GeminiBriefingUiState
    data class Error(val message: String) : GeminiBriefingUiState
}

/**
 * Generates an executive Morning Daily Briefing combining the user's schedule
 * (device calendar events, daily goals, and reminders), live/cached weather,
 * and top news headlines using Firebase AI Logic (Gemini API).
 */
class DailyBriefingService(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
    private val customAiJsonProvider: (suspend (String) -> String?)? = null,
    private val customWeatherProvider: (suspend () -> WeatherBriefingSnapshot?)? = null,
    private val customNewsProvider: (suspend () -> List<NewsHeadlineItem>?)? = null,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _weatherSnapshot = MutableStateFlow(loadCachedWeather())
    val weatherSnapshot: StateFlow<WeatherBriefingSnapshot> = _weatherSnapshot.asStateFlow()

    private val _newsHeadlines = MutableStateFlow<List<NewsHeadlineItem>>(loadCachedHeadlines())
    val newsHeadlines: StateFlow<List<NewsHeadlineItem>> = _newsHeadlines.asStateFlow()

    private val _briefingState = MutableStateFlow<GeminiBriefingUiState>(GeminiBriefingUiState.Idle)
    val briefingState: StateFlow<GeminiBriefingUiState> = _briefingState.asStateFlow()

    private val briefingSchema = Schema.obj(
        properties = mapOf(
            "greeting" to Schema.string(description = "Warm morning greeting tailored to Subrata Sir"),
            "executiveSummary" to Schema.string(description = "2-3 sentence cohesive morning summary uniting schedule, weather, and top news"),
            "scheduleSummary" to Schema.string(description = "Concise overview of upcoming calendar events, goals, and reminders"),
            "weatherSummary" to Schema.string(description = "Current weather interpretation and clothing/travel guidance"),
            "newsSummary" to Schema.string(description = "Concise synthesis of today's top news headlines"),
            "priorityAction" to Schema.string(description = "Single highest-impact priority action for this morning"),
            "headlines" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Headline title"),
                        "source" to Schema.string(description = "News source"),
                        "category" to Schema.string(description = "Topic category e.g. Tech, Markets, World"),
                        "summary" to Schema.string(description = "One-line takeaway")
                    )
                ),
                description = "Top 3-5 summarized news headlines"
            )
        )
    )

    private val aiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = briefingSchema
            }
        )
    }

    suspend fun refreshWeather(
        latitude: Double = 24.3667,
        longitude: Double = 92.1667,
        locationName: String = "Dharmanagar, North Tripura"
    ): WeatherBriefingSnapshot = withContext(Dispatchers.IO) {
        val fetched = try {
            if (customWeatherProvider != null) {
                customWeatherProvider.invoke()
            } else {
                fetchLiveOpenMeteoWeather(latitude, longitude, locationName)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Weather refresh failed, using cached snapshot: ${e.message}")
            null
        }

        val resolved = if (fetched != null) {
            cacheWeatherSnapshot(fetched)
            fetched
        } else {
            loadCachedWeather().copy(isOnline = false)
        }
        _weatherSnapshot.value = resolved
        resolved
    }

    suspend fun fetchTopHeadlines(): List<NewsHeadlineItem> = withContext(Dispatchers.IO) {
        val fetched = try {
            if (customNewsProvider != null) {
                customNewsProvider.invoke()
            } else {
                fetchGoogleNewsRssHeadlines()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Live news fetch failed, checking cache: ${e.message}")
            null
        }

        val resolved = if (!fetched.isNullOrEmpty()) {
            cacheHeadlines(fetched)
            fetched
        } else {
            loadCachedHeadlines().map { it.copy(isCached = true) }
        }
        _newsHeadlines.value = resolved
        resolved
    }

    /**
     * Generates a structured Morning Summary combining schedule, weather, and top news headlines
     * using Firebase AI Logic (Gemini API). Surfaces errors transparently via [GeminiBriefingUiState.Error].
     */
    suspend fun generateMorningBriefing(
        language: String = "en",
        calendarEvents: List<CalendarEventSnapshot> = emptyList(),
        goals: List<FirestoreDailyGoal> = emptyList(),
        reminders: List<FirestoreReminder> = emptyList(),
        refreshFeeds: Boolean = true
    ): GeminiBriefingUiState {
        _briefingState.value = GeminiBriefingUiState.Loading
        return try {
            val weather = if (refreshFeeds) refreshWeather() else _weatherSnapshot.value
            val headlines = if (refreshFeeds) fetchTopHeadlines() else _newsHeadlines.value

            val prompt = buildMorningBriefingPrompt(
                language = language,
                weather = weather,
                calendarEvents = calendarEvents,
                goals = goals,
                reminders = reminders,
                headlines = headlines,
                nowMillis = timeProvider()
            )

            val rawJson = if (customAiJsonProvider != null) {
                withTimeout(60_000L) {
                    customAiJsonProvider.invoke(prompt)
                } ?: throw IllegalStateException("Gemini returned an empty briefing response.")
            } else {
                val response = withTimeout(60_000L) {
                    aiModel.generateContent(prompt)
                }
                response.text ?: throw IllegalStateException("Gemini returned an empty briefing response.")
            }

            val parsed = parseMorningBriefingJson(
                jsonText = rawJson,
                fallbackHeadlines = headlines,
                language = language
            )
            val success = GeminiBriefingUiState.Success(parsed)
            _briefingState.value = success
            success
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Morning briefing Gemini generation timed out", e)
            val error = GeminiBriefingUiState.Error(
                "Morning briefing generation timed out after 60 seconds. Please retry."
            )
            _briefingState.value = error
            error
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate Gemini morning briefing", e)
            val error = GeminiBriefingUiState.Error(
                e.localizedMessage ?: "Unable to generate morning briefing with Gemini."
            )
            _briefingState.value = error
            error
        }
    }

    fun buildMorningBriefingPrompt(
        language: String,
        weather: WeatherBriefingSnapshot,
        calendarEvents: List<CalendarEventSnapshot>,
        goals: List<FirestoreDailyGoal>,
        reminders: List<FirestoreReminder>,
        headlines: List<NewsHeadlineItem>,
        nowMillis: Long = timeProvider()
    ): String {
        val timeFmt = SimpleDateFormat("EEE, MMM d yyyy • h:mm a", Locale.US)
        val slotFmt = SimpleDateFormat("h:mm a", Locale.US)

        val eventsText = if (calendarEvents.isNotEmpty()) {
            calendarEvents.take(6).joinToString("\n") { ev ->
                val locPart = if (ev.location.isNotBlank()) " @ ${ev.location}" else ""
                "- ${slotFmt.format(Date(ev.startMillis))}: ${ev.title}$locPart"
            }
        } else {
            "- No calendar meetings scheduled in the next 24 hours."
        }

        val goalsText = if (goals.isNotEmpty()) {
            goals.take(6).joinToString("\n") { g ->
                "- [${if (g.isCompleted) "DONE" else g.priority.uppercase()}] ${g.title}"
            }
        } else {
            "- No daily goals logged yet."
        }

        val pendingReminders = reminders.filter { !it.isCompleted }.sortedBy { it.dueAtMillis }
        val remindersText = if (pendingReminders.isNotEmpty()) {
            pendingReminders.take(6).joinToString("\n") { r ->
                "- ${slotFmt.format(Date(r.dueAtMillis))}: ${r.title} (${r.priority})"
            }
        } else {
            "- No pending reminders."
        }

        val headlinesText = if (headlines.isNotEmpty()) {
            headlines.take(5).joinToString("\n") { h ->
                "- [${h.source}] ${h.title}${if (h.summary.isNotBlank()) " — ${h.summary}" else ""}"
            }
        } else {
            "- No live RSS headlines reachable right now (device may be offline). Note offline news status honestly without inventing breaking news."
        }

        val languageInstruction = when (language) {
            "hi" -> "Write every text field in polished, natural Hindi (हिंदी) in JARVIS's respectful persona addressing Subrata Sir."
            "bn" -> "Write every text field in polished, natural Bengali (বাংলা) in JARVIS's respectful persona addressing Subrata Sir."
            else -> "Write every text field in crisp, futuristic British-AI English addressing Subrata Sir."
        }

        return """
            You are JARVIS generating the Morning Daily Briefing for Subrata Nath.
            Current Date & Time: ${timeFmt.format(Date(nowMillis))}
            Location: ${weather.location}

            LIVE WEATHER TELEMETRY (${if (weather.isOnline) "LIVE" else "CACHED"}):
            - Temperature: ${weather.temperatureC}°C
            - Condition: ${weather.condition}
            - Humidity: ${weather.humidityPercent}%
            - Wind: ${weather.windSummary}

            USER SCHEDULE (CALENDAR EVENTS):
            $eventsText

            DAILY GOALS:
            $goalsText

            UPCOMING REMINDERS:
            $remindersText

            TOP NEWS HEADLINES FEED:
            $headlinesText

            $languageInstruction
            Return valid JSON strictly matching the configured responseSchema.
        """.trimIndent()
    }

    private fun parseMorningBriefingJson(
        jsonText: String,
        fallbackHeadlines: List<NewsHeadlineItem>,
        language: String
    ): GeminiMorningBriefing {
        val root = JSONObject(jsonText)
        val greeting = root.optString("greeting").ifBlank { "Good morning, Sir." }
        val executiveSummary = root.optString("executiveSummary")
            .ifBlank { root.optString("scheduleSummary") }
            .ifBlank { throw IllegalStateException("Gemini briefing JSON omitted executiveSummary.") }
        val scheduleSummary = root.optString("scheduleSummary").ifBlank { "Schedule telemetry synced." }
        val weatherSummary = root.optString("weatherSummary").ifBlank {
            "${_weatherSnapshot.value.temperatureC}°C, ${_weatherSnapshot.value.condition}"
        }
        val newsSummary = root.optString("newsSummary").ifBlank { "Top headlines summarized." }
        val priorityAction = root.optString("priorityAction").ifBlank { "Review top morning objectives." }

        val parsedHeadlines = mutableListOf<NewsHeadlineItem>()
        val headlinesArray = root.optJSONArray("headlines")
        if (headlinesArray != null) {
            for (i in 0 until headlinesArray.length()) {
                val obj = headlinesArray.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                if (title.isNotBlank()) {
                    parsedHeadlines.add(
                        NewsHeadlineItem(
                            title = title,
                            source = obj.optString("source").ifBlank { "Top News" },
                            category = obj.optString("category").ifBlank { "Briefing" },
                            summary = obj.optString("summary").trim()
                        )
                    )
                }
            }
        }

        return GeminiMorningBriefing(
            greeting = greeting,
            executiveSummary = executiveSummary,
            scheduleSummary = scheduleSummary,
            weatherSummary = weatherSummary,
            newsSummary = newsSummary,
            priorityAction = priorityAction,
            headlines = if (parsedHeadlines.isNotEmpty()) parsedHeadlines else fallbackHeadlines,
            language = language,
            generatedAtMillis = timeProvider(),
            modelName = "gemini-3.8-flash"
        )
    }

    private fun fetchLiveOpenMeteoWeather(
        latitude: Double,
        longitude: Double,
        locationName: String
    ): WeatherBriefingSnapshot? {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "JarvisAI-Briefing/1.0 (Android)")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null
            val json = JSONObject(body)
            val current = json.optJSONObject("current") ?: return null
            val tempC = Math.round(current.optDouble("temperature_2m", 26.0)).toInt()
            val humidity = current.optInt("relative_humidity_2m", 64)
            val windKmh = Math.round(current.optDouble("wind_speed_10m", 8.0)).toInt()
            val wmoCode = current.optInt("weather_code", 2)
            return WeatherBriefingSnapshot(
                temperatureC = tempC,
                condition = mapWmoWeatherCode(wmoCode),
                location = locationName,
                humidityPercent = humidity,
                windSummary = "$windKmh km/h",
                isOnline = true
            )
        }
    }

    private fun fetchGoogleNewsRssHeadlines(): List<NewsHeadlineItem> {
        val rssUrl = "https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en"
        val request = Request.Builder()
            .url(rssUrl)
            .header("User-Agent", "JarvisAI-Briefing/1.0 (Android)")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val xml = response.body?.string().orEmpty()
            if (xml.isBlank()) return emptyList()
            return parseRssHeadlines(xml)
        }
    }

    internal fun parseRssHeadlines(xml: String, maxItems: Int = 5): List<NewsHeadlineItem> {
        val items = mutableListOf<NewsHeadlineItem>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var insideItem = false
        var currentTitle = ""
        var currentSource = ""
        var currentPubDate = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && items.size < maxItems) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty().lowercase()
                    if (currentTag == "item") {
                        insideItem = true
                        currentTitle = ""
                        currentSource = ""
                        currentPubDate = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideItem) {
                        val text = parser.text.orEmpty().trim()
                        when (currentTag) {
                            "title" -> if (text.isNotBlank()) currentTitle = text
                            "source" -> if (text.isNotBlank()) currentSource = text
                            "pubdate" -> if (text.isNotBlank()) currentPubDate = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endTag = parser.name.orEmpty().lowercase()
                    if (endTag == "item" && insideItem) {
                        if (currentTitle.isNotBlank()) {
                            val cleanTitle = currentTitle.substringBeforeLast(" - ").trim().ifBlank { currentTitle }
                            val inferredSource = currentSource.ifBlank {
                                currentTitle.substringAfterLast(" - ", "News Wire").trim()
                            }
                            items.add(
                                NewsHeadlineItem(
                                    title = cleanTitle,
                                    source = inferredSource,
                                    category = "Headlines",
                                    publishedLabel = currentPubDate.take(16).ifBlank { "Today" },
                                    isCached = false
                                )
                            )
                        }
                        insideItem = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun cacheWeatherSnapshot(snapshot: WeatherBriefingSnapshot) {
        prefs.edit()
            .putInt(KEY_WEATHER_TEMP, snapshot.temperatureC)
            .putString(KEY_WEATHER_CONDITION, snapshot.condition)
            .putInt(KEY_WEATHER_HUMIDITY, snapshot.humidityPercent)
            .putString(KEY_WEATHER_WIND, snapshot.windSummary)
            .putString(KEY_WEATHER_LOCATION, snapshot.location)
            .putLong(KEY_WEATHER_UPDATED_AT, timeProvider())
            .apply()
    }

    private fun loadCachedWeather(): WeatherBriefingSnapshot {
        val temp = prefs.getInt(KEY_WEATHER_TEMP, 26)
        val condition = prefs.getString(KEY_WEATHER_CONDITION, "Partly Cloudy") ?: "Partly Cloudy"
        val humidity = prefs.getInt(KEY_WEATHER_HUMIDITY, 64)
        val wind = prefs.getString(KEY_WEATHER_WIND, "8 km/h NW") ?: "8 km/h NW"
        val location = prefs.getString(KEY_WEATHER_LOCATION, "Dharmanagar, North Tripura")
            ?: "Dharmanagar, North Tripura"
        val updated = prefs.getLong(KEY_WEATHER_UPDATED_AT, 0L)
        return WeatherBriefingSnapshot(
            temperatureC = temp,
            condition = condition,
            location = location,
            humidityPercent = humidity,
            windSummary = wind,
            isOnline = updated > 0L
        )
    }

    private fun cacheHeadlines(items: List<NewsHeadlineItem>) {
        val arr = JSONArray()
        items.take(5).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("title", item.title)
                    put("source", item.source)
                    put("category", item.category)
                    put("summary", item.summary)
                    put("publishedLabel", item.publishedLabel)
                }
            )
        }
        prefs.edit().putString(KEY_CACHED_NEWS_JSON, arr.toString()).apply()
    }

    private fun loadCachedHeadlines(): List<NewsHeadlineItem> {
        val raw = prefs.getString(KEY_CACHED_NEWS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val title = obj.optString("title").trim()
                if (title.isBlank()) return@mapNotNull null
                NewsHeadlineItem(
                    title = title,
                    source = obj.optString("source", "Top Stories"),
                    category = obj.optString("category", "Headlines"),
                    summary = obj.optString("summary", ""),
                    publishedLabel = obj.optString("publishedLabel", "Cached"),
                    isCached = true
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun mapWmoWeatherCode(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light Drizzle"
        61, 63, 65 -> "Rain Showers"
        71, 73, 75 -> "Snowfall"
        80, 81, 82 -> "Heavy Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Partly Cloudy"
    }
}
