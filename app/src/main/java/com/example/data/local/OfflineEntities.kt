package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "offline_commands")
data class OfflineCommandEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val pattern: String,
    val language: String, // "en", "hi", "bn"
    val actionType: String, // FLASHLIGHT_ON, FLASHLIGHT_OFF, BATTERY, VOLUME_UP, etc.
    val parameter: String = "",
    val responseTemplate: String,
    val category: String = "Device"
)

@Entity(tableName = "dictionary_mappings")
data class DictionaryMappingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val englishTerm: String,
    val hindiTerm: String,
    val bengaliTerm: String,
    val category: String
)

@Entity(tableName = "daily_goals")
data class DailyGoalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val isCompleted: Boolean = false,
    val category: String = "General",
    val dateString: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_preferences")
data class UserPreferenceEntity(
    @PrimaryKey
    val key: String,
    val value: String
)

@Entity(tableName = "voice_command_history")
data class VoiceCommandHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val commandText: String,
    val language: String, // "en", "hi", "bn"
    val actionCategory: String, // "device_control", "pomodoro", "stock_analysis", "goal", "memory", "web_search", "chat"
    val responseSummary: String = "",
    val executedCount: Int = 1,
    val isPinned: Boolean = false,
    val executedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "stock_price_alerts")
data class StockPriceAlertEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val symbol: String,
    val thresholdPrice: Double,
    val direction: String, // "ABOVE" or "BELOW"
    val isEnabled: Boolean = true,
    val hasTriggered: Boolean = false,
    val lastTriggeredPrice: Double? = null,
    val lastTriggeredAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_market_data")
data class CachedMarketDataEntity(
    @PrimaryKey
    val symbol: String,
    val companyName: String,
    val exchange: String,
    val currentPrice: Double,
    val change: Double,
    val changePercent: Double,
    val openPrice: Double,
    val highPrice: Double,
    val lowPrice: Double,
    val previousClose: Double,
    val volume: Long,
    val marketCap: Long,
    val peRatio: Double? = null,
    val week52High: Double,
    val week52Low: Double,
    val currency: String,
    val priceTimestamp: Long,
    val historicalClosesSerialized: String,
    val feedMode: String, // "LIVE", "DELAYED", "CACHED_OFFLINE"
    val cachedAt: Long = System.currentTimeMillis()
)

