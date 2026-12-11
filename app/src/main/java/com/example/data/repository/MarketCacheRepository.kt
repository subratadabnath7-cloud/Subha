package com.example.data.repository

import android.content.Context
import com.example.data.local.CachedMarketDataDao
import com.example.data.local.CachedMarketDataEntity
import com.example.data.local.JarvisRoomDatabase
import com.example.data.model.StockExchange
import com.example.data.model.StockQuote
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class CachedMarketSnapshot(
    val quote: StockQuote,
    val historicalCloses: List<Double>,
    val feedMode: MarketFeedMode,
    val cachedAt: Long
)

/**
 * Room-backed cache repository that persists the most recently fetched market quotes
 * and historical price trends so the JARVIS HUD renders up-to-date market telemetry
 * even when the device goes offline.
 */
class MarketCacheRepository internal constructor(
    private val cachedMarketDataDao: CachedMarketDataDao,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    constructor(context: Context) : this(
        cachedMarketDataDao = JarvisRoomDatabase.getInstance(context).cachedMarketDataDao()
    )

    val cachedQuotesFlow: Flow<List<CachedMarketSnapshot>> =
        cachedMarketDataDao.observeAllCachedQuotes().map { rows ->
            rows.map { it.toSnapshot() }
        }

    fun observeCachedQuote(symbol: String): Flow<CachedMarketSnapshot?> =
        cachedMarketDataDao.observeCachedQuote(symbol.trim().uppercase()).map { it?.toSnapshot() }

    suspend fun saveMarketSnapshot(
        quote: StockQuote,
        historicalCloses: List<Double>,
        feedMode: MarketFeedMode,
        cachedAt: Long = timeProvider()
    ) {
        val cleanSymbol = quote.symbol.trim().uppercase()
        if (cleanSymbol.isEmpty()) return
        val entity = quote.copy(symbol = cleanSymbol).toCachedEntity(
            historicalCloses = historicalCloses,
            feedMode = feedMode,
            cachedAt = cachedAt
        )
        cachedMarketDataDao.upsertCachedQuote(entity)
    }

    suspend fun saveMarketSnapshots(
        snapshots: List<Pair<StockQuote, List<Double>>>,
        feedMode: MarketFeedMode,
        cachedAt: Long = timeProvider()
    ) {
        val entities = snapshots.mapNotNull { (quote, closes) ->
            val cleanSymbol = quote.symbol.trim().uppercase()
            if (cleanSymbol.isEmpty()) null
            else quote.copy(symbol = cleanSymbol).toCachedEntity(closes, feedMode, cachedAt)
        }
        if (entities.isNotEmpty()) {
            cachedMarketDataDao.upsertCachedQuotes(entities)
        }
    }

    suspend fun loadCachedSnapshot(symbol: String): CachedMarketSnapshot? {
        val cleanSymbol = symbol.trim().uppercase()
        if (cleanSymbol.isEmpty()) return null
        return cachedMarketDataDao.getCachedQuoteBySymbol(cleanSymbol)?.toSnapshot()
    }

    suspend fun loadAllCachedSnapshots(): List<CachedMarketSnapshot> {
        return cachedMarketDataDao.getAllCachedQuotesList().map { it.toSnapshot() }
    }

    suspend fun getLatestCachedTimestamp(): Long? {
        return cachedMarketDataDao.getLatestCacheTimestamp()
    }

    suspend fun countCachedQuotes(): Int {
        return cachedMarketDataDao.countCachedQuotes()
    }

    suspend fun clearCache() {
        cachedMarketDataDao.clearCache()
    }
}

internal fun StockQuote.toCachedEntity(
    historicalCloses: List<Double>,
    feedMode: MarketFeedMode,
    cachedAt: Long
): CachedMarketDataEntity {
    val cleanCloses = historicalCloses.filter { it.isFinite() && it > 0.0 }
    return CachedMarketDataEntity(
        symbol = symbol.trim().uppercase(),
        companyName = companyName,
        exchange = exchange.name,
        currentPrice = currentPrice,
        change = change,
        changePercent = changePercent,
        openPrice = openPrice,
        highPrice = highPrice,
        lowPrice = lowPrice,
        previousClose = previousClose,
        volume = volume,
        marketCap = marketCap,
        peRatio = peRatio,
        week52High = week52High,
        week52Low = week52Low,
        currency = currency,
        priceTimestamp = timestamp,
        historicalClosesSerialized = cleanCloses.joinToString(separator = ","),
        feedMode = feedMode.name,
        cachedAt = cachedAt
    )
}

internal fun CachedMarketDataEntity.toSnapshot(): CachedMarketSnapshot {
    val resolvedExchange = StockExchange.entries.firstOrNull {
        it.name.equals(exchange, ignoreCase = true)
    } ?: StockExchange.NSE
    val resolvedMode = MarketFeedMode.entries.firstOrNull {
        it.name.equals(feedMode, ignoreCase = true)
    } ?: MarketFeedMode.CACHED_OFFLINE
    val parsedCloses = historicalClosesSerialized
        .split(",")
        .mapNotNull { token -> token.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } }

    return CachedMarketSnapshot(
        quote = StockQuote(
            symbol = symbol,
            companyName = companyName,
            exchange = resolvedExchange,
            currentPrice = currentPrice,
            change = change,
            changePercent = changePercent,
            openPrice = openPrice,
            highPrice = highPrice,
            lowPrice = lowPrice,
            previousClose = previousClose,
            volume = volume,
            marketCap = marketCap,
            peRatio = peRatio,
            week52High = week52High,
            week52Low = week52Low,
            currency = currency,
            timestamp = priceTimestamp
        ),
        historicalCloses = parsedCloses,
        feedMode = resolvedMode,
        cachedAt = cachedAt
    )
}
