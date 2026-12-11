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
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.device.MediaPlaybackState
import com.example.device.VolumeDirection
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalHudPalette
import kotlin.math.roundToInt

/**
 * Hands-free Media Playback Control deck inside the JARVIS HUD for controlling music & podcasts
 * (Play/Pause, Skip Previous, Skip Next, Mute/Unmute, and STREAM_MUSIC volume levels).
 */
@Composable
fun MediaPlaybackControlCard(
    mediaState: MediaPlaybackState,
    onPlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onVolumeDirection: (VolumeDirection) -> Unit,
    onVolumeExact: (Int) -> Unit = {},
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val pulse = rememberHudPulseState(
        isActive = mediaState.isPlaying,
        label = "MediaDeckPulse"
    )
    val accent = if (mediaState.isPlaying) JarvisGreen else palette.accentColor
    val maxVol = mediaState.maxVolume.coerceAtLeast(1)
    val clampedVol = mediaState.currentVolume.coerceIn(0, maxVol)
    val volPercent = ((clampedVol.toFloat() / maxVol.toFloat()) * 100f).roundToInt()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = accent,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("media_playback_control_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = palette.surfaceTint.copy(alpha = if (compact) 0.78f else 0.94f)
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = pulse.borderAlpha))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 14.dp)
        ) {
            // Header Row: Deck Title & Live Status Badge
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
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = palette.accentLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "MEDIA PLAYBACK DECK",
                            color = palette.accentLight,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = mediaState.lastAction,
                            color = JarvisTextSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("media_deck_status_badge")
                ) {
                    Text(
                        text = if (mediaState.isPlaying) "ACTIVE STREAM" else "STANDBY",
                        color = accent,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 8.dp else 12.dp))

            // Primary Transport Controls Row: Skip Previous, Play/Pause, Skip Next
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(palette.surfaceVariantTint)
                        .border(1.dp, palette.accentColor.copy(alpha = 0.45f), CircleShape)
                        .testTag("media_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Skip to previous track",
                        tint = palette.accentLight,
                        modifier = Modifier.size(26.dp)
                    )
                }

                FilledIconButton(
                    onClick = onPlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = accent,
                        contentColor = Color(0xFF00141A)
                    ),
                    modifier = Modifier
                        .size(56.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("media_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (mediaState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (mediaState.isPlaying) "Pause media playback" else "Play media playback",
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(palette.surfaceVariantTint)
                        .border(1.dp, palette.accentColor.copy(alpha = 0.45f), CircleShape)
                        .testTag("media_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Skip to next track",
                        tint = palette.accentLight,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 8.dp else 12.dp))

            // Volume Control Strip: Mute/Unmute, Vol -, Slider, Vol +, Readout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceVariantTint.copy(alpha = 0.72f))
                    .border(1.dp, palette.borderTint, RoundedCornerShape(12.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        onVolumeDirection(
                            if (mediaState.isMuted) VolumeDirection.UNMUTE else VolumeDirection.MUTE
                        )
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("media_mute_button")
                ) {
                    Icon(
                        imageVector = if (mediaState.isMuted) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = if (mediaState.isMuted) "Unmute media volume" else "Mute media volume",
                        tint = if (mediaState.isMuted) JarvisRed else JarvisAmber,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = { onVolumeDirection(VolumeDirection.DOWN) },
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("media_vol_down_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                        contentDescription = "Decrease media volume",
                        tint = palette.accentLight,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Slider(
                    value = clampedVol.toFloat(),
                    onValueChange = { raw ->
                        onVolumeExact(raw.roundToInt())
                    },
                    valueRange = 0f..maxVol.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accentLight,
                        activeTrackColor = palette.accentColor,
                        inactiveTrackColor = palette.borderTint
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "Media volume slider, $volPercent percent"
                        }
                        .testTag("media_volume_slider")
                )

                IconButton(
                    onClick = { onVolumeDirection(VolumeDirection.UP) },
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("media_vol_up_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Increase media volume",
                        tint = palette.accentLight,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = if (mediaState.isMuted) "MUTE" else "$clampedVol/$maxVol",
                    color = if (mediaState.isMuted) JarvisRed else JarvisTextPrimary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .testTag("media_volume_readout")
                )
            }
        }
    }
}
