package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.HudThemeStyle
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary

/**
 * Futuristic segmented theme switcher letting users toggle cleanly between
 * 'Classic Blue' (Iron Man style) and 'Stealth Mode' (dark gray / crimson red)
 * for the JARVIS HUD interface.
 */
@Composable
fun HudThemeModeSwitcher(
    currentTheme: HudThemeStyle,
    onSelectTheme: (HudThemeStyle) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val isClassicSelected = currentTheme.isClassicBlueMode
    val isStealthSelected = currentTheme.isStealthMode

    val containerBorder by animateColorAsState(
        targetValue = currentTheme.accentColor.copy(alpha = 0.55f),
        animationSpec = tween(260),
        label = "SwitcherContainerBorder"
    )
    val containerSurface by animateColorAsState(
        targetValue = currentTheme.surfaceTint.copy(alpha = 0.92f),
        animationSpec = tween(260),
        label = "SwitcherContainerSurface"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(containerSurface)
            .border(1.dp, containerBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 4.dp else 8.dp)
            .testTag("hud_theme_switcher")
    ) {
        if (!compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HUD VISUAL MODE",
                    color = currentTheme.accentLight,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = currentTheme.displayName.uppercase(),
                    color = currentTheme.accentColor,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(currentTheme.backgroundTint.copy(alpha = 0.85f))
                .border(1.dp, currentTheme.borderTint, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThemeModeOptionPill(
                title = "Classic Blue",
                subtitle = "Iron Man HUD",
                style = HudThemeStyle.CLASSIC_BLUE,
                isSelected = isClassicSelected,
                icon = Icons.Default.Bolt,
                onClick = { onSelectTheme(HudThemeStyle.CLASSIC_BLUE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("theme_switch_classic_blue")
            )

            ThemeModeOptionPill(
                title = "Stealth Mode",
                subtitle = "Dark Gray / Red",
                style = HudThemeStyle.STEALTH_MODE,
                isSelected = isStealthSelected,
                icon = Icons.Default.Shield,
                onClick = { onSelectTheme(HudThemeStyle.STEALTH_MODE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("theme_switch_stealth_mode")
            )
        }
    }
}

@Composable
private fun ThemeModeOptionPill(
    title: String,
    subtitle: String,
    style: HudThemeStyle,
    isSelected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) style.accentColor.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(220),
        label = "OptionBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) style.accentColor else style.borderTint.copy(alpha = 0.38f),
        animationSpec = tween(220),
        label = "OptionBorder"
    )

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(width = if (isSelected) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    if (isSelected) style.accentColor.copy(alpha = 0.28f)
                    else style.surfaceVariantTint
                )
                .border(1.dp, style.accentColor.copy(alpha = if (isSelected) 0.9f else 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "$title Icon",
                tint = style.accentColor,
                modifier = Modifier.size(14.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isSelected) style.accentLight else JarvisTextPrimary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = if (isSelected) style.accentColor else JarvisTextSecondary,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
