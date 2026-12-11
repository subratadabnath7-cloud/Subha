package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BrokerConnectionStatus
import com.example.data.model.FirestoreSmartDevice
import com.example.data.model.MqttBrokerConfig
import com.example.data.model.MqttPayloadFormat
import com.example.data.model.PendingSmartLockUnlock
import com.example.data.model.SmartDeviceType
import com.example.data.model.SmartHomePreset
import com.example.data.model.SmartHomeProtocol
import com.example.data.model.ThermostatMode
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartHomeControlPanel(
    devices: List<FirestoreSmartDevice>,
    brokerConfig: MqttBrokerConfig,
    connectionStatus: BrokerConnectionStatus,
    smartHomeNotice: String?,
    onConnectBroker: () -> Unit,
    onDisconnectBroker: () -> Unit,
    onOpenBrokerConfig: () -> Unit,
    onOpenAddDevice: () -> Unit,
    onToggleLight: (FirestoreSmartDevice, Boolean) -> Unit,
    onChangeLightBrightness: (FirestoreSmartDevice, Int) -> Unit,
    onChangeThermostatTemp: (FirestoreSmartDevice, Double) -> Unit,
    onChangeThermostatMode: (FirestoreSmartDevice, ThermostatMode) -> Unit,
    onRequestLockToggle: (FirestoreSmartDevice, Boolean) -> Unit,
    onDeleteDevice: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val palette = LocalHudPalette.current
    var selectedRoom by remember { mutableStateOf<String?>(null) }
    val rooms = remember(devices) {
        devices.map { it.room.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    val visibleDevices = remember(devices, selectedRoom) {
        val activeRoom = selectedRoom
        if (activeRoom == null || activeRoom !in rooms) {
            devices
        } else {
            devices.filter { it.room.equals(activeRoom, ignoreCase = true) }
        }
    }

    val statusColor = when (connectionStatus) {
        BrokerConnectionStatus.Connected -> JarvisGreen
        BrokerConnectionStatus.Connecting -> JarvisAmber
        is BrokerConnectionStatus.Error -> JarvisRed
        BrokerConnectionStatus.Disconnected -> JarvisTextSecondary
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_home_control_panel"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = palette.surfaceTint.copy(alpha = if (compact) 0.78f else 0.96f)
        ),
        border = BorderStroke(1.dp, palette.accentColor.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header + Broker status badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = "Smart Home Controls",
                        tint = palette.accentLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "SMART HOME // MQTT MATRIX",
                            color = palette.accentLight,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        val hostSubtitle = if (brokerConfig.isConfigured) {
                            "${brokerConfig.host}:${brokerConfig.port}${if (brokerConfig.useTls) " (TLS)" else ""}"
                        } else {
                            "No MQTT broker configured"
                        }
                        Text(
                            text = hostSubtitle,
                            color = JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.16f))
                        .border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("smart_home_broker_status_badge")
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = connectionStatus.label,
                        color = statusColor,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (!smartHomeNotice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = smartHomeNotice,
                    color = palette.accentLight,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("smart_home_notice_text")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary action bar: Connect/Disconnect, Configure Broker, Add Device
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (connectionStatus.isConnected) onDisconnectBroker() else onConnectBroker()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("smart_home_connect_btn"),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.7f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Router,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (connectionStatus.isConnected) "DISCONNECT" else "CONNECT MQTT",
                        color = statusColor,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onOpenBrokerConfig,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("smart_home_broker_config_btn"),
                    border = BorderStroke(1.dp, palette.accentColor.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = palette.accentLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "BROKER",
                        color = palette.accentLight,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onOpenAddDevice,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("smart_home_add_device_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentColor,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "ADD DEVICE",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (rooms.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoomFilterChip(
                        label = "ALL (${devices.size})",
                        selected = selectedRoom == null,
                        onClick = { selectedRoom = null },
                        testTag = "smart_home_room_chip_all"
                    )
                    rooms.forEach { room ->
                        val slug = room.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                        RoomFilterChip(
                            label = room.uppercase(),
                            selected = selectedRoom == room,
                            onClick = { selectedRoom = room },
                            testTag = "smart_home_room_chip_$slug"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (visibleDevices.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceVariantTint.copy(alpha = 0.6f))
                        .border(1.dp, palette.borderTint, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                        .testTag("smart_home_empty_state")
                ) {
                    Text(
                        text = "NO APPLIANCES LINKED YET",
                        color = palette.accentLight,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap ADD DEVICE to register your MQTT lights, thermostats, or smart locks, then try voice commands like \"Turn on living room light\", \"Set thermostat to 22°C\", or \"Lock front door\".",
                        color = JarvisTextSecondary,
                        fontSize = 12.sp
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleDevices.forEach { device ->
                        SmartDeviceControlCard(
                            device = device,
                            onToggleLight = { on -> onToggleLight(device, on) },
                            onChangeLightBrightness = { pct -> onChangeLightBrightness(device, pct) },
                            onChangeThermostatTemp = { temp -> onChangeThermostatTemp(device, temp) },
                            onChangeThermostatMode = { mode -> onChangeThermostatMode(device, mode) },
                            onRequestLockToggle = { locked -> onRequestLockToggle(device, locked) },
                            onDelete = { onDeleteDevice(device.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) palette.accentColor.copy(alpha = 0.22f)
                else palette.surfaceVariantTint
            )
            .border(
                1.dp,
                if (selected) palette.accentColor else palette.borderTint,
                RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = if (selected) palette.accentLight else JarvisTextSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartDeviceControlCard(
    device: FirestoreSmartDevice,
    onToggleLight: (Boolean) -> Unit,
    onChangeLightBrightness: (Int) -> Unit,
    onChangeThermostatTemp: (Double) -> Unit,
    onChangeThermostatMode: (ThermostatMode) -> Unit,
    onRequestLockToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalHudPalette.current
    val deviceIcon = when (device.typeEnum) {
        SmartDeviceType.LIGHT -> Icons.Default.Lightbulb
        SmartDeviceType.THERMOSTAT -> Icons.Default.DeviceThermostat
        SmartDeviceType.SMART_LOCK -> if (device.locked) Icons.Default.Lock else Icons.Default.LockOpen
    }
    val iconTint = when (device.typeEnum) {
        SmartDeviceType.LIGHT -> if (device.powerOn) JarvisAmber else JarvisTextSecondary
        SmartDeviceType.THERMOSTAT -> palette.accentLight
        SmartDeviceType.SMART_LOCK -> if (device.locked) JarvisGreen else JarvisRed
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceVariantTint.copy(alpha = 0.85f))
            .border(1.dp, palette.borderTint, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("smart_device_card_${device.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = deviceIcon,
                    contentDescription = device.typeEnum.displayLabel,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = device.name,
                        color = JarvisTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${device.room} • ${device.protocolEnum.displayLabel} • ${device.commandTopic}",
                        color = JarvisTextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("smart_device_delete_${device.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete ${device.name}",
                    tint = JarvisTextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (device.typeEnum) {
            SmartDeviceType.LIGHT -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (device.powerOn) "POWER: ON • ${device.brightnessPercent}%" else "POWER: OFF",
                        color = if (device.powerOn) JarvisAmber else JarvisTextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Switch(
                        checked = device.powerOn,
                        onCheckedChange = onToggleLight,
                        modifier = Modifier.testTag("smart_light_switch_${device.id}"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = JarvisAmber
                        )
                    )
                }
                Slider(
                    value = device.brightnessPercent.toFloat(),
                    onValueChange = { value ->
                        onChangeLightBrightness(value.roundToInt().coerceIn(0, 100))
                    },
                    valueRange = 0f..100f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_light_brightness_${device.id}"),
                    colors = SliderDefaults.colors(
                        thumbColor = JarvisAmber,
                        activeTrackColor = JarvisAmber
                    )
                )
            }

            SmartDeviceType.THERMOSTAT -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "TARGET: ${device.targetTempC.roundToInt()}°C",
                            color = palette.accentLight,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Ambient: ${String.format(java.util.Locale.US, "%.1f°C", device.currentTempC)} • ${device.thermostatModeEnum.displayLabel}",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onChangeThermostatTemp((device.targetTempC - 1.0).coerceAtLeast(10.0)) },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("smart_thermostat_minus_${device.id}"),
                            border = BorderStroke(1.dp, palette.accentColor.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease temperature",
                                tint = palette.accentLight
                            )
                        }
                        OutlinedButton(
                            onClick = { onChangeThermostatTemp((device.targetTempC + 1.0).coerceAtMost(38.0)) },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("smart_thermostat_plus_${device.id}"),
                            border = BorderStroke(1.dp, palette.accentColor.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase temperature",
                                tint = palette.accentLight
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThermostatMode.entries.forEach { mode ->
                        val active = device.thermostatModeEnum == mode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (active) palette.accentColor.copy(alpha = 0.24f)
                                    else palette.surfaceTint
                                )
                                .border(
                                    1.dp,
                                    if (active) palette.accentColor else palette.borderTint,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onChangeThermostatMode(mode) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("smart_thermostat_mode_${device.id}_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = mode.name,
                                color = if (active) palette.accentLight else JarvisTextSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            SmartDeviceType.SMART_LOCK -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (device.locked) "STATUS: SECURED (LOCKED)" else "STATUS: UNLOCKED",
                            color = if (device.locked) JarvisGreen else JarvisRed,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Unlocking requires explicit safety confirmation",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Button(
                        onClick = { onRequestLockToggle(!device.locked) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("smart_lock_toggle_${device.id}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (device.locked) JarvisAmber else JarvisGreen,
                            contentColor = Color.Black
                        )
                    ) {
                        Icon(
                            imageVector = if (device.locked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (device.locked) "UNLOCK" else "LOCK",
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

@Composable
fun PendingSmartLockUnlockBanner(
    pending: PendingSmartLockUnlock,
    onConfirmUnlock: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_smart_lock_unlock_banner"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisRed.copy(alpha = 0.16f)),
        border = BorderStroke(1.dp, JarvisRed.copy(alpha = 0.75f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Smart Lock Security Check",
                    tint = JarvisRed,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SECURITY GATE: UNLOCK ${pending.deviceName.uppercase()}",
                    color = JarvisRed,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${pending.deviceName} (${pending.room}) unlock was requested${if (pending.requestedViaVoice) " by voice" else ""}. Confirm below to disengage lock.",
                color = JarvisTextPrimary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("smart_lock_banner_cancel_btn"),
                    border = BorderStroke(1.dp, palette.borderTint)
                ) {
                    Text("CANCEL", color = JarvisTextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
                Button(
                    onClick = onConfirmUnlock,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("smart_lock_banner_confirm_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisRed, contentColor = Color.White)
                ) {
                    Text("CONFIRM UNLOCK", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SmartLockUnlockConfirmDialog(
    pending: PendingSmartLockUnlock,
    requireBiometricsNotice: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalHudPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceTint,
        titleContentColor = JarvisRed,
        textContentColor = JarvisTextPrimary,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Security Confirmation",
                tint = JarvisRed
            )
        },
        title = {
            Text(
                text = "Confirm Smart Lock Unlock",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "You are about to unlock \"${pending.deviceName}\" in ${pending.room}.",
                    color = JarvisTextPrimary,
                    fontSize = 13.sp
                )
                if (requireBiometricsNotice) {
                    Text(
                        text = "Biometric verification will be prompted before publishing the MQTT unlock command.",
                        color = JarvisAmber,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("smart_lock_confirm_unlock_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = JarvisRed, contentColor = Color.White)
            ) {
                Text(
                    text = if (requireBiometricsNotice) "VERIFY & UNLOCK" else "CONFIRM UNLOCK",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("smart_lock_cancel_unlock_btn")
            ) {
                Text("CANCEL", color = JarvisTextSecondary, fontFamily = FontFamily.Monospace)
            }
        }
    )
}

@Composable
fun MqttBrokerConfigDialog(
    initialConfig: MqttBrokerConfig,
    onSaveAndConnect: (MqttBrokerConfig, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalHudPalette.current
    var host by remember(initialConfig) { mutableStateOf(initialConfig.host) }
    var portText by remember(initialConfig) { mutableStateOf(initialConfig.port.toString()) }
    var clientId by remember(initialConfig) { mutableStateOf(initialConfig.clientId) }
    var basePrefix by remember(initialConfig) { mutableStateOf(initialConfig.baseTopicPrefix) }
    var username by remember(initialConfig) { mutableStateOf(initialConfig.username) }
    var password by remember(initialConfig) { mutableStateOf(initialConfig.password) }
    var useTls by remember(initialConfig) { mutableStateOf(initialConfig.useTls) }
    var useWebSocket by remember(initialConfig) { mutableStateOf(initialConfig.useWebSocket) }
    var autoConnect by remember(initialConfig) { mutableStateOf(initialConfig.autoConnect) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accentColor,
        unfocusedBorderColor = palette.borderTint,
        focusedTextColor = JarvisTextPrimary,
        unfocusedTextColor = JarvisTextPrimary,
        focusedLabelColor = palette.accentLight,
        unfocusedLabelColor = JarvisTextSecondary
    )

    fun buildConfig(): MqttBrokerConfig {
        val parsedPort = portText.trim().toIntOrNull()?.coerceIn(1, 65535) ?: if (useTls) 8883 else 1883
        return MqttBrokerConfig(
            host = host.trim(),
            port = parsedPort,
            useTls = useTls,
            useWebSocket = useWebSocket,
            clientId = clientId.trim().ifBlank { MqttBrokerConfig.DEFAULT_CLIENT_ID },
            username = username.trim(),
            password = password,
            baseTopicPrefix = basePrefix.trim().trim('/').ifBlank { "home" },
            autoConnect = autoConnect
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp)
                .testTag("mqtt_broker_config_dialog"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
            border = BorderStroke(1.5.dp, palette.accentColor.copy(alpha = 0.72f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "MQTT Broker Configuration",
                    color = palette.accentLight,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    text = "Credentials stay stored locally on this device and are never uploaded to cloud storage.",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Broker Host / IP (e.g. 192.168.1.50)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mqtt_broker_host_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mqtt_broker_port_input")
                    )
                    OutlinedTextField(
                        value = basePrefix,
                        onValueChange = { basePrefix = it },
                        label = { Text("Topic Prefix") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("mqtt_broker_prefix_input")
                    )
                }
                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text("Client ID") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mqtt_broker_client_id_input")
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username (optional)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mqtt_broker_username_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mqtt_broker_password_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Use TLS / SSL", color = JarvisTextPrimary, fontSize = 12.sp)
                    Switch(
                        checked = useTls,
                        onCheckedChange = {
                            useTls = it
                            if (it && portText == "1883") portText = "8883"
                            if (!it && portText == "8883") portText = "1883"
                        },
                        modifier = Modifier.testTag("mqtt_broker_tls_switch")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Use WebSocket Transport", color = JarvisTextPrimary, fontSize = 12.sp)
                    Switch(
                        checked = useWebSocket,
                        onCheckedChange = { useWebSocket = it },
                        modifier = Modifier.testTag("mqtt_broker_ws_switch")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-Connect on Launch", color = JarvisTextPrimary, fontSize = 12.sp)
                    Switch(
                        checked = autoConnect,
                        onCheckedChange = { autoConnect = it },
                        modifier = Modifier.testTag("mqtt_broker_autoconnect_switch")
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mqtt_broker_cancel_btn")
                    ) {
                        Text("CANCEL", color = JarvisTextSecondary, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = {
                            onSaveAndConnect(buildConfig(), false)
                            onDismiss()
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mqtt_broker_save_only_btn")
                    ) {
                        Text("SAVE", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val cfg = buildConfig()
                            onSaveAndConnect(cfg, true)
                            onDismiss()
                        },
                        enabled = host.isNotBlank(),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mqtt_broker_save_connect_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentColor, contentColor = Color.Black)
                    ) {
                        Text("SAVE & CONNECT", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddSmartDeviceDialog(
    baseTopicPrefix: String,
    onSaveDevice: (FirestoreSmartDevice) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalHudPalette.current
    var name by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("Living Room") }
    var deviceType by remember { mutableStateOf(SmartDeviceType.LIGHT) }
    var protocol by remember { mutableStateOf(SmartHomeProtocol.MQTT) }
    var preset by remember { mutableStateOf(SmartHomePreset.HOME_ASSISTANT) }
    var payloadFormat by remember { mutableStateOf(MqttPayloadFormat.JSON) }

    val initialPair = remember {
        SmartHomePreset.HOME_ASSISTANT.defaultTopics(baseTopicPrefix, "Living Room", "Light", SmartDeviceType.LIGHT)
    }
    var commandTopic by remember { mutableStateOf(initialPair.first) }
    var stateTopic by remember { mutableStateOf(initialPair.second) }
    var topicsManuallyEdited by remember { mutableStateOf(false) }

    fun regenerateTopics(
        newName: String = name,
        newRoom: String = room,
        newType: SmartDeviceType = deviceType,
        newPreset: SmartHomePreset = preset
    ) {
        if (!topicsManuallyEdited) {
            val pair = newPreset.defaultTopics(
                basePrefix = baseTopicPrefix,
                room = newRoom,
                name = newName.ifBlank { newType.name.lowercase() },
                type = newType
            )
            commandTopic = pair.first
            stateTopic = pair.second
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accentColor,
        unfocusedBorderColor = palette.borderTint,
        focusedTextColor = JarvisTextPrimary,
        unfocusedTextColor = JarvisTextPrimary,
        focusedLabelColor = palette.accentLight,
        unfocusedLabelColor = JarvisTextSecondary
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp)
                .testTag("add_smart_device_dialog"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
            border = BorderStroke(1.5.dp, palette.accentColor.copy(alpha = 0.72f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Add Smart Home Appliance",
                    color = palette.accentLight,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        regenerateTopics(newName = it)
                    },
                    label = { Text("Device Name (e.g. Living Room Light)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_device_name_input")
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = {
                        room = it
                        regenerateTopics(newRoom = it)
                    },
                    label = { Text("Room (e.g. Bedroom, Entry)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_device_room_input")
                )

                Text("Appliance Type", color = JarvisTextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmartDeviceType.entries.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { t ->
                                val selected = t == deviceType
                                RoomFilterChip(
                                    label = t.displayLabel.uppercase(),
                                    selected = selected,
                                    onClick = {
                                        deviceType = t
                                        regenerateTopics(newType = t)
                                    },
                                    testTag = "add_device_type_${t.name.lowercase()}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Text("Topic Preset", color = JarvisTextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmartHomePreset.entries.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { p ->
                                val selected = p == preset
                                RoomFilterChip(
                                    label = p.displayLabel.uppercase(),
                                    selected = selected,
                                    onClick = {
                                        preset = p
                                        payloadFormat = p.defaultFormat
                                        topicsManuallyEdited = false
                                        regenerateTopics(newPreset = p)
                                    },
                                    testTag = "add_device_preset_${p.name.lowercase()}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = commandTopic,
                    onValueChange = {
                        commandTopic = it
                        topicsManuallyEdited = true
                    },
                    label = { Text("MQTT Command Topic") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_device_cmd_topic_input")
                )
                OutlinedTextField(
                    value = stateTopic,
                    onValueChange = {
                        stateTopic = it
                        topicsManuallyEdited = true
                    },
                    label = { Text("MQTT State Topic (optional)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_device_state_topic_input")
                )

                Text("Payload Format", color = JarvisTextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MqttPayloadFormat.entries.forEach { fmt ->
                        RoomFilterChip(
                            label = fmt.displayLabel,
                            selected = payloadFormat == fmt,
                            onClick = { payloadFormat = fmt },
                            testTag = "add_device_format_${fmt.name.lowercase()}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("add_device_cancel_btn")
                    ) {
                        Text("CANCEL", color = JarvisTextSecondary, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val device = FirestoreSmartDevice(
                                name = name.trim(),
                                room = room.trim().ifBlank { "Living Room" },
                                deviceType = deviceType.name,
                                protocol = protocol.name,
                                commandTopic = commandTopic.trim(),
                                stateTopic = stateTopic.trim(),
                                payloadFormat = payloadFormat.name,
                                powerOn = deviceType == SmartDeviceType.THERMOSTAT,
                                brightnessPercent = 100,
                                targetTempC = 22.0,
                                currentTempC = 24.0,
                                thermostatMode = ThermostatMode.AUTO.name,
                                locked = true,
                                online = true
                            )
                            onSaveDevice(device)
                            onDismiss()
                        },
                        enabled = name.isNotBlank() && commandTopic.isNotBlank(),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("add_device_save_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentColor, contentColor = Color.Black)
                    ) {
                        Text("SAVE DEVICE", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
