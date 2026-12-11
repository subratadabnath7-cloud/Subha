package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineCommandDao {
    @Query("SELECT * FROM offline_commands WHERE language = :language")
    fun getCommandsByLanguage(language: String): Flow<List<OfflineCommandEntity>>

    @Query("SELECT * FROM offline_commands")
    fun getAllCommands(): Flow<List<OfflineCommandEntity>>

    @Query("SELECT * FROM offline_commands")
    suspend fun getAllCommandsList(): List<OfflineCommandEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommands(commands: List<OfflineCommandEntity>)

    @Query("SELECT COUNT(*) FROM offline_commands")
    suspend fun countCommands(): Int
}

@Dao
interface DictionaryMappingDao {
    @Query("SELECT * FROM dictionary_mappings")
    fun getAllMappings(): Flow<List<DictionaryMappingEntity>>

    @Query("SELECT * FROM dictionary_mappings WHERE englishTerm LIKE '%' || :query || '%' OR hindiTerm LIKE '%' || :query || '%' OR bengaliTerm LIKE '%' || :query || '%'")
    suspend fun searchDictionary(query: String): List<DictionaryMappingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMappings(mappings: List<DictionaryMappingEntity>)

    @Query("SELECT COUNT(*) FROM dictionary_mappings")
    suspend fun countMappings(): Int
}

@Dao
interface DailyGoalDao {
    @Query("SELECT * FROM daily_goals WHERE dateString = :dateString ORDER BY createdAt ASC")
    fun observeGoalsForDate(dateString: String): Flow<List<DailyGoalEntity>>

    @Query("SELECT * FROM daily_goals ORDER BY createdAt DESC")
    fun observeAllGoals(): Flow<List<DailyGoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: DailyGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: DailyGoalEntity)

    @Query("UPDATE daily_goals SET isCompleted = :completed WHERE id = :id")
    suspend fun setGoalCompletion(id: Long, completed: Boolean)

    @Delete
    suspend fun deleteGoal(goal: DailyGoalEntity)

    @Query("DELETE FROM daily_goals WHERE id = :id")
    suspend fun deleteGoalById(id: Long)
}

@Dao
interface UserPreferenceDao {
    @Query("SELECT * FROM user_preferences ORDER BY `key` ASC")
    fun observeAllPreferences(): Flow<List<UserPreferenceEntity>>

    @Query("SELECT * FROM user_preferences ORDER BY `key` ASC")
    suspend fun getAllPreferencesList(): List<UserPreferenceEntity>

    @Query("SELECT value FROM user_preferences WHERE `key` = :key")
    suspend fun getPreference(key: String): String?

    @Query("SELECT value FROM user_preferences WHERE `key` = :key")
    fun observePreference(key: String): Flow<String?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setPreference(preference: UserPreferenceEntity)

    @Query("DELETE FROM user_preferences WHERE `key` = :key")
    suspend fun deletePreference(key: String)

    @Query("DELETE FROM user_preferences")
    suspend fun clearPreferences()
}

@Dao
interface VoiceCommandHistoryDao {
    @Query("SELECT * FROM voice_command_history ORDER BY isPinned DESC, executedAt DESC LIMIT :limit")
    fun observeRecentCommands(limit: Int = 30): Flow<List<VoiceCommandHistoryEntity>>

    @Query("SELECT * FROM voice_command_history ORDER BY isPinned DESC, executedAt DESC LIMIT :limit")
    suspend fun getRecentCommandsList(limit: Int = 30): List<VoiceCommandHistoryEntity>

    @Query("SELECT * FROM voice_command_history WHERE LOWER(TRIM(commandText)) = LOWER(TRIM(:commandText)) LIMIT 1")
    suspend fun findByCommandText(commandText: String): VoiceCommandHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommand(entry: VoiceCommandHistoryEntity): Long

    @Update
    suspend fun updateCommand(entry: VoiceCommandHistoryEntity)

    @Query("UPDATE voice_command_history SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM voice_command_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM voice_command_history")
    suspend fun clearHistory()
}

@Dao
interface StockPriceAlertDao {
    @Query("SELECT * FROM stock_price_alerts ORDER BY createdAt DESC")
    fun observeAllAlerts(): Flow<List<StockPriceAlertEntity>>

    @Query("SELECT * FROM stock_price_alerts WHERE isEnabled = 1 AND hasTriggered = 0 ORDER BY createdAt DESC")
    suspend fun getArmedAlertsList(): List<StockPriceAlertEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: StockPriceAlertEntity): Long

    @Query("UPDATE stock_price_alerts SET isEnabled = :enabled WHERE id = :id")
    suspend fun setAlertEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE stock_price_alerts SET hasTriggered = 1, isEnabled = 0, lastTriggeredPrice = :triggeredPrice, lastTriggeredAt = :triggeredAt WHERE id = :id")
    suspend fun markAlertTriggered(id: Long, triggeredPrice: Double, triggeredAt: Long)

    @Query("UPDATE stock_price_alerts SET hasTriggered = 0, isEnabled = 1 WHERE id = :id")
    suspend fun rearmAlert(id: Long)

    @Query("DELETE FROM stock_price_alerts WHERE id = :id")
    suspend fun deleteAlertById(id: Long)
}

@Dao
interface CachedMarketDataDao {
    @Query("SELECT * FROM cached_market_data ORDER BY cachedAt DESC")
    fun observeAllCachedQuotes(): Flow<List<CachedMarketDataEntity>>

    @Query("SELECT * FROM cached_market_data ORDER BY cachedAt DESC")
    suspend fun getAllCachedQuotesList(): List<CachedMarketDataEntity>

    @Query("SELECT * FROM cached_market_data WHERE UPPER(symbol) = UPPER(:symbol) LIMIT 1")
    suspend fun getCachedQuoteBySymbol(symbol: String): CachedMarketDataEntity?

    @Query("SELECT * FROM cached_market_data WHERE UPPER(symbol) = UPPER(:symbol) LIMIT 1")
    fun observeCachedQuote(symbol: String): Flow<CachedMarketDataEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedQuote(entry: CachedMarketDataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedQuotes(entries: List<CachedMarketDataEntity>)

    @Query("SELECT MAX(cachedAt) FROM cached_market_data")
    suspend fun getLatestCacheTimestamp(): Long?

    @Query("SELECT COUNT(*) FROM cached_market_data")
    suspend fun countCachedQuotes(): Int

    @Query("DELETE FROM cached_market_data")
    suspend fun clearCache()
}

