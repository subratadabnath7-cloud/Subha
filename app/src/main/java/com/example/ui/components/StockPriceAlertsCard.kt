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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.StockPriceAlertEntity
import com.example.data.model.StockQuote
import com.example.service.StockPriceAlertEvent
import com.example.service.ThresholdDirection
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import java.util.Locale

/**
 * Neon HUD Alert Banner displayed when one or more monitored stock thresholds cross.
 */
@Composable
fun StockHudAlertBanner(
    alerts: List<StockPriceAlertEvent>,
    onDismissAlert: (Long) -> Unit,
    onDismissAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (alerts.isEmpty()) return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stock_hud_alert_banner"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = JarvisAmber.copy(alpha = 0.16f)
        ),
        border = BorderStroke(1.5.dp, JarvisAmber)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Stock Price Alert Triggered",
                        tint = JarvisAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "HUD PRICE ALERT TRIGGERED (${alerts.size})",
                        color = JarvisAmber,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                TextButton(
                    onClick = onDismissAll,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dismiss_all_hud_alerts")
                ) {
                    Text(
                        text = "CLEAR",
                        color = JarvisAmber,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                alerts.forEach { event ->
                    val accent = if (event.direction == ThresholdDirection.ABOVE) JarvisGreen else JarvisRed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(JarvisSurface.copy(alpha = 0.78f))
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("hud_alert_event_${event.alertId}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${event.symbol} ${event.direction.symbolText} ${formatAlertPrice(event.thresholdPrice)}",
                                    color = accent,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (event.pushNotificationSent) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "PUSH SENT",
                                        color = JarvisCyanLight,
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = event.message,
                                color = JarvisTextPrimary,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onDismissAlert(event.alertId) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dismiss_hud_alert_${event.alertId}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss Price Alert",
                                tint = JarvisTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive HUD card allowing users to define, arm, re-arm, and manage
 * stock price threshold alerts with local push notifications and live monitoring.
 */
@Composable
fun StockPriceAlertsCard(
    selectedStock: StockQuote?,
    alerts: List<StockPriceAlertEntity>,
    isMonitoring: Boolean,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onAddAlert: (symbol: String, threshold: Double, direction: ThresholdDirection) -> Unit,
    onToggleAlertEnabled: (id: Long, enabled: Boolean) -> Unit,
    onRearmAlert: (id: Long) -> Unit,
    onDeleteAlert: (id: Long) -> Unit,
    onCheckNow: () -> Unit,
    accentColor: Color = JarvisCyan,
    modifier: Modifier = Modifier
) {
    var selectedDirection by remember { mutableStateOf(ThresholdDirection.ABOVE) }
    var thresholdInput by remember { mutableStateOf("") }

    LaunchedEffect(selectedStock?.symbol) {
        if (selectedStock != null) {
            val defaultTarget = if (selectedDirection == ThresholdDirection.ABOVE) {
                selectedStock.currentPrice * 1.02
            } else {
                selectedStock.currentPrice * 0.98
            }
            thresholdInput = String.format(Locale.US, "%.2f", defaultTarget)
        }
    }

    val armedCount = alerts.count { it.isEnabled && !it.hasTriggered }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stock_price_alerts_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
        border = BorderStroke(1.dp, JarvisSurfaceBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = "Stock Price Threshold Monitor",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PRICE THRESHOLD MONITOR",
                        color = JarvisCyanLight,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val statusColor = if (isMonitoring && armedCount > 0) JarvisGreen else JarvisTextSecondary
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(statusColor.copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (armedCount > 0) "ARMED ($armedCount)" else "STANDBY",
                            color = statusColor,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = onCheckNow,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("check_stock_alerts_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Check Price Thresholds Now",
                            tint = JarvisCyanLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!hasNotificationPermission) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(JarvisAmber.copy(alpha = 0.12f))
                        .border(1.dp, JarvisAmber.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = JarvisAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "HUD alerts active. Grant permission for system push notifications.",
                            color = JarvisTextPrimary,
                            fontSize = 10.sp
                        )
                    }
                    TextButton(
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("enable_push_notifications_button")
                    ) {
                        Text(
                            text = "ENABLE",
                            color = JarvisAmber,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            if (selectedStock != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "NEW ALERT FOR ${selectedStock.symbol} (SPOT: ${selectedStock.formattedPrice})",
                    color = JarvisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))

                // Direction selector + quick presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThresholdDirectionChip(
                        label = "ABOVE ≥",
                        selected = selectedDirection == ThresholdDirection.ABOVE,
                        accentColor = JarvisGreen,
                        onClick = {
                            selectedDirection = ThresholdDirection.ABOVE
                            thresholdInput = String.format(Locale.US, "%.2f", selectedStock.currentPrice * 1.02)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("alert_direction_above")
                    )
                    ThresholdDirectionChip(
                        label = "BELOW ≤",
                        selected = selectedDirection == ThresholdDirection.BELOW,
                        accentColor = JarvisRed,
                        onClick = {
                            selectedDirection = ThresholdDirection.BELOW
                            thresholdInput = String.format(Locale.US, "%.2f", selectedStock.currentPrice * 0.98)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("alert_direction_below")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = thresholdInput,
                        onValueChange = { thresholdInput = it },
                        label = { Text("Target Price", fontSize = 10.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("alert_threshold_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = JarvisSurfaceBorder,
                            focusedTextColor = JarvisTextPrimary,
                            unfocusedTextColor = JarvisTextPrimary,
                            focusedContainerColor = JarvisSurfaceVariant,
                            unfocusedContainerColor = JarvisSurfaceVariant
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )

                    val parsedTarget = thresholdInput.toDoubleOrNull()
                    Button(
                        onClick = {
                            if (parsedTarget != null && parsedTarget > 0.0) {
                                onAddAlert(selectedStock.symbol, parsedTarget, selectedDirection)
                            }
                        },
                        enabled = parsedTarget != null && parsedTarget > 0.0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color(0xFF001F24)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("add_stock_alert_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAlert,
                            contentDescription = "Arm Stock Alert",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ARM",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (alerts.isEmpty()) {
                Text(
                    text = "No price threshold alerts configured. Set a target above or below the current spot price.",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    alerts.forEach { alert ->
                        val direction = ThresholdDirection.fromRaw(alert.direction)
                        val (stateText, stateColor) = when {
                            alert.hasTriggered -> "TRIGGERED" to JarvisAmber
                            alert.isEnabled -> "ARMED" to JarvisGreen
                            else -> "PAUSED" to JarvisTextSecondary
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(JarvisSurfaceVariant)
                                .border(
                                    width = 1.dp,
                                    color = if (alert.hasTriggered) JarvisAmber.copy(alpha = 0.55f) else JarvisSurfaceBorder,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("stock_alert_row_${alert.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${alert.symbol} ${direction.symbolText} ${formatAlertPrice(alert.thresholdPrice)}",
                                        color = JarvisTextPrimary,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(stateColor.copy(alpha = 0.16f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = stateText,
                                            color = stateColor,
                                            fontSize = 8.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                val subtitle = if (alert.hasTriggered && alert.lastTriggeredPrice != null) {
                                    "Crossed at ${formatAlertPrice(alert.lastTriggeredPrice)}"
                                } else {
                                    "Notify when price moves ${direction.label.lowercase()} ${formatAlertPrice(alert.thresholdPrice)}"
                                }
                                Text(
                                    text = subtitle,
                                    color = JarvisTextSecondary,
                                    fontSize = 10.sp
                                )
                            }

                            TextButton(
                                onClick = {
                                    if (alert.hasTriggered) {
                                        onRearmAlert(alert.id)
                                    } else {
                                        onToggleAlertEnabled(alert.id, !alert.isEnabled)
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_stock_alert_${alert.id}")
                            ) {
                                Text(
                                    text = when {
                                        alert.hasTriggered -> "RE-ARM"
                                        alert.isEnabled -> "PAUSE"
                                        else -> "ARM"
                                    },
                                    color = accentColor,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            IconButton(
                                onClick = { onDeleteAlert(alert.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_stock_alert_${alert.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Price Alert",
                                    tint = JarvisTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThresholdDirectionChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accentColor.copy(alpha = 0.2f) else JarvisSurfaceVariant)
            .border(
                width = 1.dp,
                color = if (selected) accentColor else JarvisSurfaceBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accentColor else JarvisTextSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

private fun formatAlertPrice(price: Double): String {
    return String.format(Locale.US, "%,.2f", price)
}
