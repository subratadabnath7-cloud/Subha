package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.StockPriceAlertEntity
import com.example.data.model.FirestoreDailyGoal
import com.example.data.model.FirestoreReminder
import com.example.data.model.StockQuote
import com.example.service.GeminiBriefingUiState
import com.example.service.GeminiMorningBriefing
import com.example.service.NewsHeadlineItem
import com.example.service.StockPriceAlertEvent
import com.example.service.ThresholdDirection
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class WeatherBriefingSnapshot(
    val temperatureC: Int = 26,
    val condition: String = "Partly Cloudy",
    val location: String = "Dharmanagar, North Tripura",
    val humidityPercent: Int = 64,
    val windSummary: String = "8 km/h NW",
    val isOnline: Boolean = true
)

fun buildDailyBriefingSpeechText(
    language: String,
    weather: WeatherBriefingSnapshot,
    goals: List<FirestoreDailyGoal>,
    reminders: List<FirestoreReminder>,
    stockAlerts: List<StockPriceAlertEntity>,
    activeHudAlerts: List<StockPriceAlertEvent>,
    selectedStock: StockQuote? = null,
    geminiBriefing: GeminiMorningBriefing? = null,
    headlines: List<NewsHeadlineItem> = emptyList()
): String {
    if (geminiBriefing != null && geminiBriefing.executiveSummary.isNotBlank()) {
        return "${geminiBriefing.greeting} ${geminiBriefing.executiveSummary} ${geminiBriefing.priorityAction}".trim()
    }

    val completedGoals = goals.count { it.isCompleted }
    val totalGoals = goals.size
    val pendingReminders = reminders.count { !it.isCompleted }
    val triggeredCount = maxOf(activeHudAlerts.size, stockAlerts.count { it.hasTriggered })
    val armedCount = stockAlerts.count { it.isEnabled && !it.hasTriggered }

    val topStockNote = when {
        activeHudAlerts.isNotEmpty() -> {
            val first = activeHudAlerts.first()
            "${first.symbol} crossed ${first.thresholdPrice}"
        }
        selectedStock != null -> "${selectedStock.symbol} at ${selectedStock.formattedPrice}"
        else -> "markets steady"
    }
    val topHeadlineNote = headlines.firstOrNull()?.title?.let { " Top headline: $it." }.orEmpty()

    return when (language) {
        "hi" -> "दैनिक ब्रीफिंग: मौसम ${weather.temperatureC} डिग्री सेल्सियस, ${weather.condition}। " +
            "कार्य सारांश: $totalGoals में से $completedGoals लक्ष्य पूरे और $pendingReminders रिमाइंडर शेष हैं। " +
            "स्टॉक अलर्ट: $triggeredCount ट्रिगर, $armedCount सक्रिय ($topStockNote)।" + topHeadlineNote
        "bn" -> "দৈনিক ব্রিফিং: আবহাওয়া ${weather.temperatureC} ডিগ্রি সেলসিয়াস, ${weather.condition}। " +
            "কাজের সারসংক্ষেপ: $totalGoals-টির মধ্যে $completedGoals-টি লক্ষ্য সম্পন্ন এবং $pendingReminders-টি রিমাইন্ডার বাকি। " +
            "স্টক অ্যালার্ট: $triggeredCount-টি ট্রিগার হয়েছে, $armedCount-টি সক্রিয় ($topStockNote)।" + topHeadlineNote
        else -> "Daily briefing, sir: Weather is ${weather.temperatureC}°C and ${weather.condition} in ${weather.location}. " +
            "Tasks: $completedGoals of $totalGoals daily goals completed with $pendingReminders pending reminders. " +
            "Stock alerts: $triggeredCount triggered today and $armedCount armed ($topStockNote)." + topHeadlineNote
    }
}

/**
 * Executive Daily Briefing HUD summary card combining Schedule, Weather, Top News Headlines,
 * Task Overview, and Stock Alerts with Gemini API morning summary generation and one-tap TTS readout.
 */
@Composable
fun DailyBriefingCard(
    weather: WeatherBriefingSnapshot,
    goals: List<FirestoreDailyGoal>,
    reminders: List<FirestoreReminder>,
    stockAlerts: List<StockPriceAlertEntity>,
    activeHudAlerts: List<StockPriceAlertEvent>,
    selectedStock: StockQuote? = null,
    currentTimeMillis: Long = System.currentTimeMillis(),
    onSpeakBriefing: () -> Unit = {},
    onRefreshBriefing: () -> Unit = {},
    calendarEventCount: Int = 0,
    newsHeadlines: List<NewsHeadlineItem> = emptyList(),
    aiBriefingState: GeminiBriefingUiState = GeminiBriefingUiState.Idle,
    onGenerateAiBriefing: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val triggeredCount = maxOf(activeHudAlerts.size, stockAlerts.count { it.hasTriggered })
    val armedCount = stockAlerts.count { it.isEnabled && !it.hasTriggered }
    val pendingReminders = reminders.filter { !it.isCompleted }.sortedBy { it.dueAtMillis }
    val completedGoals = goals.count { it.isCompleted }
    val totalGoals = goals.size
    val goalProgress = if (totalGoals > 0) completedGoals.toFloat() / totalGoals.toFloat() else 0f

    val hasUrgentAlerts = triggeredCount > 0
    val pulse = rememberHudPulseState(
        isActive = armedCount > 0 || pendingReminders.isNotEmpty(),
        isUrgent = hasUrgentAlerts,
        label = "DailyBriefingPulse"
    )
    val accent = if (hasUrgentAlerts) JarvisAmber else palette.accentColor

    val calendar = Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
    val hourOfDay = calendar.get(Calendar.HOUR_OF_DAY)
    val briefingHeading = when {
        hourOfDay < 12 -> "MORNING BRIEFING"
        hourOfDay < 17 -> "AFTERNOON BRIEFING"
        else -> "EVENING BRIEFING"
    }
    val dateLabel = SimpleDateFormat("EEE, MMM d", Locale.US).format(Date(currentTimeMillis))

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = accent,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 16.dp,
                breathingScale = 1f
            )
            .testTag("daily_briefing_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(1.2.dp, accent.copy(alpha = pulse.borderAlpha))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.12f),
                            Color.Transparent,
                            palette.secondaryColor.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            // Top Header: Time-aware Briefing Title + Date Badge + Speak & Sync Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .hudDotPulse(pulse)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.Summarize,
                        contentDescription = null,
                        tint = palette.accentLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = briefingHeading,
                            color = palette.accentLight,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "$dateLabel • DAILY SUMMARY",
                            color = JarvisTextSecondary,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSpeakBriefing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("daily_briefing_speak_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Speak Daily Briefing",
                            tint = palette.accentLight,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onRefreshBriefing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("daily_briefing_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Daily Briefing",
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 1. Weather Summary Row
            BriefingPillarRow(
                modifier = Modifier.testTag("briefing_weather_section"),
                icon = Icons.Default.WbSunny,
                iconTint = JarvisAmber,
                categoryLabel = "WEATHER",
                headline = "${weather.temperatureC}°C • ${weather.condition}",
                subline = "${weather.location} • Humidity ${weather.humidityPercent}% • ${weather.windSummary}",
                badgeText = if (weather.isOnline) "LIVE" else "CACHED",
                badgeColor = if (weather.isOnline) JarvisGreen else JarvisAmber
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 2. Task Overview Row (Goals + Upcoming Reminders)
            val taskHeadline = if (totalGoals == 0 && pendingReminders.isEmpty()) {
                "All clear • No active tasks"
            } else {
                "Goals: $completedGoals/$totalGoals Done • ${pendingReminders.size} Pending"
            }
            val taskSubline = when {
                pendingReminders.isNotEmpty() -> {
                    val nextRem = pendingReminders.first()
                    val timeStr = SimpleDateFormat("h:mm a", Locale.US).format(Date(nextRem.dueAtMillis))
                    "Next: ${nextRem.title} ($timeStr)"
                }
                totalGoals > 0 -> {
                    val nextGoal = goals.firstOrNull { !it.isCompleted }
                    if (nextGoal != null) "Focus goal: ${nextGoal.title}" else "All daily goals completed"
                }
                else -> "Add daily goals or reminders below"
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceVariantTint.copy(alpha = 0.8f))
                    .border(1.dp, palette.borderTint, RoundedCornerShape(10.dp))
                    .padding(10.dp)
                    .testTag("briefing_tasks_section")
            ) {
                BriefingRowContent(
                    icon = Icons.Default.CheckCircle,
                    iconTint = if (totalGoals > 0 && completedGoals == totalGoals) JarvisGreen else palette.accentColor,
                    categoryLabel = "TASKS",
                    headline = taskHeadline,
                    subline = taskSubline,
                    badgeText = if (pendingReminders.isNotEmpty()) "${pendingReminders.size} DUE" else "SYNCED",
                    badgeColor = if (pendingReminders.isNotEmpty()) JarvisAmber else JarvisGreen
                )
                if (totalGoals > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { goalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = if (completedGoals == totalGoals) JarvisGreen else palette.accentColor,
                        trackColor = palette.borderTint
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. Stock Alerts for the Day Row
            val firstTriggered = activeHudAlerts.firstOrNull()
            val firstArmed = stockAlerts.firstOrNull { it.isEnabled && !it.hasTriggered }
            val stockHeadline = when {
                triggeredCount > 0 -> "$triggeredCount Triggered • $armedCount Armed"
                armedCount > 0 -> "$armedCount Stock Alerts Armed"
                selectedStock != null -> "${selectedStock.symbol}: ${selectedStock.formattedPrice} (${selectedStock.formattedChange})"
                else -> "No Stock Alerts Configured"
            }
            val stockSubline = when {
                firstTriggered != null -> {
                    "Alert: ${firstTriggered.symbol} ${firstTriggered.direction.symbolText} ${formatBriefingPrice(firstTriggered.thresholdPrice)}"
                }
                firstArmed != null -> {
                    val dir = ThresholdDirection.fromRaw(firstArmed.direction)
                    "Watching ${firstArmed.symbol} ${dir.symbolText} ${formatBriefingPrice(firstArmed.thresholdPrice)}"
                }
                stockAlerts.any { it.hasTriggered } -> {
                    val triggeredEntity = stockAlerts.first { it.hasTriggered }
                    val dir = ThresholdDirection.fromRaw(triggeredEntity.direction)
                    "Crossed today: ${triggeredEntity.symbol} ${dir.symbolText} ${formatBriefingPrice(triggeredEntity.thresholdPrice)}"
                }
                else -> "Arm a price threshold below for instant alerts"
            }
            val alertBadgeText = when {
                triggeredCount > 0 -> "ALERT ($triggeredCount)"
                armedCount > 0 -> "ARMED ($armedCount)"
                selectedStock != null -> if (selectedStock.isBullish) "BULL" else "BEAR"
                else -> "IDLE"
            }
            val alertBadgeColor = when {
                triggeredCount > 0 -> JarvisAmber
                armedCount > 0 -> JarvisGreen
                selectedStock != null -> if (selectedStock.isBullish) JarvisGreen else JarvisRed
                else -> JarvisTextSecondary
            }

            BriefingPillarRow(
                modifier = Modifier.testTag("briefing_stock_alerts_section"),
                icon = Icons.Default.NotificationsActive,
                iconTint = if (triggeredCount > 0) JarvisAmber else palette.accentLight,
                categoryLabel = "STOCK ALERTS",
                headline = stockHeadline,
                subline = stockSubline,
                badgeText = alertBadgeText,
                badgeColor = alertBadgeColor
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 4. Top News Headlines Row
            val firstHeadline = newsHeadlines.firstOrNull()
            val newsHeadlineText = firstHeadline?.title ?: "Tap Generate for Gemini Morning Briefing"
            val newsSublineText = when {
                newsHeadlines.size > 1 -> "${firstHeadline?.source ?: "Wire"} • +${newsHeadlines.size - 1} more top headlines • Calendar events: $calendarEventCount"
                firstHeadline != null -> "${firstHeadline.source} • Calendar events: $calendarEventCount"
                else -> "Synthesizes schedule ($calendarEventCount events), weather & top news"
            }
            val newsBadgeText = when {
                newsHeadlines.any { it.isCached } -> "CACHED"
                newsHeadlines.isNotEmpty() -> "${newsHeadlines.size} NEWS"
                else -> "READY"
            }
            BriefingPillarRow(
                modifier = Modifier.testTag("briefing_news_section"),
                icon = Icons.Default.Newspaper,
                iconTint = palette.accentLight,
                categoryLabel = "TOP NEWS HEADLINES",
                headline = newsHeadlineText,
                subline = newsSublineText,
                badgeText = newsBadgeText,
                badgeColor = if (newsHeadlines.isNotEmpty()) JarvisGreen else palette.accentColor
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 5. Gemini API Morning Summary Generator & Output Panel
            GeminiMorningBriefingPanel(
                state = aiBriefingState,
                accentColor = accent,
                onGenerateClick = onGenerateAiBriefing
            )
        }
    }
}

@Composable
private fun GeminiMorningBriefingPanel(
    state: GeminiBriefingUiState,
    accentColor: Color,
    onGenerateClick: () -> Unit
) {
    val palette = LocalHudPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.backgroundTint.copy(alpha = 0.72f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("daily_briefing_ai_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Gemini Morning Summary",
                    tint = palette.accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "GEMINI MORNING SUMMARY",
                    color = palette.accentLight,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp
                )
            }

            Button(
                onClick = onGenerateClick,
                enabled = state !is GeminiBriefingUiState.Loading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentColor,
                    contentColor = Color(0xFF040812)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("daily_briefing_generate_ai_button")
            ) {
                Text(
                    text = if (state is GeminiBriefingUiState.Success) "REGENERATE" else "GENERATE",
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        when (state) {
            is GeminiBriefingUiState.Idle -> {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap GENERATE to synthesize today's schedule, live weather, and top news headlines with Gemini.",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp
                )
            }
            is GeminiBriefingUiState.Loading -> {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("daily_briefing_ai_loading")
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.accentColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Synthesizing schedule, weather & top news via Gemini 3.8 Flash...",
                        color = palette.accentLight,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            is GeminiBriefingUiState.Success -> {
                val b = state.briefing
                Spacer(modifier = Modifier.height(8.dp))
                Column(modifier = Modifier.testTag("daily_briefing_ai_summary_panel")) {
                    Text(
                        text = b.greeting,
                        color = palette.accentLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = b.executiveSummary,
                        color = JarvisTextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "SCHEDULE: ${b.scheduleSummary}",
                        color = JarvisTextSecondary,
                        fontSize = 10.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "WEATHER: ${b.weatherSummary}",
                        color = JarvisTextSecondary,
                        fontSize = 10.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "HEADLINES: ${b.newsSummary}",
                        color = JarvisTextSecondary,
                        fontSize = 10.sp
                    )
                    if (b.headlines.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        b.headlines.take(3).forEach { headline ->
                            Text(
                                text = "• [${headline.source}] ${headline.title}",
                                color = JarvisTextPrimary,
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentColor.copy(alpha = 0.14f))
                            .border(1.dp, palette.accentColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "PRIORITY: ${b.priorityAction}",
                            color = palette.accentLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            is GeminiBriefingUiState.Error -> {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(JarvisRed.copy(alpha = 0.14f))
                        .border(1.dp, JarvisRed.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                        .testTag("daily_briefing_ai_error")
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Briefing Error",
                        tint = JarvisRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = state.message,
                        color = JarvisTextPrimary,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Compact 1-row Daily Briefing summary strip tailored for the translucent HUD visor overlay.
 */
@Composable
fun DailyBriefingOverlayStrip(
    weather: WeatherBriefingSnapshot,
    goals: List<FirestoreDailyGoal>,
    reminders: List<FirestoreReminder>,
    stockAlerts: List<StockPriceAlertEntity>,
    activeHudAlerts: List<StockPriceAlertEvent>,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val completedGoals = goals.count { it.isCompleted }
    val pendingReminders = reminders.count { !it.isCompleted }
    val triggeredAlerts = maxOf(activeHudAlerts.size, stockAlerts.count { it.hasTriggered })
    val armedAlerts = stockAlerts.count { it.isEnabled && !it.hasTriggered }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceTint.copy(alpha = 0.72f))
            .border(
                1.dp,
                (if (triggeredAlerts > 0) JarvisAmber else palette.accentColor).copy(alpha = 0.45f),
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("hud_overlay_daily_briefing_strip"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.WbSunny,
                contentDescription = "Weather Briefing",
                tint = JarvisAmber,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "${weather.temperatureC}°C",
                color = JarvisTextPrimary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Tasks Briefing",
                tint = palette.accentLight,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "G $completedGoals/${goals.size} • R $pendingReminders",
                color = JarvisTextPrimary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = "Stock Alerts Briefing",
                tint = if (triggeredAlerts > 0) JarvisAmber else JarvisGreen,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (triggeredAlerts > 0) "$triggeredAlerts HIT" else "$armedAlerts ARMED",
                color = if (triggeredAlerts > 0) JarvisAmber else JarvisGreen,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun BriefingPillarRow(
    icon: ImageVector,
    iconTint: Color,
    categoryLabel: String,
    headline: String,
    subline: String,
    badgeText: String,
    badgeColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceVariantTint.copy(alpha = 0.8f))
            .border(1.dp, palette.borderTint, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        BriefingRowContent(
            icon = icon,
            iconTint = iconTint,
            categoryLabel = categoryLabel,
            headline = headline,
            subline = subline,
            badgeText = badgeText,
            badgeColor = badgeColor
        )
    }
}

@Composable
private fun BriefingRowContent(
    icon: ImageVector,
    iconTint: Color,
    categoryLabel: String,
    headline: String,
    subline: String,
    badgeText: String,
    badgeColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = categoryLabel,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = categoryLabel,
                    color = iconTint,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
                Text(
                    text = headline,
                    color = JarvisTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subline,
                    color = JarvisTextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(badgeColor.copy(alpha = 0.16f))
                .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = badgeText,
                color = badgeColor,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun formatBriefingPrice(price: Double): String {
    return String.format(Locale.US, "%,.2f", price)
}
