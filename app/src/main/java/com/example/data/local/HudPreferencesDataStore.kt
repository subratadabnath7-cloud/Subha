package com.example.data.local

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.hudPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_hud_preferences"
)

/**
 * Selectable neon color schemes for the JARVIS Futuristic HUD and Material 3 Theme.
 */
enum class HudThemeStyle(
    val displayName: String,
    val description: String,
    val accentColor: Color,
    val accentLight: Color,
    val secondaryColor: Color,
    val surfaceTint: Color,
    val surfaceVariantTint: Color,
    val borderTint: Color,
    val backgroundTint: Color
) {
    CLASSIC_BLUE(
        displayName = "Classic Blue",
        description = "Iron Man Mark VII holographic arc-blue & cyan",
        accentColor = Color(0xFF00D8FF),
        accentLight = Color(0xFF82EEFF),
        secondaryColor = Color(0xFF1D6FFF),
        surfaceTint = Color(0xFF071428),
        surfaceVariantTint = Color(0xFF0E2140),
        borderTint = Color(0xFF1B4578),
        backgroundTint = Color(0xFF030916)
    ),
    STEALTH_MODE(
        displayName = "Stealth Mode",
        description = "Dark tactical carbon gray & crimson red ops",
        accentColor = Color(0xFFEF4444),
        accentLight = Color(0xFFFCA5A5),
        secondaryColor = Color(0xFF991B1B),
        surfaceTint = Color(0xFF181A1F),
        surfaceVariantTint = Color(0xFF23262E),
        borderTint = Color(0xFF4B252B),
        backgroundTint = Color(0xFF0D0E12)
    ),
    CYBER_CYAN(
        displayName = "Cyber Cyan",
        description = "Arc Reactor ice cyan & tactical cobalt",
        accentColor = Color(0xFF00F0FF),
        accentLight = Color(0xFF70F8FF),
        secondaryColor = Color(0xFF0066FF),
        surfaceTint = Color(0xFF0A1324),
        surfaceVariantTint = Color(0xFF111E36),
        borderTint = Color(0xFF1E3A5F),
        backgroundTint = Color(0xFF040812)
    ),
    CYBERPUNK(
        displayName = "Cyberpunk",
        description = "Neon synthwave magenta & electric cyan",
        accentColor = Color(0xFFFF2A85),
        accentLight = Color(0xFFFF7EB6),
        secondaryColor = Color(0xFF00F0FF),
        surfaceTint = Color(0xFF1A0B24),
        surfaceVariantTint = Color(0xFF281138),
        borderTint = Color(0xFF5A1E7A),
        backgroundTint = Color(0xFF0B0412)
    ),
    EMERALD_MATRIX(
        displayName = "Matrix",
        description = "Phosphor green terminal grid",
        accentColor = Color(0xFF00F59B),
        accentLight = Color(0xFF72FFCA),
        secondaryColor = Color(0xFF00B4D8),
        surfaceTint = Color(0xFF061B14),
        surfaceVariantTint = Color(0xFF0B2B20),
        borderTint = Color(0xFF16543D),
        backgroundTint = Color(0xFF020C08)
    ),
    DEEP_SPACE(
        displayName = "Deep Space",
        description = "Orbital indigo & starlight violet",
        accentColor = Color(0xFF8A7CFF),
        accentLight = Color(0xFFBDB5FF),
        secondaryColor = Color(0xFF38BDF8),
        surfaceTint = Color(0xFF0B0F26),
        surfaceVariantTint = Color(0xFF141A3B),
        borderTint = Color(0xFF2D3875),
        backgroundTint = Color(0xFF030511)
    ),
    STARK_AMBER(
        displayName = "Stark Amber",
        description = "Titanium gold & solar plasma",
        accentColor = Color(0xFFFFB703),
        accentLight = Color(0xFFFFD166),
        secondaryColor = Color(0xFFFF6D00),
        surfaceTint = Color(0xFF1A1206),
        surfaceVariantTint = Color(0xFF291C0A),
        borderTint = Color(0xFF5C3E12),
        backgroundTint = Color(0xFF0D0802)
    ),
    CRIMSON_TACTICAL(
        displayName = "Crimson Tactical",
        description = "Combat red-alert & amber telemetry",
        accentColor = Color(0xFFFF3366),
        accentLight = Color(0xFFFF7597),
        secondaryColor = Color(0xFFFF8500),
        surfaceTint = Color(0xFF1D0910),
        surfaceVariantTint = Color(0xFF2E101B),
        borderTint = Color(0xFF662039),
        backgroundTint = Color(0xFF0E0307)
    );

    val isStealthMode: Boolean
        get() = this == STEALTH_MODE

    val isClassicBlueMode: Boolean
        get() = this == CLASSIC_BLUE || this == CYBER_CYAN

    companion object {
        fun fromKey(raw: String?): HudThemeStyle {
            val normalized = raw?.trim()?.uppercase()?.replace(" ", "_")
            return when (normalized) {
                "CLASSIC_BLUE", "IRON_MAN", "CLASSIC" -> CLASSIC_BLUE
                "STEALTH_MODE", "STEALTH", "STEALTH_RED" -> STEALTH_MODE
                "MATRIX" -> EMERALD_MATRIX
                else -> entries.firstOrNull { it.name == normalized } ?: CYBER_CYAN
            }
        }
    }
}

/**
 * Snapshot of persisted HUD configuration restored across application restarts.
 */
data class HudPreferences(
    val selectedTicker: String = DEFAULT_TICKER,
    val pinnedTickers: Set<String> = DEFAULT_PINNED_TICKERS,
    val themeStyle: HudThemeStyle = HudThemeStyle.CYBER_CYAN,
    val hudOverlayOpen: Boolean = false,
    val showEmaOverlay: Boolean = true,
    val showScanLineOverlay: Boolean = true,
    val heyJarvisWakeWordEnabled: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val lowBatteryNotificationEnabled: Boolean = true,
    val biometricHudLockEnabled: Boolean = false,
    val biometricSensitiveDataLockEnabled: Boolean = false
) {
    companion object {
        const val DEFAULT_TICKER = "NIFTY50"
        val DEFAULT_PINNED_TICKERS = linkedSetOf("NIFTY50", "BANKNIFTY", "RELIANCE", "AAPL", "NVDA")
    }
}

/**
 * Jetpack Preferences DataStore manager persisting user-selected stock tickers,
 * HUD theme preferences, and visor state across application restarts.
 */
class HudPreferencesManager internal constructor(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.hudPreferencesDataStore)

    private object Keys {
        val SELECTED_TICKER = stringPreferencesKey("selected_stock_ticker")
        val PINNED_TICKERS = stringSetPreferencesKey("pinned_stock_tickers")
        val THEME_STYLE = stringPreferencesKey("hud_theme_style")
        val HUD_OVERLAY_OPEN = booleanPreferencesKey("hud_overlay_open")
        val SHOW_EMA_OVERLAY = booleanPreferencesKey("hud_show_ema_overlay")
        val SHOW_SCAN_LINE_OVERLAY = booleanPreferencesKey("hud_show_scan_line_overlay")
        val HEY_JARVIS_WAKE_WORD = booleanPreferencesKey("hey_jarvis_wake_word_enabled")
        val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
        val LOW_BATTERY_NOTIFICATION_ENABLED = booleanPreferencesKey("low_battery_notification_enabled")
        val BIOMETRIC_HUD_LOCK = booleanPreferencesKey("biometric_hud_lock_enabled")
        val BIOMETRIC_SENSITIVE_LOCK = booleanPreferencesKey("biometric_sensitive_data_lock_enabled")
    }

    val preferencesFlow: Flow<HudPreferences> = dataStore.data
        .catch { exception ->
            if (exception is CancellationException) throw exception
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val savedTicker = prefs[Keys.SELECTED_TICKER]
                ?.trim()
                ?.uppercase()
                ?.takeIf { it.isNotEmpty() }
                ?: HudPreferences.DEFAULT_TICKER

            val savedPinned = prefs[Keys.PINNED_TICKERS]
                ?.map { it.trim().uppercase() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: HudPreferences.DEFAULT_PINNED_TICKERS

            val theme = HudThemeStyle.fromKey(prefs[Keys.THEME_STYLE])
            val overlayOpen = prefs[Keys.HUD_OVERLAY_OPEN] ?: false
            val showEma = prefs[Keys.SHOW_EMA_OVERLAY] ?: true
            val showScanLine = prefs[Keys.SHOW_SCAN_LINE_OVERLAY] ?: true
            val heyJarvisWakeWord = prefs[Keys.HEY_JARVIS_WAKE_WORD] ?: false
            val hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true
            val lowBatteryNotification = prefs[Keys.LOW_BATTERY_NOTIFICATION_ENABLED] ?: true
            val biometricHudLock = prefs[Keys.BIOMETRIC_HUD_LOCK] ?: false
            val biometricSensitiveLock = prefs[Keys.BIOMETRIC_SENSITIVE_LOCK] ?: false

            HudPreferences(
                selectedTicker = savedTicker,
                pinnedTickers = savedPinned,
                themeStyle = theme,
                hudOverlayOpen = overlayOpen,
                showEmaOverlay = showEma,
                showScanLineOverlay = showScanLine,
                heyJarvisWakeWordEnabled = heyJarvisWakeWord,
                hapticFeedbackEnabled = hapticFeedback,
                lowBatteryNotificationEnabled = lowBatteryNotification,
                biometricHudLockEnabled = biometricHudLock,
                biometricSensitiveDataLockEnabled = biometricSensitiveLock
            )
        }

    suspend fun saveSelectedTicker(symbol: String) {
        val clean = symbol.trim().uppercase()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_TICKER] = clean
        }
    }

    suspend fun savePinnedTickers(tickers: Set<String>) {
        val clean = tickers.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
        dataStore.edit { prefs ->
            prefs[Keys.PINNED_TICKERS] = clean.ifEmpty { HudPreferences.DEFAULT_PINNED_TICKERS }
        }
    }

    suspend fun togglePinnedTicker(symbol: String) {
        val clean = symbol.trim().uppercase()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = (prefs[Keys.PINNED_TICKERS] ?: HudPreferences.DEFAULT_PINNED_TICKERS).toMutableSet()
            if (current.contains(clean)) {
                if (current.size > 1) {
                    current.remove(clean)
                }
            } else {
                current.add(clean)
            }
            prefs[Keys.PINNED_TICKERS] = current
        }
    }

    suspend fun saveThemeStyle(style: HudThemeStyle) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_STYLE] = style.name
        }
    }

    suspend fun saveHudOverlayOpen(isOpen: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HUD_OVERLAY_OPEN] = isOpen
        }
    }

    suspend fun saveShowEmaOverlay(showEma: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SHOW_EMA_OVERLAY] = showEma
        }
    }

    suspend fun saveShowScanLineOverlay(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SHOW_SCAN_LINE_OVERLAY] = enabled
        }
    }

    suspend fun saveHeyJarvisWakeWordEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HEY_JARVIS_WAKE_WORD] = enabled
        }
    }

    suspend fun saveHapticFeedbackEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HAPTIC_FEEDBACK_ENABLED] = enabled
        }
    }

    suspend fun saveLowBatteryNotificationEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.LOW_BATTERY_NOTIFICATION_ENABLED] = enabled
        }
    }

    suspend fun saveBiometricHudLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_HUD_LOCK] = enabled
        }
    }

    suspend fun saveBiometricSensitiveDataLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_SENSITIVE_LOCK] = enabled
        }
    }

    suspend fun resetDefaults() {
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_TICKER] = HudPreferences.DEFAULT_TICKER
            prefs[Keys.PINNED_TICKERS] = HudPreferences.DEFAULT_PINNED_TICKERS
            prefs[Keys.THEME_STYLE] = HudThemeStyle.CYBER_CYAN.name
            prefs[Keys.HUD_OVERLAY_OPEN] = false
            prefs[Keys.SHOW_EMA_OVERLAY] = true
            prefs[Keys.SHOW_SCAN_LINE_OVERLAY] = true
            prefs[Keys.HEY_JARVIS_WAKE_WORD] = false
            prefs[Keys.HAPTIC_FEEDBACK_ENABLED] = true
            prefs[Keys.LOW_BATTERY_NOTIFICATION_ENABLED] = true
            prefs[Keys.BIOMETRIC_HUD_LOCK] = false
            prefs[Keys.BIOMETRIC_SENSITIVE_LOCK] = false
        }
    }
}
