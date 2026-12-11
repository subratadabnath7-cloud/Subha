package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.security.BiometricCapabilityStatus
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette

/**
 * Full-screen futuristic biometric security shield that secures the JARVIS HUD
 * until fingerprint, face unlock, or device credential authentication succeeds.
 */
@Composable
fun BiometricHudLockOverlay(
    visible: Boolean,
    capability: BiometricCapabilityStatus,
    errorMessage: String?,
    onUnlockClick: () -> Unit,
    onEnrollClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(isActive = visible, isUrgent = !errorMessage.isNullOrBlank(), label = "BiometricLockPulse")

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            palette.secondaryColor.copy(alpha = 0.22f),
                            palette.backgroundTint.copy(alpha = 0.96f),
                            Color(0xF802050C)
                        )
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(24.dp)
                .testTag("biometric_hud_lock_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .hudAmbientGlow(
                        glowColor = palette.accentColor,
                        glowAlpha = pulse.glowAlpha * 1.3f,
                        cornerRadius = 20.dp,
                        breathingScale = 1f
                    ),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surfaceTint.copy(alpha = 0.95f)),
                border = BorderStroke(1.5.dp, palette.accentColor.copy(alpha = pulse.borderAlpha))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(palette.accentColor.copy(alpha = 0.14f))
                            .border(2.dp, palette.accentColor.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = "Biometric HUD Security Lock",
                            tint = palette.accentLight,
                            modifier = Modifier.size(46.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "J.A.R.V.I.S // HUD LOCKED",
                        color = palette.accentLight,
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.8.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Biometric verification is required to access HUD telemetry, voice controls, and personal data.",
                        color = JarvisTextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    BiometricCapabilityBadge(capability = capability)

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(JarvisRed.copy(alpha = 0.14f))
                                .border(1.dp, JarvisRed.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                                .testTag("biometric_auth_error_banner"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = JarvisRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMessage,
                                color = JarvisTextPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = onUnlockClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentColor,
                            contentColor = Color(0xFF020710)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("unlock_hud_biometric_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "UNLOCK WITH BIOMETRIC",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    if (capability == BiometricCapabilityStatus.NONE_ENROLLED) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onEnrollClick,
                            border = BorderStroke(1.dp, JarvisAmber),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("enroll_biometrics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = JarvisAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ENROLL FINGERPRINT / FACE",
                                color = JarvisAmber,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = onSignOutClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("biometric_lock_signout_button")
                    ) {
                        Text(
                            text = "SIGN OUT OF ACCOUNT",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Encrypted gate guarding sensitive personal data sections (Neural Memory Core,
 * Chat Transmissions, and Voice Interaction History) behind BiometricPrompt.
 */
@Composable
fun SensitiveDataVaultGate(
    vaultTitle: String,
    vaultDescription: String,
    capability: BiometricCapabilityStatus,
    errorMessage: String?,
    onUnlockVault: () -> Unit,
    onEnrollBiometrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(isActive = true, isUrgent = !errorMessage.isNullOrBlank(), label = "SensitiveVaultPulse")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = JarvisAmber,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 16.dp,
                breathingScale = 1f
            )
            .testTag("sensitive_data_vault_gate"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(1.2.dp, JarvisAmber.copy(alpha = pulse.borderAlpha))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(JarvisAmber.copy(alpha = 0.14f))
                    .border(1.5.dp, JarvisAmber.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Sensitive Data Protected",
                    tint = JarvisAmber,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = vaultTitle,
                color = JarvisAmber,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = vaultDescription,
                color = JarvisTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            BiometricCapabilityBadge(capability = capability)

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage,
                    color = JarvisRed,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("sensitive_vault_error_text")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onUnlockVault,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentColor,
                    contentColor = Color(0xFF020710)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("unlock_sensitive_data_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "AUTHENTICATE TO UNLOCK DATA",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (capability == BiometricCapabilityStatus.NONE_ENROLLED) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onEnrollBiometrics,
                    border = BorderStroke(1.dp, JarvisAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("vault_enroll_biometrics_button")
                ) {
                    Text(
                        text = "ENROLL DEVICE BIOMETRICS",
                        color = JarvisAmber,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * HUD Security Card allowing quick configuration of Biometric HUD Lock &
 * Sensitive Data Vault protection directly from the HUD panel.
 */
@Composable
fun BiometricSecurityHudCard(
    hudLockEnabled: Boolean,
    sensitiveDataLockEnabled: Boolean,
    isSessionVaultUnlocked: Boolean,
    capability: BiometricCapabilityStatus,
    onToggleHudLock: (Boolean) -> Unit,
    onToggleSensitiveDataLock: (Boolean) -> Unit,
    onLockVaultNow: () -> Unit,
    onEnrollBiometrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val isAnyProtectionOn = hudLockEnabled || sensitiveDataLockEnabled
    val accent = if (isAnyProtectionOn) JarvisGreen else palette.accentColor
    val pulse = rememberHudPulseState(isActive = isAnyProtectionOn, label = "BiometricHudCardPulse")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = accent,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("biometric_security_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(1.dp, accent.copy(alpha = pulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isAnyProtectionOn) Icons.Default.VerifiedUser else Icons.Default.Security,
                        contentDescription = "Biometric Security Vault",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "BIOMETRIC SECURITY VAULT",
                            color = palette.accentLight,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (isAnyProtectionOn) {
                                "ACTIVE • FINGERPRINT / FACE / PIN"
                            } else {
                                "STANDBY • ENABLE BIOMETRIC SHIELD"
                            },
                            color = if (isAnyProtectionOn) JarvisGreen else JarvisTextSecondary,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isAnyProtectionOn) {
                    TextButton(
                        onClick = onLockVaultNow,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("hud_lock_vault_now_btn")
                    ) {
                        Icon(
                            imageVector = if (isSessionVaultUnlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = "Lock Vault Now",
                            tint = JarvisAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LOCK NOW",
                            color = JarvisAmber,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            BiometricCapabilityBadge(capability = capability)

            Spacer(modifier = Modifier.height(10.dp))

            // HUD Lock Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(JarvisSurfaceVariant)
                    .border(1.dp, palette.borderTint, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Biometric HUD Lock",
                        color = JarvisTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Require fingerprint/face on launch & resume",
                        color = JarvisTextSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = hudLockEnabled,
                    onCheckedChange = onToggleHudLock,
                    modifier = Modifier.testTag("hud_toggle_biometric_hud_lock"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF040812),
                        checkedTrackColor = palette.accentColor
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Sensitive Data Vault Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(JarvisSurfaceVariant)
                    .border(1.dp, palette.borderTint, RoundedCornerShape(10.dp))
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
                        text = "Guard Memories, Chat Logs & Voice History",
                        color = JarvisTextSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = sensitiveDataLockEnabled,
                    onCheckedChange = onToggleSensitiveDataLock,
                    modifier = Modifier.testTag("hud_toggle_biometric_sensitive_lock"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF040812),
                        checkedTrackColor = JarvisGreen
                    )
                )
            }

            if (capability == BiometricCapabilityStatus.NONE_ENROLLED) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onEnrollBiometrics,
                    border = BorderStroke(1.dp, JarvisAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("card_enroll_biometrics_button")
                ) {
                    Text(
                        text = "ENROLL FINGERPRINT OR FACE UNLOCK",
                        color = JarvisAmber,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun BiometricCapabilityBadge(
    capability: BiometricCapabilityStatus,
    modifier: Modifier = Modifier
) {
    val (color, label) = when (capability) {
        BiometricCapabilityStatus.AVAILABLE -> JarvisGreen to capability.label
        BiometricCapabilityStatus.NONE_ENROLLED -> JarvisAmber to capability.label
        BiometricCapabilityStatus.NO_HARDWARE -> JarvisRed to capability.label
        BiometricCapabilityStatus.UNAVAILABLE -> JarvisAmber to capability.label
        BiometricCapabilityStatus.UNKNOWN -> JarvisTextSecondary to capability.label
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("biometric_capability_badge"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Fingerprint,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label.uppercase(),
            color = color,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}
