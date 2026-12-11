package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.device.KnownApp
import com.example.device.SettingType
import com.example.device.SystemIntentExecution
import com.example.device.VolumeDirection
import com.example.ui.JarvisViewModel
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisBlue
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary

@Composable
fun VivoControlScreen(
    viewModel: JarvisViewModel
) {
    val deviceStatus by viewModel.deviceStatus.collectAsState()
    val recentIntentExecutions by viewModel.recentIntentExecutions.collectAsState()
    val scrollState = rememberScrollState()
    var dialNumber by remember { mutableStateOf("") }
    var customAppQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Vivo Hardware Telemetry Banner
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(JarvisCyan.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PhoneAndroid,
                        contentDescription = null,
                        tint = JarvisCyan,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (deviceStatus.isVivoDevice) "VIVO SMARTPHONE" else "${deviceStatus.manufacturer.uppercase()} DEVICE",
                            color = JarvisCyanLight,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(JarvisGreen.copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ONLINE",
                                color = JarvisGreen,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Text(
                        text = "Model: ${deviceStatus.modelName} • Android Hardware Direct-Control",
                        color = JarvisTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Section 1: Flashlight Control Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisSurfaceBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (deviceStatus.isTorchOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        contentDescription = null,
                        tint = if (deviceStatus.isTorchOn) JarvisCyan else JarvisTextSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Flashlight / Torch",
                            color = JarvisTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (deviceStatus.isTorchOn) "Torch is currently illuminated" else "Torch is powered off",
                            color = JarvisTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Switch(
                    checked = deviceStatus.isTorchOn,
                    onCheckedChange = { viewModel.toggleFlashlight(it) },
                    modifier = Modifier.testTag("flashlight_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF001F24),
                        checkedTrackColor = JarvisCyan,
                        uncheckedThumbColor = JarvisTextSecondary,
                        uncheckedTrackColor = JarvisSurfaceVariant
                    )
                )
            }
        }

        // Section 2: Volume & Audio Telemetry Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisSurfaceBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (deviceStatus.isMuted) Icons.AutoMirrored.Filled.VolumeMute else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = JarvisBlue,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Media Audio Output",
                                color = JarvisTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Level ${deviceStatus.currentVolume} of ${deviceStatus.maxVolume}",
                                color = JarvisTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.adjustVolume(VolumeDirection.DOWN) },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("volume_down_button")
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Volume Down", tint = JarvisCyan)
                        }
                        IconButton(
                            onClick = { viewModel.adjustVolume(VolumeDirection.UP) },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("volume_up_button")
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume Up", tint = JarvisCyan)
                        }
                        IconButton(
                            onClick = {
                                viewModel.adjustVolume(if (deviceStatus.isMuted) VolumeDirection.UNMUTE else VolumeDirection.MUTE)
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("volume_mute_button")
                        ) {
                            Icon(
                                imageVector = if (deviceStatus.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeMute,
                                contentDescription = "Mute Toggle",
                                tint = if (deviceStatus.isMuted) JarvisRed else JarvisTextSecondary
                            )
                        }
                        IconButton(
                            onClick = { viewModel.openVolumePanel() },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("volume_panel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "System Volume Panel",
                                tint = JarvisCyanLight
                            )
                        }
                    }
                }
            }
        }

        // Section 3: Haptic Feedback Pulse Test
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisSurfaceBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Vibration,
                        contentDescription = null,
                        tint = JarvisGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Haptic Vibration Core",
                            color = JarvisTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Trigger device vibration motor",
                            color = JarvisTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Button(
                    onClick = { viewModel.vibratePhone() },
                    modifier = Modifier.testTag("vibrate_test_button"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisSurfaceVariant)
                ) {
                    Text("Pulse", color = JarvisCyanLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Section 4: Quick App Launcher
        Text(
            text = "QUICK APP LAUNCHER:",
            color = JarvisTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppLauncherButton(
                modifier = Modifier.weight(1f),
                label = "YouTube",
                icon = Icons.Default.PlayArrow,
                accentColor = JarvisRed,
                onClick = { viewModel.openApp(KnownApp.YOUTUBE) }
            )
            AppLauncherButton(
                modifier = Modifier.weight(1f),
                label = "WhatsApp",
                icon = Icons.Default.Phone,
                accentColor = JarvisGreen,
                onClick = { viewModel.openApp(KnownApp.WHATSAPP) }
            )
            AppLauncherButton(
                modifier = Modifier.weight(1f),
                label = "Camera",
                icon = Icons.Default.CameraAlt,
                accentColor = JarvisCyan,
                onClick = { viewModel.openApp(KnownApp.CAMERA) }
            )
            AppLauncherButton(
                modifier = Modifier.weight(1f),
                label = "Settings",
                icon = Icons.Default.Settings,
                accentColor = JarvisAmber,
                onClick = { viewModel.openApp(KnownApp.SETTINGS) }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppLauncherButton(
                modifier = Modifier.weight(1f),
                label = "Chrome",
                icon = Icons.Default.Language,
                accentColor = JarvisBlue,
                onClick = { viewModel.openApp(KnownApp.CHROME) }
            )
            AppLauncherButton(
                modifier = Modifier.weight(1f),
                label = "Maps",
                icon = Icons.Default.Map,
                accentColor = JarvisGreen,
                onClick = { viewModel.openApp(KnownApp.MAPS) }
            )
            AppLauncherButton(
                modifier = Modifier.weight(1f),
                label = "Gmail",
                icon = Icons.Default.Email,
                accentColor = JarvisRed,
                onClick = { viewModel.openApp(KnownApp.GMAIL) }
            )
            AppLauncherButton(
                modifier = Modifier.weight(1f),
                label = "Calc",
                icon = Icons.Default.Calculate,
                accentColor = JarvisCyanLight,
                onClick = { viewModel.openApp(KnownApp.CALCULATOR) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Custom Installed App Launcher by Name
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = customAppQuery,
                onValueChange = { customAppQuery = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("launch_app_input"),
                placeholder = {
                    Text("Launch app by name (e.g. Spotify, Calendar)...", color = JarvisTextSecondary, fontSize = 12.sp)
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary,
                    focusedBorderColor = JarvisCyan,
                    unfocusedBorderColor = JarvisSurfaceBorder
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    if (customAppQuery.isNotBlank()) {
                        viewModel.launchAppByName(customAppQuery)
                        customAppQuery = ""
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("launch_app_button"),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = Color(0xFF001F24))
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Launch, contentDescription = "Launch App")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Section 5: System Settings Direct Access
        Text(
            text = "SYSTEM PANELS & SETTINGS INTERFACE:",
            color = JarvisTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppLauncherButton(
                modifier = Modifier.weight(1f).testTag("panel_wifi_button"),
                label = "Wi-Fi",
                icon = Icons.Default.Wifi,
                accentColor = JarvisCyan,
                onClick = { viewModel.toggleWifiPanel() }
            )
            AppLauncherButton(
                modifier = Modifier.weight(1f).testTag("setting_bluetooth_button"),
                label = "Bluetooth",
                icon = Icons.Default.Bluetooth,
                accentColor = JarvisBlue,
                onClick = { viewModel.openSetting(SettingType.BLUETOOTH) }
            )
            AppLauncherButton(
                modifier = Modifier.weight(1f).testTag("setting_location_button"),
                label = "Location",
                icon = Icons.Default.LocationOn,
                accentColor = JarvisAmber,
                onClick = { viewModel.openSetting(SettingType.LOCATION) }
            )
            AppLauncherButton(
                modifier = Modifier.weight(1f).testTag("setting_display_button"),
                label = "Display",
                icon = Icons.Default.DisplaySettings,
                accentColor = JarvisCyanLight,
                onClick = { viewModel.openSetting(SettingType.DISPLAY) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Section 6: Dispatched System Intent Telemetry Log
        if (recentIntentExecutions.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("system_intent_log_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, JarvisSurfaceBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "SYSTEM INTENT DISPATCH LOG",
                        color = JarvisCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    recentIntentExecutions.take(4).forEach { exec ->
                        SystemIntentLogRow(exec)
                    }
                }
            }
        }

        // Section 7: Quick Call / Dialer
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 100.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisSurfaceBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "QUICK PHONE DIALER",
                    color = JarvisCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = dialNumber,
                        onValueChange = { dialNumber = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialer_input"),
                        placeholder = { Text("Enter telephone number...", color = JarvisTextSecondary, fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = JarvisTextPrimary,
                            unfocusedTextColor = JarvisTextPrimary,
                            focusedBorderColor = JarvisCyan,
                            unfocusedBorderColor = JarvisSurfaceBorder
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (dialNumber.isNotBlank()) {
                                viewModel.deviceManager.makeQuickCall(dialNumber)
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("call_button"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisGreen)
                    ) {
                        Icon(imageVector = Icons.Default.Phone, contentDescription = "Call", tint = Color.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemIntentLogRow(exec: SystemIntentExecution) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (exec.succeeded) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
            contentDescription = if (exec.succeeded) "Intent Dispatched" else "Intent Failed",
            tint = if (exec.succeeded) JarvisGreen else JarvisAmber,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = exec.actionTitle,
                color = JarvisTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${exec.intentAction} • ${exec.message}",
                color = JarvisTextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AppLauncherButton(
    modifier: Modifier = Modifier,
    label: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(JarvisSurface)
            .border(1.dp, JarvisSurfaceBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                color = JarvisTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
