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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.device.ContactCommandType
import com.example.device.ContactMatch
import com.example.ui.PendingContactCommand
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette

/**
 * Interactive HUD card handling READ_CONTACTS permission prompts and multi-match contact disambiguation
 * when Jarvis processes a voice or text call/message command by contact name.
 */
@Composable
fun PendingContactCommandBanner(
    pendingCommand: PendingContactCommand,
    onRequestContactsPermission: () -> Unit,
    onSelectCandidate: (ContactMatch) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(isActive = true, isUrgent = true, label = "PendingContactPulse")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = JarvisAmber,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("pending_contact_command_banner"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(1.dp, JarvisAmber.copy(alpha = pulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Contacts,
                        contentDescription = "Contacts Action",
                        tint = JarvisAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (pendingCommand) {
                            is PendingContactCommand.PermissionRequired -> stringResource(R.string.contacts_permission_title).uppercase()
                            is PendingContactCommand.DisambiguationRequired -> "SELECT CONTACT FOR ${pendingCommand.actionType.label.uppercase()}"
                        },
                        color = JarvisAmber,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dismiss_pending_contact_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss Contacts Prompt",
                        tint = JarvisTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            when (pendingCommand) {
                is PendingContactCommand.PermissionRequired -> {
                    val actionSummary = when (pendingCommand.actionType) {
                        ContactCommandType.CALL -> "Pending: Call \"${pendingCommand.contactName}\""
                        ContactCommandType.MESSAGE -> if (pendingCommand.messageBody.isNotBlank()) {
                            "Pending: Message \"${pendingCommand.contactName}\" (\"${pendingCommand.messageBody}\")"
                        } else {
                            "Pending: Message \"${pendingCommand.contactName}\""
                        }
                    }
                    Text(
                        text = stringResource(R.string.contacts_permission_rationale),
                        color = JarvisTextPrimary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = actionSummary,
                        color = palette.accentLight,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRequestContactsPermission,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisAmber,
                                contentColor = Color(0xFF060A14)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("grant_contacts_permission_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Contacts,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.contacts_permission_grant),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                is PendingContactCommand.DisambiguationRequired -> {
                    Text(
                        text = "Multiple contacts match \"${pendingCommand.query}\". Tap one to ${pendingCommand.actionType.label.lowercase()}:",
                        color = JarvisTextPrimary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        pendingCommand.candidates.forEachIndexed { idx, candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surfaceVariantTint)
                                    .border(1.dp, palette.accentColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .clickable { onSelectCandidate(candidate) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("contact_candidate_$idx"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = palette.accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = candidate.displayName,
                                            color = JarvisTextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = candidate.phoneNumber,
                                            color = JarvisTextSecondary,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (pendingCommand.actionType == ContactCommandType.CALL) {
                                        Icons.Default.Call
                                    } else {
                                        Icons.AutoMirrored.Filled.Message
                                    },
                                    contentDescription = "${pendingCommand.actionType.label} ${candidate.displayName}",
                                    tint = JarvisGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact HUD Communications & Contacts Link card showing READ_CONTACTS permission state
 * and letting the user grant access proactively or issue quick call/message voice prompts.
 */
@Composable
fun ContactsLinkStatusCard(
    hasContactsPermission: Boolean,
    onRequestPermission: () -> Unit,
    onQuickVoiceSample: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(isActive = hasContactsPermission, label = "ContactsLinkPulse")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = if (hasContactsPermission) JarvisGreen else palette.accentColor,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("contacts_link_status_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceTint),
        border = BorderStroke(
            1.dp,
            (if (hasContactsPermission) JarvisGreen else palette.accentColor).copy(alpha = pulse.borderAlpha)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Contacts,
                        contentDescription = "Voice Contacts Link",
                        tint = if (hasContactsPermission) JarvisGreen else palette.accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "VOICE COMMS & CONTACTS",
                            color = palette.accentLight,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (hasContactsPermission) {
                                "Say \"Call <name>\" or \"Message <name> ...\""
                            } else {
                                "Enable READ_CONTACTS to call or text contacts by name"
                            },
                            color = JarvisTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }

                if (hasContactsPermission) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(JarvisGreen.copy(alpha = 0.14f))
                            .border(1.dp, JarvisGreen.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("contacts_permission_granted_badge")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Contacts Permission Granted",
                            tint = JarvisGreen,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LINKED",
                            color = JarvisGreen,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, palette.accentColor),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("hud_enable_contacts_button")
                    ) {
                        Text(
                            text = "ALLOW CONTACTS",
                            color = palette.accentLight,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (hasContactsPermission) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceVariantTint)
                            .border(1.dp, palette.borderTint, RoundedCornerShape(8.dp))
                            .clickable { onQuickVoiceSample("Call Mom") }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("quick_call_mom_chip"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = null,
                                tint = JarvisGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Call Mom",
                                color = JarvisTextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceVariantTint)
                            .border(1.dp, palette.borderTint, RoundedCornerShape(8.dp))
                            .clickable { onQuickVoiceSample("Message Mom I will call shortly") }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("quick_message_mom_chip"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Message,
                                contentDescription = null,
                                tint = palette.accentLight,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Message Mom",
                                color = JarvisTextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
