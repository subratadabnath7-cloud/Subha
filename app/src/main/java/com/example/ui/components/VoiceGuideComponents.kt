package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisBlue
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisDarkBackground
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.voice.JarvisTtsManager
import com.example.voice.VoiceProfile

data class VoiceCommandExample(
    val english: String,
    val hindi: String,
    val bengali: String,
    val category: String,
    val description: String
)

val VOICE_COMMAND_EXAMPLES = listOf(
    VoiceCommandExample(
        english = "Turn on flashlight",
        hindi = "टॉर्च चालू करो",
        bengali = "টর্চ জ্বালাও",
        category = "Hardware & Torch",
        description = "Instant offline hardware flash engagement"
    ),
    VoiceCommandExample(
        english = "Turn off flashlight",
        hindi = "टॉर्च बंद करो",
        bengali = "টর্চ বন্ধ করো",
        category = "Hardware & Torch",
        description = "Disengage torch LED"
    ),
    VoiceCommandExample(
        english = "What's my battery percentage?",
        hindi = "बैटरी कितनी है?",
        bengali = "ব্যাটারি কত শতাংশ আছে?",
        category = "Battery & Power",
        description = "Live battery level and charging telemetry"
    ),
    VoiceCommandExample(
        english = "Start focus timer for 25 minutes",
        hindi = "25 मिनट का पोमोडोरो टाइमर लगाओ",
        bengali = "২৫ মিনিটের ফোকাস টাইমার শুরু করো",
        category = "Pomodoro & Focus",
        description = "Begins Pomodoro interval and silences notifications"
    ),
    VoiceCommandExample(
        english = "Stop focus timer",
        hindi = "पोमोडोरो बंद करो",
        bengali = "পোমোডোরো বন্ধ করো",
        category = "Pomodoro & Focus",
        description = "Resets focus session and restores notifications"
    ),
    VoiceCommandExample(
        english = "Add goal complete Android build",
        hindi = "नया लक्ष्य: एंड्रॉइड बिल्ड पूरा करना",
        bengali = "নতুন লক্ষ্য: অ্যান্ড্রয়েড প্রজেক্ট সম্পন্ন করা",
        category = "Daily Objectives",
        description = "Logs new objective into Room database"
    ),
    VoiceCommandExample(
        english = "Remember that I am a software engineer",
        hindi = "याद रखो कि मैं एक सॉफ्टवेयर इंजीनियर हूँ",
        bengali = "মনে রাখো আমি একজন সফটওয়্যার ইঞ্জিনিয়ার",
        category = "Long-Term Memory",
        description = "Saves persistent memory to Cloud Firestore"
    ),
    VoiceCommandExample(
        english = "Who is Subrata Nath?",
        hindi = "सुब्रता नाथ कौन है?",
        bengali = "সুব্রত নাথ কে?",
        category = "Identity & Creator",
        description = "Creator identity recognition from Dharmanagar, Tripura"
    ),
    VoiceCommandExample(
        english = "Open YouTube",
        hindi = "यूट्यूब खोलो",
        bengali = "ইউটিউব খোলো",
        category = "App Launcher",
        description = "Direct application dispatch"
    ),
    VoiceCommandExample(
        english = "Open Camera",
        hindi = "कैमरा खोलो",
        bengali = "ক্যামেরা খোলো",
        category = "App Launcher",
        description = "Launches default camera sensor capture"
    ),
    VoiceCommandExample(
        english = "Increase volume / Mute",
        hindi = "आवाज बढ़ाओ / म्यूट करो",
        bengali = "ভলিউম বাড়াও / মিউট করো",
        category = "Audio Telemetry",
        description = "Hardware media stream control"
    ),
    VoiceCommandExample(
        english = "Search the web for Quantum Computing",
        hindi = "इंटरनेट पर खोजो क्वांटम कंप्यूटिंग",
        bengali = "ইন্টারনেটে খোঁজ করো কোয়ান্টাম কম্পিউটিং",
        category = "Web Intelligence",
        description = "Live DuckDuckGo query with AI synthesis"
    )
)

@Composable
fun VoiceCommandsGuideDialog(
    selectedLanguage: String,
    onDismiss: () -> Unit,
    onExecuteCommand: (String) -> Unit
) {
    var selectedTab by remember {
        mutableIntStateOf(
            when (selectedLanguage) {
                "hi" -> 1
                "bn" -> 2
                else -> 0
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, JarvisCyan, RoundedCornerShape(20.dp)),
            color = JarvisDarkBackground
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(JarvisCyan.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = JarvisCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "VOICE PROTOCOLS MANUAL",
                                color = JarvisCyanLight,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Multilingual Offline & Online Triggers",
                                color = JarvisTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_guide_button")) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = JarvisTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Language Selector Tabs
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = JarvisSurface,
                    contentColor = JarvisCyan,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = JarvisCyan
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("English", fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("हिंदी (Hindi)", fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("বাংলা (Bengali)", fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable List of Voice Commands
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(VOICE_COMMAND_EXAMPLES) { cmd ->
                        val activeCommandText = when (selectedTab) {
                            1 -> cmd.hindi
                            2 -> cmd.bengali
                            else -> cmd.english
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onExecuteCommand(activeCommandText)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisSurfaceBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(14.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cmd.category.uppercase(),
                                        color = JarvisCyanLight,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "\"$activeCommandText\"",
                                        color = JarvisTextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = cmd.description,
                                        color = JarvisTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(JarvisCyan.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Run Command",
                                        tint = JarvisCyan,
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
}

@Composable
fun VoicePersonalityDialog(
    currentProfile: VoiceProfile,
    customPitch: Float,
    customRate: Float,
    selectedLanguage: String,
    onSelectProfile: (VoiceProfile) -> Unit,
    onPitchChange: (Float) -> Unit,
    onRateChange: (Float) -> Unit,
    onPreview: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.82f)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, JarvisCyan, RoundedCornerShape(20.dp)),
            color = JarvisDarkBackground
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(JarvisAmber.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = null,
                                tint = JarvisAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "VOICE SYNTHESIS MATRIX",
                                color = JarvisTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Synthetic Personality Profiles & Pitch Tuning",
                                color = JarvisTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_personality_button")) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = JarvisTextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "SELECT AI VOICE ARCHETYPE:",
                    color = JarvisCyanLight,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Profile options
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    JarvisTtsManager.PROFILES.forEach { profile ->
                        val isSelected = currentProfile.id == profile.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectProfile(profile) }
                                .testTag("voice_profile_${profile.id.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) JarvisSurfaceVariant else JarvisSurface
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) JarvisCyan else JarvisSurfaceBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        color = if (isSelected) JarvisCyanLight else JarvisTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = profile.description,
                                        color = JarvisTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(JarvisCyan)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Pitch & Speech Rate Sliders
                Text(
                    text = "FINE-TUNING: PITCH (${String.format("%.2f", customPitch)}x)",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Slider(
                    value = customPitch,
                    onValueChange = onPitchChange,
                    valueRange = 0.6f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = JarvisCyan,
                        activeTrackColor = JarvisCyan,
                        inactiveTrackColor = JarvisSurfaceBorder
                    )
                )

                Text(
                    text = "FINE-TUNING: SPEED (${String.format("%.2f", customRate)}x)",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Slider(
                    value = customRate,
                    onValueChange = onRateChange,
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(
                        thumbColor = JarvisAmber,
                        activeTrackColor = JarvisAmber,
                        inactiveTrackColor = JarvisSurfaceBorder
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Voice Preview Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(JarvisCyan)
                        .clickable { onPreview() }
                        .padding(vertical = 12.dp)
                        .testTag("preview_voice_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = null,
                            tint = Color(0xFF001F24),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (selectedLanguage) {
                                "hi" -> "वॉयस प्रीव्यू सुनें (हिंदी)"
                                "bn" -> "ভয়েস প্রিভিউ শুনুন (বাংলা)"
                                else -> "TEST VOICE TRANSMISSION"
                            },
                            color = Color(0xFF001F24),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}
