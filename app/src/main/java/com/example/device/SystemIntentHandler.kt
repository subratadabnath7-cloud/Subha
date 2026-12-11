package com.example.device

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val INTENT_TAG = "SystemIntentHandler"

data class SystemIntentExecution(
    val id: Long = System.nanoTime(),
    val actionTitle: String,
    val intentAction: String,
    val target: String,
    val succeeded: Boolean,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

enum class SystemPanelType(
    val displayName: String,
    val panelAction: String,
    val fallbackSettingAction: String
) {
    WIFI(
        displayName = "Wi-Fi Panel",
        panelAction = Settings.Panel.ACTION_WIFI,
        fallbackSettingAction = Settings.ACTION_WIFI_SETTINGS
    ),
    INTERNET(
        displayName = "Internet Connectivity Panel",
        panelAction = Settings.Panel.ACTION_INTERNET_CONNECTIVITY,
        fallbackSettingAction = Settings.ACTION_WIRELESS_SETTINGS
    ),
    VOLUME(
        displayName = "Volume Panel",
        panelAction = Settings.Panel.ACTION_VOLUME,
        fallbackSettingAction = Settings.ACTION_SOUND_SETTINGS
    ),
    NFC(
        displayName = "NFC Panel",
        panelAction = Settings.Panel.ACTION_NFC,
        fallbackSettingAction = Settings.ACTION_NFC_SETTINGS
    )
}

/**
 * Modular system-level Android Intent dispatcher for Wi-Fi / Connectivity panels,
 * System Settings, dynamic installed-app launching, Alarm intents, Dialer, and SMS.
 */
class SystemIntentHandler(
    private val context: Context,
    private val intentLauncher: ((Intent) -> Boolean)? = null
) {
    private val _recentExecutions = MutableStateFlow<List<SystemIntentExecution>>(emptyList())
    val recentExecutions: StateFlow<List<SystemIntentExecution>> = _recentExecutions.asStateFlow()

    fun openSystemPanel(
        panelType: SystemPanelType,
        desiredStateHint: Boolean? = null,
        language: String = "en"
    ): SystemIntentExecution {
        val usePanel = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            (intentLauncher != null || canResolveAction(panelType.panelAction))

        val targetAction = if (usePanel) panelType.panelAction else panelType.fallbackSettingAction
        val intent = Intent(targetAction).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launched = dispatchIntent(intent)
        val stateSuffix = when (desiredStateHint) {
            true -> " (toggle ON)"
            false -> " (toggle OFF)"
            null -> ""
        }
        val msg = if (launched) {
            when (panelType) {
                SystemPanelType.WIFI -> when (language) {
                    "hi" -> when (desiredStateHint) {
                        true -> "वाई-फाई चालू करने के लिए त्वरित पैनल खोला जा रहा है।"
                        false -> "वाई-फाई बंद करने के लिए त्वरित पैनल खोला जा रहा है।"
                        null -> "वाई-फाई सेटिंग्स पैनल खोला जा रहा है।"
                    }
                    "bn" -> when (desiredStateHint) {
                        true -> "ওয়াই-ফাই চালু করার জন্য কুইক প্যানেল খোলা হচ্ছে।"
                        false -> "ওয়াই-ফাই বন্ধ করার জন্য কুইক প্যানেল খোলা হচ্ছে।"
                        null -> "ওয়াই-ফাই সেটিংস প্যানেল খোলা হচ্ছে।"
                    }
                    else -> when (desiredStateHint) {
                        true -> "Opening Wi-Fi quick panel to toggle Wi-Fi ON, sir."
                        false -> "Opening Wi-Fi quick panel to toggle Wi-Fi OFF, sir."
                        null -> "Opening ${panelType.displayName}, sir."
                    }
                }
                SystemPanelType.VOLUME -> when (language) {
                    "hi" -> "सिस्टम वॉल्यूम नियंत्रण पैनल खोला जा रहा है।"
                    "bn" -> "সিস্টেম ভলিউম কন্ট্রোল প্যানেল খোলা হচ্ছে।"
                    else -> "Opening system volume control panel, sir."
                }
                else -> "Opening ${panelType.displayName}$stateSuffix"
            }
        } else {
            "Unable to open ${panelType.displayName} on this device."
        }

        return recordExecution(
            actionTitle = "${panelType.displayName}$stateSuffix",
            intentAction = targetAction,
            target = panelType.name,
            succeeded = launched,
            message = msg
        )
    }

    fun openSystemSetting(settingType: SettingType): SystemIntentExecution {
        if (settingType == SettingType.WIFI) {
            return openSystemPanel(SystemPanelType.WIFI)
        }
        val action = when (settingType) {
            SettingType.WIFI -> Settings.ACTION_WIFI_SETTINGS
            SettingType.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            SettingType.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            SettingType.SOUND -> Settings.ACTION_SOUND_SETTINGS
            SettingType.BATTERY -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            SettingType.LOCATION -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            SettingType.AIRPLANE -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            SettingType.SECURITY -> Settings.ACTION_SECURITY_SETTINGS
            SettingType.APPS -> Settings.ACTION_APPLICATION_SETTINGS
        }
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = dispatchIntent(intent)
        val msg = if (launched) {
            "Opening ${settingType.displayName} settings"
        } else {
            "Could not open ${settingType.displayName} settings on this device."
        }
        return recordExecution(
            actionTitle = "${settingType.displayName} Settings",
            intentAction = action,
            target = settingType.name,
            succeeded = launched,
            message = msg
        )
    }

    fun openKnownApp(targetApp: KnownApp): SystemIntentExecution {
        return when (targetApp) {
            KnownApp.CAMERA -> launchCameraIntent()
            KnownApp.SETTINGS -> {
                val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val ok = dispatchIntent(intent)
                recordExecution(
                    actionTitle = "Launch Settings",
                    intentAction = Settings.ACTION_SETTINGS,
                    target = "com.android.settings",
                    succeeded = ok,
                    message = if (ok) "Opening System Settings" else "Failed to open System Settings"
                )
            }
            KnownApp.DIALER -> {
                val intent = Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val ok = dispatchIntent(intent)
                recordExecution(
                    actionTitle = "Launch Phone Dialer",
                    intentAction = Intent.ACTION_DIAL,
                    target = "Phone Dialer",
                    succeeded = ok,
                    message = if (ok) "Opening Phone Dialer" else "Failed to open Phone Dialer"
                )
            }
            KnownApp.WHATSAPP -> launchPackageOrFallback("com.whatsapp", targetApp.displayName)
            KnownApp.YOUTUBE -> launchPackageOrFallback("com.google.android.youtube", targetApp.displayName)
            KnownApp.CHROME -> launchPackageOrCategory("com.android.chrome", Intent.CATEGORY_APP_BROWSER, targetApp.displayName)
            KnownApp.MAPS -> launchMapsIntent()
            KnownApp.GMAIL -> launchPackageOrCategory("com.google.android.gm", Intent.CATEGORY_APP_EMAIL, targetApp.displayName)
            KnownApp.CALCULATOR -> launchPackageOrCategory("com.google.android.calculator", Intent.CATEGORY_APP_CALCULATOR, targetApp.displayName)
            KnownApp.CALENDAR -> launchPackageOrCategory("com.google.android.calendar", Intent.CATEGORY_APP_CALENDAR, targetApp.displayName)
        }
    }

    fun launchAppByName(rawQuery: String, language: String = "en"): SystemIntentExecution {
        val cleaned = rawQuery
            .replace(Regex("(?i)\\b(please|app|application|the|my|for me)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('.', '!', '?', '।')
        val lower = cleaned.lowercase()

        if (cleaned.isBlank()) {
            return recordExecution(
                actionTitle = "Launch App",
                intentAction = Intent.ACTION_MAIN,
                target = "",
                succeeded = false,
                message = "Please specify which app to open, sir."
            )
        }

        // 1. Direct well-known alias routing
        val knownMatch = matchKnownAppAlias(lower)
        if (knownMatch != null) {
            return knownMatch
        }

        // 2. Dynamic Launcher Activity Resolution via PackageManager (exact -> prefix -> contains)
        val pm = context.packageManager
        val launcherQuery = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val candidates = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherQuery, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherQuery, 0)
            }
        } catch (e: Exception) {
            Log.w(INTENT_TAG, "Launcher query failed: ${e.message}")
            emptyList()
        }

        val bestMatch = candidates.firstOrNull {
            it.loadLabel(pm).toString().trim().equals(lower, ignoreCase = true)
        } ?: candidates.firstOrNull {
            it.loadLabel(pm).toString().trim().lowercase().startsWith(lower)
        } ?: candidates.firstOrNull {
            val label = it.loadLabel(pm).toString().trim().lowercase()
            label.contains(lower) || it.activityInfo.packageName.lowercase().contains(lower)
        }

        if (bestMatch != null) {
            val pkg = bestMatch.activityInfo.packageName
            val cls = bestMatch.activityInfo.name
            val label = bestMatch.loadLabel(pm).toString().ifBlank { cleaned }
            val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } ?: Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(pkg, cls)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val ok = dispatchIntent(launchIntent)
            val msg = if (ok) {
                localizedLaunchMessage(label, language)
            } else {
                "Failed to launch $label"
            }
            return recordExecution(
                actionTitle = "Launch $label",
                intentAction = launchIntent.action ?: Intent.ACTION_MAIN,
                target = pkg,
                succeeded = ok,
                message = msg
            )
        }

        // 3. No installed app matched
        val notFoundMsg = when (language) {
            "hi" -> "'$cleaned' ऐप इस डिवाइस पर इंस्टॉल नहीं मिला।"
            "bn" -> "'$cleaned' অ্যাপটি এই ডিভাইসে ইনস্টল করা নেই।"
            else -> "Could not find an installed app matching \"$cleaned\", sir."
        }
        return recordExecution(
            actionTitle = "Launch $cleaned",
            intentAction = Intent.ACTION_MAIN,
            target = cleaned,
            succeeded = false,
            message = notFoundMsg
        )
    }

    fun setAlarm(hour24: Int, minute: Int, label: String = "JARVIS Alarm"): SystemIntentExecution {
        val safeHour = hour24.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, safeHour)
            putExtra(AlarmClock.EXTRA_MINUTES, safeMin)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = dispatchIntent(intent)
        val formattedTime = String.format("%02d:%02d", safeHour, safeMin)
        val msg = if (ok) {
            "Configuring system alarm for $formattedTime."
        } else {
            "Alarm app unavailable for $formattedTime."
        }
        return recordExecution(
            actionTitle = "Set Alarm $formattedTime",
            intentAction = AlarmClock.ACTION_SET_ALARM,
            target = formattedTime,
            succeeded = ok,
            message = msg
        )
    }

    fun setTimer(
        seconds: Int = 300,
        label: String = "JARVIS Timer",
        skipUi: Boolean = false
    ): SystemIntentExecution {
        val safeSeconds = seconds.coerceIn(1, 86_400)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, skipUi)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = dispatchIntent(intent)
        val durationLabel = if (safeSeconds >= 60 && safeSeconds % 60 == 0) {
            "${safeSeconds / 60} min"
        } else {
            "${safeSeconds}s"
        }
        val msg = if (ok) {
            "Countdown timer set for $durationLabel."
        } else {
            "System timer app unavailable for $durationLabel."
        }
        return recordExecution(
            actionTitle = "Set Timer $durationLabel",
            intentAction = AlarmClock.ACTION_SET_TIMER,
            target = durationLabel,
            succeeded = ok,
            message = msg
        )
    }

    fun initiateDialer(cleanNumber: String, contactName: String? = null): SystemIntentExecution {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNumber")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = dispatchIntent(intent)
        val targetLabel = if (!contactName.isNullOrBlank()) "$contactName ($cleanNumber)" else cleanNumber
        val msg = if (ok) "Initiating dialer for $targetLabel" else "Could not initiate call for $targetLabel"
        return recordExecution(
            actionTitle = "Dial $targetLabel",
            intentAction = Intent.ACTION_DIAL,
            target = cleanNumber,
            succeeded = ok,
            message = msg
        )
    }

    fun initiateSmsComposer(cleanNumber: String, message: String, contactName: String? = null): SystemIntentExecution {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(cleanNumber)}")).apply {
            if (message.isNotBlank()) {
                putExtra("sms_body", message)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = dispatchIntent(intent)
        val targetLabel = if (!contactName.isNullOrBlank()) "$contactName ($cleanNumber)" else cleanNumber
        val msg = if (ok) {
            if (message.isNotBlank()) "Opening message composer for $targetLabel: \"$message\""
            else "Opening message composer for $targetLabel"
        } else {
            "Could not open messaging app"
        }
        return recordExecution(
            actionTitle = "Message $targetLabel",
            intentAction = Intent.ACTION_SENDTO,
            target = cleanNumber,
            succeeded = ok,
            message = msg
        )
    }

    private fun matchKnownAppAlias(lower: String): SystemIntentExecution? {
        return when {
            lower == "youtube" || lower.contains("youtube") || lower.contains("यूट्यूब") || lower.contains("ইউটিউব") ->
                openKnownApp(KnownApp.YOUTUBE)
            lower == "whatsapp" || lower.contains("whatsapp") || lower.contains("व्हाट्सएप") || lower.contains("হোয়াটসঅ্যাপ") ->
                openKnownApp(KnownApp.WHATSAPP)
            lower == "camera" || lower.contains("camera") || lower.contains("कैमरा") || lower.contains("ক্যামেরা") ->
                openKnownApp(KnownApp.CAMERA)
            lower == "settings" || lower.contains("system settings") || lower == "setting" || lower.contains("सेटिंग") || lower.contains("সেটিংস") ->
                openKnownApp(KnownApp.SETTINGS)
            lower == "chrome" || lower.contains("chrome") || lower.contains("browser") || lower.contains("क्रोम") || lower.contains("ক্রোম") ->
                openKnownApp(KnownApp.CHROME)
            lower == "maps" || lower.contains("google maps") || lower == "map" || lower.contains("मैप्स") || lower.contains("ম্যাপস") ->
                openKnownApp(KnownApp.MAPS)
            lower == "gmail" || lower.contains("gmail") || lower == "email" || lower == "mail" || lower.contains("जीमेल") || lower.contains("জিমেইল") ->
                openKnownApp(KnownApp.GMAIL)
            lower == "calculator" || lower.contains("calculator") || lower.contains("कैलकुलेटर") || lower.contains("ক্যালকুলেটর") ->
                openKnownApp(KnownApp.CALCULATOR)
            lower == "calendar" || lower.contains("calendar") || lower.contains("कैलेंडर") || lower.contains("ক্যালেন্ডার") ->
                openKnownApp(KnownApp.CALENDAR)
            lower == "dialer" || lower == "phone" || lower == "phone app" || lower.contains("डायलर") || lower.contains("ডায়লার") ->
                openKnownApp(KnownApp.DIALER)
            lower == "spotify" || lower.contains("spotify") || lower == "music" || lower.contains("स्पॉटिफाई") || lower.contains("স্পটিফাই") ->
                launchPackageOrCategory("com.spotify.music", Intent.CATEGORY_APP_MUSIC, "Spotify")
            lower == "telegram" || lower.contains("telegram") || lower.contains("टेलीग्राम") || lower.contains("টেলিগ্রাম") ->
                launchPackageOrFallback("org.telegram.messenger", "Telegram")
            lower == "instagram" || lower.contains("instagram") || lower.contains("इंस्टाग्राम") || lower.contains("ইনস্টাগ্রাম") ->
                launchPackageOrFallback("com.instagram.android", "Instagram")
            lower == "photos" || lower == "gallery" || lower.contains("गैलरी") || lower.contains("গ্যালারি") ->
                launchPackageOrCategory("com.google.android.apps.photos", Intent.CATEGORY_APP_GALLERY, "Photos")
            lower == "clock" || lower == "alarm" || lower == "alarms" || lower.contains("अलार्म") || lower.contains("অ্যালার্ম") -> {
                val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val ok = dispatchIntent(intent)
                recordExecution(
                    actionTitle = "Launch Clock / Alarms",
                    intentAction = AlarmClock.ACTION_SHOW_ALARMS,
                    target = "Clock",
                    succeeded = ok,
                    message = if (ok) "Opening Clock & Alarms" else "Clock app unavailable"
                )
            }
            lower == "messages" || lower == "sms" || lower == "messaging" ->
                launchCategoryIntent(Intent.CATEGORY_APP_MESSAGING, "Messages")
            else -> null
        }
    }

    private fun launchMapsIntent(): SystemIntentExecution {
        val pm = context.packageManager
        val directIntent = pm.getLaunchIntentForPackage("com.google.android.apps.maps")
        if (directIntent != null) {
            directIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = dispatchIntent(directIntent)
            return recordExecution(
                actionTitle = "Launch Maps",
                intentAction = directIntent.action ?: Intent.ACTION_MAIN,
                target = "com.google.android.apps.maps",
                succeeded = ok,
                message = if (ok) "Opening Maps navigation, sir." else "Failed to open Maps."
            )
        }

        val categoryIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intentLauncher != null || canResolveIntent(categoryIntent)) {
            val ok = dispatchIntent(categoryIntent)
            if (ok) {
                return recordExecution(
                    actionTitle = "Launch Maps",
                    intentAction = Intent.ACTION_MAIN,
                    target = Intent.CATEGORY_APP_MAPS,
                    succeeded = true,
                    message = "Opening Maps navigation, sir."
                )
            }
        }

        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val geoOk = dispatchIntent(geoIntent)
        if (geoOk) {
            return recordExecution(
                actionTitle = "Launch Maps",
                intentAction = Intent.ACTION_VIEW,
                target = "geo:0,0",
                succeeded = true,
                message = "Opening Maps view, sir."
            )
        }

        return launchPlayStoreFallback("com.google.android.apps.maps", "Maps")
    }

    private fun launchCameraIntent(): SystemIntentExecution {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = dispatchIntent(intent)
        return recordExecution(
            actionTitle = "Launch Camera",
            intentAction = MediaStore.ACTION_IMAGE_CAPTURE,
            target = "Camera",
            succeeded = ok,
            message = if (ok) "Opening Camera application" else "Camera intent could not be launched"
        )
    }

    private fun launchPackageOrCategory(
        packageName: String,
        appCategory: String,
        displayName: String
    ): SystemIntentExecution {
        val pm = context.packageManager
        val directIntent = pm.getLaunchIntentForPackage(packageName)
        if (directIntent != null) {
            directIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = dispatchIntent(directIntent)
            return recordExecution(
                actionTitle = "Launch $displayName",
                intentAction = directIntent.action ?: Intent.ACTION_MAIN,
                target = packageName,
                succeeded = ok,
                message = if (ok) "Launching $displayName" else "Failed to launch $displayName"
            )
        }

        val categoryIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, appCategory).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intentLauncher != null || canResolveIntent(categoryIntent)) {
            val ok = dispatchIntent(categoryIntent)
            if (ok) {
                return recordExecution(
                    actionTitle = "Launch $displayName",
                    intentAction = Intent.ACTION_MAIN,
                    target = appCategory,
                    succeeded = true,
                    message = "Launching $displayName"
                )
            }
        }
        return launchPlayStoreFallback(packageName, displayName)
    }

    private fun launchCategoryIntent(appCategory: String, displayName: String): SystemIntentExecution {
        val categoryIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, appCategory).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = dispatchIntent(categoryIntent)
        return recordExecution(
            actionTitle = "Launch $displayName",
            intentAction = Intent.ACTION_MAIN,
            target = appCategory,
            succeeded = ok,
            message = if (ok) "Launching $displayName" else "$displayName app not available"
        )
    }

    private fun launchPackageOrFallback(packageName: String, displayName: String): SystemIntentExecution {
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = dispatchIntent(launchIntent)
            return recordExecution(
                actionTitle = "Launch $displayName",
                intentAction = launchIntent.action ?: Intent.ACTION_MAIN,
                target = packageName,
                succeeded = ok,
                message = if (ok) "Launching $displayName" else "Failed to launch $displayName"
            )
        }
        return launchPlayStoreFallback(packageName, displayName)
    }

    private fun launchPlayStoreFallback(packageName: String, displayName: String): SystemIntentExecution {
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = dispatchIntent(marketIntent)
        val msg = if (ok) {
            "$displayName is not installed. Opening store."
        } else {
            "$displayName is not installed on this device."
        }
        return recordExecution(
            actionTitle = "Store Lookup: $displayName",
            intentAction = Intent.ACTION_VIEW,
            target = packageName,
            succeeded = ok,
            message = msg
        )
    }

    private fun localizedLaunchMessage(appLabel: String, language: String): String = when (language) {
        "hi" -> "$appLabel खोला जा रहा है, सर।"
        "bn" -> "$appLabel খোলা হচ্ছে, স্যার।"
        else -> "Launching $appLabel, sir."
    }

    private fun canResolveAction(action: String): Boolean {
        return canResolveIntent(Intent(action))
    }

    private fun canResolveIntent(intent: Intent): Boolean {
        return try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())) != null
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun dispatchIntent(intent: Intent): Boolean {
        return try {
            if (intentLauncher != null) {
                intentLauncher.invoke(intent)
            } else {
                context.startActivity(intent)
                true
            }
        } catch (e: Exception) {
            Log.w(INTENT_TAG, "Failed to start intent ${intent.action}: ${e.message}")
            false
        }
    }

    private fun recordExecution(
        actionTitle: String,
        intentAction: String,
        target: String,
        succeeded: Boolean,
        message: String
    ): SystemIntentExecution {
        val execution = SystemIntentExecution(
            actionTitle = actionTitle,
            intentAction = intentAction,
            target = target,
            succeeded = succeeded,
            message = message
        )
        _recentExecutions.value = (listOf(execution) + _recentExecutions.value).take(12)
        return execution
    }
}
