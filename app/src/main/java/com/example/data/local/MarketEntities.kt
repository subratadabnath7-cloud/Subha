package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "market_watchlist")
data class WatchlistEntity(
    @PrimaryKey
    val symbol: String,
    val name: String,
    val exchange: String = "NSE",
    val lastPrice: Double,
    val changePercent: Double,
    val sector: String,
    val isIndex: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "paper_trades")
data class PaperTradeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val symbol: String,
    val instrumentType: String, // "EQUITY", "CE", "PE"
    val strikePrice: Double = 0.0,
    val quantity: Int,
    val buyPrice: Double,
    val isClosed: Boolean = false,
    val exitPrice: Double = 0.0,
    val realizedPnl: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "prediction_history")
data class PredictionHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val symbol: String,
    val predictedBias: String, // "BULLISH", "BEARISH", "SIDEWAYS"
    val upProbability: Int,
    val downProbability: Int,
    val sidewaysProbability: Int,
    val entryPrice: Double,
    val target1: Double,
    val stopLoss: Double,
    val actualOutcome: String = "PENDING", // "TARGET_MET", "SL_HIT", "SIDEWAYS", "PENDING"
    val wasAccurate: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface WatchlistDao {
    @Query("SELECT * FROM market_watchlist ORDER BY addedAt DESC")
    fun observeWatchlist(): Flow<List<WatchlistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchlist(item: WatchlistEntity)

    @Query("DELETE FROM market_watchlist WHERE symbol = :symbol")
    suspend fun removeFromWatchlist(symbol: String)

    @Query("SELECT COUNT(*) FROM market_watchlist WHERE symbol = :symbol")
    suspend fun isInWatchlist(symbol: String): Int
}

@Dao
interface PaperTradeDao {
    @Query("SELECT * FROM paper_trades WHERE isClosed = 0 ORDER BY timestamp DESC")
    fun observeOpenPositions(): Flow<List<PaperTradeEntity>>

    @Query("SELECT * FROM paper_trades ORDER BY timestamp DESC")
    fun observeAllTrades(): Flow<List<PaperTradeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrade(trade: PaperTradeEntity): Long

    @Update
    suspend fun updateTrade(trade: PaperTradeEntity)

    @Delete
    suspend fun deleteTrade(trade: PaperTradeEntity)
}

@Dao
interface PredictionHistoryDao {
    @Query("SELECT * FROM prediction_history ORDER BY timestamp DESC")
    fun observePredictions(): Flow<List<PredictionHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrediction(prediction: PredictionHistoryEntity): Long

    @Update
    suspend fun updatePrediction(prediction: PredictionHistoryEntity)

    @Query("SELECT COUNT(*) FROM prediction_history")
    suspend fun getTotalPredictionsCount(): Int

    @Query("SELECT COUNT(*) FROM prediction_history WHERE wasAccurate = 1")
    suspend fun getAccuratePredictionsCount(): Int
}
