package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        OfflineCommandEntity::class,
        DictionaryMappingEntity::class,
        DailyGoalEntity::class,
        UserPreferenceEntity::class,
        VoiceCommandHistoryEntity::class,
        StockPriceAlertEntity::class,
        CachedMarketDataEntity::class,
        ConversationTurnEntity::class,
        LongTermMemoryEntity::class,
        SmartDeviceEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class JarvisRoomDatabase : RoomDatabase() {
    abstract fun offlineCommandDao(): OfflineCommandDao
    abstract fun dictionaryMappingDao(): DictionaryMappingDao
    abstract fun dailyGoalDao(): DailyGoalDao
    abstract fun userPreferenceDao(): UserPreferenceDao
    abstract fun voiceCommandHistoryDao(): VoiceCommandHistoryDao
    abstract fun stockPriceAlertDao(): StockPriceAlertDao
    abstract fun cachedMarketDataDao(): CachedMarketDataDao
    abstract fun conversationHistoryDao(): ConversationHistoryDao
    abstract fun longTermMemoryDao(): LongTermMemoryDao
    abstract fun smartDeviceDao(): SmartDeviceDao

    companion object {
        @Volatile
        private var INSTANCE: JarvisRoomDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `voice_command_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `commandText` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `actionCategory` TEXT NOT NULL,
                        `responseSummary` TEXT NOT NULL,
                        `executedCount` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `executedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_price_alerts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `symbol` TEXT NOT NULL,
                        `thresholdPrice` REAL NOT NULL,
                        `direction` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `hasTriggered` INTEGER NOT NULL,
                        `lastTriggeredPrice` REAL,
                        `lastTriggeredAt` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_market_data` (
                        `symbol` TEXT NOT NULL,
                        `companyName` TEXT NOT NULL,
                        `exchange` TEXT NOT NULL,
                        `currentPrice` REAL NOT NULL,
                        `change` REAL NOT NULL,
                        `changePercent` REAL NOT NULL,
                        `openPrice` REAL NOT NULL,
                        `highPrice` REAL NOT NULL,
                        `lowPrice` REAL NOT NULL,
                        `previousClose` REAL NOT NULL,
                        `volume` INTEGER NOT NULL,
                        `marketCap` INTEGER NOT NULL,
                        `peRatio` REAL,
                        `week52High` REAL NOT NULL,
                        `week52Low` REAL NOT NULL,
                        `currency` TEXT NOT NULL,
                        `priceTimestamp` INTEGER NOT NULL,
                        `historicalClosesSerialized` TEXT NOT NULL,
                        `feedMode` TEXT NOT NULL,
                        `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`symbol`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `conversation_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `commandType` TEXT NOT NULL,
                        `isImportantMemory` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `long_term_memories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `cloudMemoryId` TEXT NOT NULL,
                        `memoryKey` TEXT NOT NULL,
                        `fact` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `importanceScore` INTEGER NOT NULL,
                        `language` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `smart_devices` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `room` TEXT NOT NULL,
                        `deviceType` TEXT NOT NULL,
                        `protocol` TEXT NOT NULL,
                        `commandTopic` TEXT NOT NULL,
                        `stateTopic` TEXT NOT NULL,
                        `payloadFormat` TEXT NOT NULL,
                        `powerOn` INTEGER NOT NULL,
                        `brightnessPercent` INTEGER NOT NULL,
                        `targetTempC` REAL NOT NULL,
                        `currentTempC` REAL NOT NULL,
                        `thermostatMode` TEXT NOT NULL,
                        `locked` INTEGER NOT NULL,
                        `online` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): JarvisRoomDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    JarvisRoomDatabase::class.java,
                    "jarvis_offline_core.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        seedInitialData(database)
                    }
                }
            }
        }

        suspend fun seedInitialData(database: JarvisRoomDatabase) {
            val commandDao = database.offlineCommandDao()
            val dictDao = database.dictionaryMappingDao()
            val prefDao = database.userPreferenceDao()
            val memoryDao = database.longTermMemoryDao()

            if (commandDao.countCommands() == 0) {
                commandDao.insertCommands(getSeedCommands())
            }

            if (dictDao.countMappings() == 0) {
                dictDao.insertMappings(getSeedDictionary())
            }

            prefDao.setPreference(UserPreferenceEntity("preferred_language", "en"))
            prefDao.setPreference(UserPreferenceEntity("user_name", "Subrata Nath"))
            prefDao.setPreference(UserPreferenceEntity("user_location", "Dharmanagar, Tripura"))
            prefDao.setPreference(UserPreferenceEntity("voice_personality", "JARVIS_CLASSIC"))
            prefDao.setPreference(UserPreferenceEntity("battery_saver_auto", "true"))

            if (memoryDao.countMemories() == 0) {
                val now = System.currentTimeMillis()
                memoryDao.upsertMemory(
                    LongTermMemoryEntity(
                        memoryKey = "User Identity",
                        fact = "Subrata Nath (সুব্রত নাথ / सुब्रता नाथ)",
                        category = "Personal",
                        importanceScore = 10,
                        language = "en",
                        createdAt = now,
                        updatedAt = now
                    )
                )
                memoryDao.upsertMemory(
                    LongTermMemoryEntity(
                        memoryKey = "Home Location",
                        fact = "Dharmanagar, North Tripura, India (ধর্মনগর, ত্রিপুরা)",
                        category = "Residence",
                        importanceScore = 9,
                        language = "en",
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }

        private fun getSeedCommands(): List<OfflineCommandEntity> {
            return listOf(
                // English Commands
                OfflineCommandEntity(pattern = "turn on flashlight", language = "en", actionType = "FLASHLIGHT_ON", responseTemplate = "Flashlight engaged, sir.", category = "Device"),
                OfflineCommandEntity(pattern = "turn off flashlight", language = "en", actionType = "FLASHLIGHT_OFF", responseTemplate = "Flashlight disengaged.", category = "Device"),
                OfflineCommandEntity(pattern = "flashlight on", language = "en", actionType = "FLASHLIGHT_ON", responseTemplate = "Flashlight switched on.", category = "Device"),
                OfflineCommandEntity(pattern = "flashlight off", language = "en", actionType = "FLASHLIGHT_OFF", responseTemplate = "Flashlight switched off.", category = "Device"),
                OfflineCommandEntity(pattern = "torch on", language = "en", actionType = "FLASHLIGHT_ON", responseTemplate = "Torch activated.", category = "Device"),
                OfflineCommandEntity(pattern = "torch off", language = "en", actionType = "FLASHLIGHT_OFF", responseTemplate = "Torch deactivated.", category = "Device"),
                OfflineCommandEntity(pattern = "battery level", language = "en", actionType = "BATTERY", responseTemplate = "Battery telemetry accessed.", category = "Telemetry"),
                OfflineCommandEntity(pattern = "battery status", language = "en", actionType = "BATTERY", responseTemplate = "Checking battery status.", category = "Telemetry"),
                OfflineCommandEntity(pattern = "how much battery", language = "en", actionType = "BATTERY", responseTemplate = "Battery status displayed.", category = "Telemetry"),
                OfflineCommandEntity(pattern = "volume up", language = "en", actionType = "VOLUME_UP", responseTemplate = "Increasing volume.", category = "Audio"),
                OfflineCommandEntity(pattern = "volume down", language = "en", actionType = "VOLUME_DOWN", responseTemplate = "Lowering volume.", category = "Audio"),
                OfflineCommandEntity(pattern = "mute sound", language = "en", actionType = "VOLUME_MUTE", responseTemplate = "Audio muted.", category = "Audio"),
                OfflineCommandEntity(pattern = "unmute sound", language = "en", actionType = "VOLUME_UNMUTE", responseTemplate = "Audio unmuted.", category = "Audio"),
                OfflineCommandEntity(pattern = "start pomodoro", language = "en", actionType = "POMODORO_START", parameter = "25", responseTemplate = "Focus interval activated for 25 minutes. Notifications silenced.", category = "Productivity"),
                OfflineCommandEntity(pattern = "focus timer", language = "en", actionType = "POMODORO_START", parameter = "25", responseTemplate = "Focus timer initiated. Commencing distraction-free interval.", category = "Productivity"),
                OfflineCommandEntity(pattern = "stop pomodoro", language = "en", actionType = "POMODORO_STOP", responseTemplate = "Focus timer terminated.", category = "Productivity"),
                OfflineCommandEntity(pattern = "open youtube", language = "en", actionType = "APP_YOUTUBE", responseTemplate = "Launching YouTube.", category = "Launcher"),
                OfflineCommandEntity(pattern = "open camera", language = "en", actionType = "APP_CAMERA", responseTemplate = "Opening Camera lens.", category = "Launcher"),
                OfflineCommandEntity(pattern = "open whatsapp", language = "en", actionType = "APP_WHATSAPP", responseTemplate = "Opening WhatsApp communicator.", category = "Launcher"),
                OfflineCommandEntity(pattern = "open settings", language = "en", actionType = "APP_SETTINGS", responseTemplate = "Accessing System Settings.", category = "Launcher"),
                OfflineCommandEntity(pattern = "open chrome", language = "en", actionType = "APP_CHROME", responseTemplate = "Launching Chrome browser.", category = "Launcher"),
                OfflineCommandEntity(pattern = "open dialer", language = "en", actionType = "APP_DIALER", responseTemplate = "Opening Phone Dialer.", category = "Launcher"),
                OfflineCommandEntity(pattern = "open wifi", language = "en", actionType = "SETTING_WIFI", responseTemplate = "Opening Wi-Fi configuration.", category = "Settings"),
                OfflineCommandEntity(pattern = "open bluetooth", language = "en", actionType = "SETTING_BT", responseTemplate = "Opening Bluetooth configuration.", category = "Settings"),
                OfflineCommandEntity(pattern = "vibrate phone", language = "en", actionType = "VIBRATE", responseTemplate = "Haptic feedback triggered.", category = "Device"),
                OfflineCommandEntity(pattern = "who is subrata", language = "en", actionType = "IDENTITY", responseTemplate = "Subrata Nath is my esteemed creator and commander from Dharmanagar, North Tripura.", category = "Identity"),

                // Hindi Commands (हिंदी)
                OfflineCommandEntity(pattern = "टॉर्च चालू करो", language = "hi", actionType = "FLASHLIGHT_ON", responseTemplate = "टॉर्च चालू कर दी गई है, सर।", category = "Device"),
                OfflineCommandEntity(pattern = "टॉर्च बंद करो", language = "hi", actionType = "FLASHLIGHT_OFF", responseTemplate = "टॉर्च बंद कर दी गई है।", category = "Device"),
                OfflineCommandEntity(pattern = "टॉर्च ऑन", language = "hi", actionType = "FLASHLIGHT_ON", responseTemplate = "टॉर्च ऑन हो गई है।", category = "Device"),
                OfflineCommandEntity(pattern = "टॉर्च ऑफ", language = "hi", actionType = "FLASHLIGHT_OFF", responseTemplate = "टॉर्च ऑफ हो गई है।", category = "Device"),
                OfflineCommandEntity(pattern = "फ्लैशलाइट जलाओ", language = "hi", actionType = "FLASHLIGHT_ON", responseTemplate = "फ्लैशलाइट जला दी गई है।", category = "Device"),
                OfflineCommandEntity(pattern = "फ्लैशलाइट बंद करो", language = "hi", actionType = "FLASHLIGHT_OFF", responseTemplate = "फ्लैशलाइट बंद हो गई।", category = "Device"),
                OfflineCommandEntity(pattern = "बैटरी कितनी है", language = "hi", actionType = "BATTERY", responseTemplate = "बैटरी की स्थिति जांची जा रही है।", category = "Telemetry"),
                OfflineCommandEntity(pattern = "बैटरी चेक करो", language = "hi", actionType = "BATTERY", responseTemplate = "बैटरी स्तर दिखाया गया।", category = "Telemetry"),
                OfflineCommandEntity(pattern = "आवाज बढ़ाओ", language = "hi", actionType = "VOLUME_UP", responseTemplate = "आवाज बढ़ा दी गई है।", category = "Audio"),
                OfflineCommandEntity(pattern = "आवाज कम करो", language = "hi", actionType = "VOLUME_DOWN", responseTemplate = "आवाज कम कर दी गई है।", category = "Audio"),
                OfflineCommandEntity(pattern = "आवाज म्यूट करो", language = "hi", actionType = "VOLUME_MUTE", responseTemplate = "ध्वनि म्यूट कर दी गई है।", category = "Audio"),
                OfflineCommandEntity(pattern = "पोमोडोरो टाइमर शुरू करो", language = "hi", actionType = "POMODORO_START", parameter = "25", responseTemplate = "25 मिनट का फोकस टाइमर शुरू कर दिया गया है।", category = "Productivity"),
                OfflineCommandEntity(pattern = "फोकस टाइमर लगाओ", language = "hi", actionType = "POMODORO_START", parameter = "25", responseTemplate = "फोकस मोड सक्रिय है। नोटिफ़िकेशन म्यूट हैं।", category = "Productivity"),
                OfflineCommandEntity(pattern = "पोमोडोरो बंद करो", language = "hi", actionType = "POMODORO_STOP", responseTemplate = "पोमोडोरो टाइमर रोक दिया गया है।", category = "Productivity"),
                OfflineCommandEntity(pattern = "यूट्यूब खोलो", language = "hi", actionType = "APP_YOUTUBE", responseTemplate = "यूट्यूब खोला जा रहा है।", category = "Launcher"),
                OfflineCommandEntity(pattern = "कैमरा खोलो", language = "hi", actionType = "APP_CAMERA", responseTemplate = "कैमरा खोला जा रहा है।", category = "Launcher"),
                OfflineCommandEntity(pattern = "व्हाट्सएप खोलो", language = "hi", actionType = "APP_WHATSAPP", responseTemplate = "व्हाट्सएप खोला जा रहा है।", category = "Launcher"),
                OfflineCommandEntity(pattern = "सेटिंग्स खोलो", language = "hi", actionType = "APP_SETTINGS", responseTemplate = "सिस्टम सेटिंग्स खोली जा रही हैं।", category = "Launcher"),
                OfflineCommandEntity(pattern = "वाईफाई खोलो", language = "hi", actionType = "SETTING_WIFI", responseTemplate = "वाईफाई सेटिंग्स खोली जा रही हैं।", category = "Settings"),
                OfflineCommandEntity(pattern = "फोन वाइब्रेट करो", language = "hi", actionType = "VIBRATE", responseTemplate = "फोन में कंपन किया गया।", category = "Device"),
                OfflineCommandEntity(pattern = "सुब्रता नाथ कौन है", language = "hi", actionType = "IDENTITY", responseTemplate = "सुब्रता नाथ धरमनगर, त्रिपुरा के प्रतिभाशाली इंजीनियर और मेरे निर्माता हैं।", category = "Identity"),

                // Bengali Commands (বাংলা)
                OfflineCommandEntity(pattern = "টর্চ জ্বালাও", language = "bn", actionType = "FLASHLIGHT_ON", responseTemplate = "টর্চ জ্বালানো হয়েছে, স্যার।", category = "Device"),
                OfflineCommandEntity(pattern = "টর্চ বন্ধ করো", language = "bn", actionType = "FLASHLIGHT_OFF", responseTemplate = "টর্চ বন্ধ করা হয়েছে।", category = "Device"),
                OfflineCommandEntity(pattern = "ফ্ল্যাশলাইট জ্বালাও", language = "bn", actionType = "FLASHLIGHT_ON", responseTemplate = "ফ্ল্যাশলাইট অন করা হলো।", category = "Device"),
                OfflineCommandEntity(pattern = "ফ্ল্যাশলাইট বন্ধ করো", language = "bn", actionType = "FLASHLIGHT_OFF", responseTemplate = "ফ্ল্যাশলাইট অফ করা হলো।", category = "Device"),
                OfflineCommandEntity(pattern = "ব্যাটারি কত শতাংশ আছে", language = "bn", actionType = "BATTERY", responseTemplate = "ব্যাটারির অবস্থা পরীক্ষা করা হচ্ছে।", category = "Telemetry"),
                OfflineCommandEntity(pattern = "ব্যাটারি কত", language = "bn", actionType = "BATTERY", responseTemplate = "বর্তমান ব্যাটারি চার্জ দেখানো হলো।", category = "Telemetry"),
                OfflineCommandEntity(pattern = "ভলিউম বাড়াও", language = "bn", actionType = "VOLUME_UP", responseTemplate = "ভলিউম বাড়ানো হয়েছে।", category = "Audio"),
                OfflineCommandEntity(pattern = "ভলিউম কমাও", language = "bn", actionType = "VOLUME_DOWN", responseTemplate = "ভলিউম কমানো হয়েছে।", category = "Audio"),
                OfflineCommandEntity(pattern = "শব্দ মিউট করো", language = "bn", actionType = "VOLUME_MUTE", responseTemplate = "শব্দ নিঃশব্দ করা হয়েছে।", category = "Audio"),
                OfflineCommandEntity(pattern = "ফোকাস টাইমার শুরু করো", language = "bn", actionType = "POMODORO_START", parameter = "25", responseTemplate = "২৫ মিনিটের ফোকাস টাইমার শুরু করা হয়েছে। নোটিফিকেশন বন্ধ থাকবে।", category = "Productivity"),
                OfflineCommandEntity(pattern = "পোমোডোরো শুরু করো", language = "bn", actionType = "POMODORO_START", parameter = "25", responseTemplate = "পোমোডোরো ইন্টারভ্যাল শুরু হলো। মনোযোগ দিয়ে কাজ করুন।", category = "Productivity"),
                OfflineCommandEntity(pattern = "পোমোডোরো বন্ধ করো", language = "bn", actionType = "POMODORO_STOP", responseTemplate = "পোমোডোরো টাইমার সমাপ্ত করা হয়েছে।", category = "Productivity"),
                OfflineCommandEntity(pattern = "ইউটিউব খোলো", language = "bn", actionType = "APP_YOUTUBE", responseTemplate = "ইউটিউব খোলা হচ্ছে।", category = "Launcher"),
                OfflineCommandEntity(pattern = "ক্যামেরা খোলো", language = "bn", actionType = "APP_CAMERA", responseTemplate = "ক্যামেরা খোলা হচ্ছে।", category = "Launcher"),
                OfflineCommandEntity(pattern = "হোয়াটসঅ্যাপ খোলো", language = "bn", actionType = "APP_WHATSAPP", responseTemplate = "হোয়াটসঅ্যাপ খোলা হচ্ছে।", category = "Launcher"),
                OfflineCommandEntity(pattern = "সেটিংস খোলো", language = "bn", actionType = "APP_SETTINGS", responseTemplate = "ফোন সেটিংস খোলা হচ্ছে।", category = "Launcher"),
                OfflineCommandEntity(pattern = "ওয়াইফাই সেটিংস", language = "bn", actionType = "SETTING_WIFI", responseTemplate = "ওয়াইফাই সেটিংস খোলা হচ্ছে।", category = "Settings"),
                OfflineCommandEntity(pattern = "ভাইব্রেট করো", language = "bn", actionType = "VIBRATE", responseTemplate = "ফোনে কম্পন পাঠানো হলো।", category = "Device"),
                OfflineCommandEntity(pattern = "সুব্রত নাথ কে", language = "bn", actionType = "IDENTITY", responseTemplate = "সুব্রত নাথ ধর্মনগর ত্রিপুরার বিশিষ্ট ব্যক্তিত্ব এবং আমার সম্মানিত নির্মাতা ও অধিনায়ক।", category = "Identity")
            )
        }

        private fun getSeedDictionary(): List<DictionaryMappingEntity> {
            return listOf(
                DictionaryMappingEntity(englishTerm = "Torch / Flashlight", hindiTerm = "टॉर्च / फ्लैशलाइट", bengaliTerm = "টর্চ / ফ্ল্যাশলাইট", category = "Hardware"),
                DictionaryMappingEntity(englishTerm = "Battery Status", hindiTerm = "बैटरी स्थिति", bengaliTerm = "ব্যাটারির অবস্থা", category = "Hardware"),
                DictionaryMappingEntity(englishTerm = "Volume Control", hindiTerm = "आवाज नियंत्रण", bengaliTerm = "ভলিউম নিয়ন্ত্রণ", category = "Hardware"),
                DictionaryMappingEntity(englishTerm = "Focus / Pomodoro", hindiTerm = "ध्यान / पोमोडोरो", bengaliTerm = "মনোযোগ / পোমোডোরো", category = "Productivity"),
                DictionaryMappingEntity(englishTerm = "Daily Goal", hindiTerm = "दैनिक लक्ष्य", bengaliTerm = "দৈনিক লক্ষ্য", category = "Productivity"),
                DictionaryMappingEntity(englishTerm = "System Settings", hindiTerm = "सिस्टम सेटिंग्स", bengaliTerm = "সিস্টেম সেটিংস", category = "System"),
                DictionaryMappingEntity(englishTerm = "Subrata Nath (Creator)", hindiTerm = "सुब्रता नाथ (निर्माता)", bengaliTerm = "সুব্রত নাথ (স্রষ্টা)", category = "Identity"),
                DictionaryMappingEntity(englishTerm = "Dharmanagar, Tripura", hindiTerm = "धरमनगर, त्रिपुरा", bengaliTerm = "ধর্মনগর, ত্রিপুরা", category = "Location"),
                DictionaryMappingEntity(englishTerm = "Weather", hindiTerm = "मौसम", bengaliTerm = "আবহাওয়া", category = "Environment")
            )
        }
    }
}
