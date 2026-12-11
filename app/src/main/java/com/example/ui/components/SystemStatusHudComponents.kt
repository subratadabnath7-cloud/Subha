package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.ConnectivityType
import com.example.service.DeviceSystemStatus
import com.example.service.LowBatteryWarningEvent
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import java.util.Locale

/**
 * Proactive JARVIS HUD alert banner shown when phone battery drops to or below threshold.
 */
@Composable
fun LowBatteryWarningBanner(
    warning: LowBatteryWarningEvent,
    isPowerSaveActive: Boolean,
    onTogglePowerSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hasNotificationPermission: Boolean = true,
    onRequestNotificationPermission: (() -> Unit)? = null
) {
    val severityColor = if (warning.batteryPercentage <= 10) JarvisRed else JarvisAmber
    val urgentPulse = rememberHudPulseState(isUrgent = true, label = "LowBatteryAlertPulse")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = severityColor,
                glowAlpha = urgentPulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = urgentPulse.breathingScale
            )
            .testTag("low_battery_warning_banner"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = severityColor.copy(alpha = 0.16f)
        ),
        border = BorderStroke(1.5.dp, severityColor.copy(alpha = urgentPulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.BatteryAlert,
                        contentDescription = "Low Battery Warning",
                        tint = severityColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "JARVIS LOW BATTERY WARNING (${warning.batteryPercentage}%)",
                        color = severityColor,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dismiss_low_battery_warning_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss Low Battery Warning",
                        tint = JarvisTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = warning.message,
                color = JarvisTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "THRESHOLD: <${warning.threshold}%",
                        color = JarvisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            warning.pushNotificationSent -> "PUSH ALERT SENT"
                            !hasNotificationPermission -> "NOTIFICATION PERMISSION NEEDED"
                            else -> "IN-APP HUD ALERT"
                        },
                        color = if (warning.pushNotificationSent) JarvisGreen else JarvisAmber,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!hasNotificationPermission && onRequestNotificationPermission != null) {
                        OutlinedButton(
                            onClick = onRequestNotificationPermission,
                            border = BorderStroke(1.dp, severityColor),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("enable_battery_notifications_button")
                        ) {
                            Text(
                                text = "ENABLE ALERTS",
                                color = severityColor,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = onTogglePowerSave,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = severityColor,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("hud_enable_battery_saver_button")
                    ) {
                        Text(
                            text = if (isPowerSaveActive) "SAVER ACTIVE" else "ENGAGE SAVER",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact dual HUD strip displaying real-time Phone Battery Percentage & Connectivity Status.
 */
@Composable
fun SystemStatusTelemetryStrip(
    status: DeviceSystemStatus,
    accentColor: Color = JarvisCyan,
    modifier: Modifier = Modifier
) {
    val batteryAccent = when {
        status.isCharging -> JarvisGreen
        status.isLowBattery -> JarvisRed
        status.batteryPercentage <= 30 -> JarvisAmber
        else -> JarvisGreen
    }
    val batteryIcon = when {
        status.isCharging -> Icons.Default.BatteryChargingFull
        status.isLowBattery -> Icons.Default.BatteryAlert
        else -> Icons.Default.BatteryStd
    }

    val netAccent = when {
        !status.isOnline -> JarvisAmber
        status.connectivityType == ConnectivityType.WIFI -> JarvisCyanLight
        status.connectivityType == ConnectivityType.CELLULAR -> JarvisGreen
        else -> accentColor
    }
    val netIcon = when {
        !status.isOnline -> Icons.Default.WifiOff
        status.connectivityType == ConnectivityType.CELLULAR -> Icons.Default.SignalCellularAlt
        else -> Icons.Default.Wifi
    }

    val pulse = rememberHudPulseState(isUrgent = status.isLowBattery, label = "SystemTelemetryPulse")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("system_status_telemetry_strip"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Battery Status Tile
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(JarvisSurface)
                .border(1.dp, batteryAccent.copy(alpha = pulse.borderAlpha), RoundedCornerShape(12.dp))
                .padding(10.dp)
                .testTag("hud_status_battery")
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "POWER",
                        color = JarvisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = batteryIcon,
                        contentDescription = "Battery Status",
                        tint = batteryAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${status.batteryPercentage}%",
                    color = JarvisTextPrimary,
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${status.chargingSource} • ${String.format(Locale.US, "%.0f°C", status.batteryTemperatureC)}",
                    color = if (status.isLowBattery) JarvisRed else JarvisTextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Connectivity Status Tile
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(JarvisSurface)
                .border(1.dp, netAccent.copy(alpha = pulse.borderAlpha), RoundedCornerShape(12.dp))
                .padding(10.dp)
                .testTag("hud_status_connectivity")
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CONNECTIVITY",
                        color = JarvisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = netIcon,
                        contentDescription = "Connectivity Status",
                        tint = netAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = status.connectivityType.displayLabel,
                    color = netAccent,
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = status.connectivitySummary,
                    color = JarvisTextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
