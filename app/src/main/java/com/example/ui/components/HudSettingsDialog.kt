package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.HudThemeStyle
import com.example.security.BiometricCapabilityStatus
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary

/**
 * Futuristic HUD Settings Menu allowing the user to switch color palettes
 * (Cyberpunk, Matrix, Deep Space, Cyber Cyan, Stark Amber, Crimson Tactical)
 * and configure persisted HUD display and biometric security options.
 */
@Composable
fun HudSettingsDialog(
    currentTheme: HudThemeStyle,
    showEmaOverlay: Boolean,
    isHudVisorActive: Boolean,
    onSelectTheme: (HudThemeStyle) -> Unit,
    onToggleEmaOverlay: (Boolean) -> Unit,
    onToggleHudVisor: (Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
    showScanLineOverlay: Boolean = true,
    onToggleScanLineOverlay: (Boolean) -> Unit = {},
    heyJarvisWakeWordEnabled: Boolean = false,
    onToggleHeyJarvisWakeWord: (Boolean) -> Unit = {},
    hapticFeedbackEnabled: Boolean = true,
    onToggleHapticFeedback: (Boolean) -> Unit = {},
    lowBatteryNotificationEnabled: Boolean = true,
    onToggleLowBatteryNotification: (Boolean) -> Unit = {},
    biometricHudLockEnabled: Boolean = false,
    biometricSensitiveDataLockEnabled: Boolean = false,
    biometricCapability: BiometricCapabilityStatus = BiometricCapabilityStatus.AVAILABLE,
    onToggleBiometricHudLock: (Boolean) -> Unit = {},
    onToggleBiometricSensitiveLock: (Boolean) -> Unit = {}
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hud_settings_dialog"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = currentTheme.surfaceTint),
            border = BorderStroke(1.5.dp, currentTheme.accentColor.copy(alpha = 0.72f))
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "HUD Settings",
                            tint = currentTheme.accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "HUD SETTINGS",
                                color = currentTheme.accentLight,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "INTERFACE PALETTE & TELEMETRY",
                                color = JarvisTextSecondary,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_hud_settings_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close HUD Settings",
                            tint = JarvisTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Futuristic Color Palettes Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = currentTheme.accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "FUTURISTIC COLOR PALETTE",
                        color = currentTheme.accentLight,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                HudThemeModeSwitcher(
                    currentTheme = currentTheme,
                    onSelectTheme = onSelectTheme
                )

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudThemeStyle.entries.forEach { style ->
                        val isSelected = style == currentTheme
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) style.accentColor.copy(alpha = 0.16f)
                                    else style.surfaceVariantTint.copy(alpha = 0.85f)
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) style.accentColor else style.borderTint,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectTheme(style) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("settings_palette_${style.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                // Multi-dot palette preview
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(style.accentColor)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(style.secondaryColor)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(style.surfaceTint)
                                            .border(1.dp, style.borderTint, CircleShape)
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column {
                                    Text(
                                        text = style.displayName,
                                        color = if (isSelected) style.accentLight else JarvisTextPrimary,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = style.description,
                                        color = JarvisTextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "${style.displayName} Active",
                                    tint = style.accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "DISPLAY OPTIONS",
                    color = currentTheme.accentLight,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))

                // EMA-10 Chart Overlay Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentTheme.surfaceVariantTint)
                        .border(1.dp, currentTheme.borderTint, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EMA-10 Chart Overlay",
                            color = JarvisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Render exponential moving average line",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = showEmaOverlay,
                        onCheckedChange = onToggleEmaOverlay,
                        modifier = Modifier.testTag("settings_toggle_ema_overlay"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF040812),
                            checkedTrackColor = currentTheme.accentColor
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // HUD Visor Overlay Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentTheme.surfaceVariantTint)
                        .border(1.dp, currentTheme.borderTint, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tactical HUD Visor",
                            color = JarvisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Show translucent neon visor overlay",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = isHudVisorActive,
                        onCheckedChange = onToggleHudVisor,
                        modifier = Modifier.testTag("settings_toggle_hud_visor"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF040812),
                            checkedTrackColor = currentTheme.accentColor
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Sci-Fi Canvas Scan-Line Overlay Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentTheme.surfaceVariantTint)
                        .border(1.dp, currentTheme.borderTint, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scan-Line Canvas Overlay",
                            color = JarvisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Animated sci-fi laser sweep & CRT grid",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = showScanLineOverlay,
                        onCheckedChange = onToggleScanLineOverlay,
                        modifier = Modifier.testTag("settings_toggle_scan_line_overlay"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF040812),
                            checkedTrackColor = currentTheme.accentColor
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Hey Jarvis Hands-Free Standby Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentTheme.surfaceVariantTint)
                        .border(1.dp, currentTheme.borderTint, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "\"Hey Jarvis\" Hands-Free",
                            color = JarvisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Voice Interaction standby wake word",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = heyJarvisWakeWordEnabled,
                        onCheckedChange = onToggleHeyJarvisWakeWord,
                        modifier = Modifier.testTag("settings_toggle_hey_jarvis"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF040812),
                            checkedTrackColor = currentTheme.accentColor
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Haptic Command Cues Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentTheme.surfaceVariantTint)
                        .border(1.dp, currentTheme.borderTint, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Haptic Command Cues",
                            color = JarvisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Subtle tactile confirmation on voice & system actions",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = hapticFeedbackEnabled,
                        onCheckedChange = onToggleHapticFeedback,
                        modifier = Modifier.testTag("settings_toggle_haptic_feedback"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF040812),
                            checkedTrackColor = currentTheme.accentColor
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Low Battery (<20%) Alert Notification Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentTheme.surfaceVariantTint)
                        .border(1.dp, currentTheme.borderTint, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Low Battery Alert (<20%)",
                            color = JarvisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Push notification when battery drops below 20%",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = lowBatteryNotificationEnabled,
                        onCheckedChange = onToggleLowBatteryNotification,
                        modifier = Modifier.testTag("settings_toggle_low_battery_alert"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF040812),
                            checkedTrackColor = currentTheme.accentColor
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = currentTheme.accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "BIOMETRIC SECURITY",
                        color = currentTheme.accentLight,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                BiometricCapabilityBadge(capability = biometricCapability)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentTheme.surfaceVariantTint)
                        .border(1.dp, currentTheme.borderTint, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lock HUD with Biometrics",
                            color = JarvisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Fingerprint or Face Unlock on launch",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = biometricHudLockEnabled,
                        onCheckedChange = onToggleBiometricHudLock,
                        modifier = Modifier.testTag("settings_toggle_biometric_hud_lock"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF040812),
                            checkedTrackColor = currentTheme.accentColor
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentTheme.surfaceVariantTint)
                        .border(1.dp, currentTheme.borderTint, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Protect Sensitive Data Vaults",
                            color = JarvisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Lock Memories, Chat & Voice History",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = biometricSensitiveDataLockEnabled,
                        onCheckedChange = onToggleBiometricSensitiveLock,
                        modifier = Modifier.testTag("settings_toggle_biometric_sensitive_lock"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF040812),
                            checkedTrackColor = JarvisGreen
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onResetDefaults,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_reset_hud_defaults")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset HUD Defaults",
                            tint = JarvisTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "RESET",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = currentTheme.accentColor,
                            contentColor = Color(0xFF040812)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("close_hud_settings_button")
                    ) {
                        Text(
                            text = "DONE",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
