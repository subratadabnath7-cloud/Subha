package com.example.data.repository

import com.example.data.model.IndicatorSignal
import com.example.data.model.IndicatorType
import com.example.data.model.MarketIndicator
import com.example.data.model.MarketSentiment
import com.example.data.model.OptionChain
import com.example.data.model.OptionContract
import com.example.data.model.OptionStrike
import com.example.data.model.OptionType
import com.example.data.model.StockExchange
import com.example.data.model.StockIntelligenceReport
import com.example.data.model.StockQuote
import com.example.network.MarketDataResult
import com.example.network.MarketNetworkService
import com.example.service.TechnicalAnalysisService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

enum class MarketFeedMode {
    LIVE, DELAYED, CACHED_OFFLINE
}

data class MarketFeedStatus(
    val mode: MarketFeedMode = MarketFeedMode.CACHED_OFFLINE,
    val message: String = "Cached NSE/NASDAQ baseline • Tap refresh for live API feed",
    val lastSyncedAt: Long = System.currentTimeMillis(),
    val isPersistedCache: Boolean = false,
    val cachedSymbolCount: Int = 0
)

/**
 * Repository providing real-time quotes, technical analysis calculations,
 * Room-persisted offline caching, and option chain intelligence for the Stock Intelligence engine and UI.
 */
class StockIntelligenceRepository(
    val analysisService: TechnicalAnalysisService = TechnicalAnalysisService(),
    private val marketNetworkService: MarketNetworkService = MarketNetworkService(),
    private val marketCacheRepository: MarketCacheRepository? = null
) {

    private val _watchList = MutableStateFlow<List<StockQuote>>(emptyList())
    val watchList: StateFlow<List<StockQuote>> = _watchList.asStateFlow()

    private val _selectedStock = MutableStateFlow<StockQuote?>(null)
    val selectedStock: StateFlow<StockQuote?> = _selectedStock.asStateFlow()

    private val _selectedStockReport = MutableStateFlow<StockIntelligenceReport?>(null)
    val selectedStockReport: StateFlow<StockIntelligenceReport?> = _selectedStockReport.asStateFlow()

    private val _selectedPriceTrend = MutableStateFlow<List<Double>>(emptyList())
    val selectedPriceTrend: StateFlow<List<Double>> = _selectedPriceTrend.asStateFlow()

    private val _marketFeedStatus = MutableStateFlow(MarketFeedStatus())
    val marketFeedStatus: StateFlow<MarketFeedStatus> = _marketFeedStatus.asStateFlow()

    private val _isRefreshingMarket = MutableStateFlow(false)
    val isRefreshingMarket: StateFlow<Boolean> = _isRefreshingMarket.asStateFlow()

    private val priceHistoryCache = mutableMapOf<String, List<Double>>()

    init {
        loadInitialMarketData()
    }

    private fun loadInitialMarketData() {
        val initialQuotes = listOf(
            StockQuote(
                symbol = "NIFTY50",
                companyName = "NIFTY 50 Index",
                exchange = StockExchange.NSE,
                currentPrice = 24520.80,
                change = 142.50,
                changePercent = 0.58,
                openPrice = 24410.00,
                highPrice = 24580.40,
                lowPrice = 24390.20,
                previousClose = 24378.30,
                volume = 245000000L,
                marketCap = 185000000000000L,
                currency = "INR"
            ),
            StockQuote(
                symbol = "BANKNIFTY",
                companyName = "Bank Nifty Index",
                exchange = StockExchange.NSE,
                currentPrice = 52310.25,
                change = 285.40,
                changePercent = 0.55,
                openPrice = 52050.00,
                highPrice = 52450.00,
                lowPrice = 51980.00,
                previousClose = 52024.85,
                volume = 120000000L,
                marketCap = 95000000000000L,
                currency = "INR"
            ),
            StockQuote(
                symbol = "RELIANCE",
                companyName = "Reliance Industries Ltd",
                exchange = StockExchange.NSE,
                currentPrice = 2955.40,
                change = 38.60,
                changePercent = 1.32,
                openPrice = 2920.00,
                highPrice = 2968.00,
                lowPrice = 2915.00,
                previousClose = 2916.80,
                volume = 6840000L,
                marketCap = 19980000000000L,
                peRatio = 28.4,
                week52High = 3217.90,
                week52Low = 2220.30,
                currency = "INR"
            ),
            StockQuote(
                symbol = "TCS",
                companyName = "Tata Consultancy Services",
                exchange = StockExchange.NSE,
                currentPrice = 4125.00,
                change = -18.50,
                changePercent = -0.45,
                openPrice = 4150.00,
                highPrice = 4165.00,
                lowPrice = 4110.00,
                previousClose = 4143.50,
                volume = 1850000L,
                marketCap = 14920000000000L,
                peRatio = 31.2,
                week52High = 4592.25,
                week52Low = 3313.00,
                currency = "INR"
            ),
            StockQuote(
                symbol = "INFY",
                companyName = "Infosys Ltd",
                exchange = StockExchange.NSE,
                currentPrice = 1878.50,
                change = 22.40,
                changePercent = 1.21,
                openPrice = 1860.00,
                highPrice = 1888.00,
                lowPrice = 1855.00,
                previousClose = 1856.10,
                volume = 4920000L,
                marketCap = 7800000000000L,
                peRatio = 29.8,
                week52High = 1991.45,
                week52Low = 1358.35,
                currency = "INR"
            ),
            StockQuote(
                symbol = "HDFCBANK",
                companyName = "HDFC Bank Ltd",
                exchange = StockExchange.NSE,
                currentPrice = 1684.20,
                change = 14.10,
                changePercent = 0.84,
                openPrice = 1675.00,
                highPrice = 1692.00,
                lowPrice = 1670.00,
                previousClose = 1670.10,
                volume = 9400000L,
                marketCap = 12800000000000L,
                peRatio = 19.5,
                week52High = 1794.00,
                week52Low = 1363.55,
                currency = "INR"
            ),
            StockQuote(
                symbol = "TATAMOTORS",
                companyName = "Tata Motors Ltd",
                exchange = StockExchange.NSE,
                currentPrice = 982.75,
                change = 19.80,
                changePercent = 2.06,
                openPrice = 968.00,
                highPrice = 988.50,
                lowPrice = 965.00,
                previousClose = 962.95,
                volume = 8200000L,
                marketCap = 3600000000000L,
                peRatio = 11.4,
                week52High = 1179.05,
                week52Low = 648.00,
                currency = "INR"
            ),
            StockQuote(
                symbol = "AAPL",
                companyName = "Apple Inc.",
                exchange = StockExchange.NASDAQ,
                currentPrice = 228.50,
                change = 3.20,
                changePercent = 1.42,
                openPrice = 226.00,
                highPrice = 229.40,
                lowPrice = 225.80,
                previousClose = 225.30,
                volume = 48500000L,
                marketCap = 3490000000000L,
                peRatio = 34.6,
                week52High = 237.23,
                week52Low = 164.08,
                currency = "USD"
            ),
            StockQuote(
                symbol = "NVDA",
                companyName = "NVIDIA Corporation",
                exchange = StockExchange.NASDAQ,
                currentPrice = 142.20,
                change = 4.80,
                changePercent = 3.49,
                openPrice = 138.50,
                highPrice = 143.50,
                lowPrice = 137.90,
                previousClose = 137.40,
                volume = 72000000L,
                marketCap = 3520000000000L,
                peRatio = 62.1,
                week52High = 144.42,
                week52Low = 45.01,
                currency = "USD"
            )
        )

        _watchList.value = initialQuotes

        // Initialize historical price cache with realistic 60-candle trends
        initialQuotes.forEach { quote ->
            priceHistoryCache[quote.symbol] = generateSyntheticPriceSeries(quote.currentPrice, 60)
        }

        // Set default selected stock to NIFTY 50
        initialQuotes.firstOrNull()?.let { selectStock(it.symbol) }
    }

    /**
     * Generates realistic geometric random walk series ending at the current price.
     */
    private fun generateSyntheticPriceSeries(targetClose: Double, length: Int): List<Double> {
        val series = mutableListOf<Double>()
        var price = targetClose * 0.94
        val random = Random(targetClose.toLong())

        for (i in 0 until length - 1) {
            val deltaPercent = (random.nextDouble() - 0.48) * 0.02
            price += (price * deltaPercent)
            series.add(price)
        }
        series.add(targetClose)
        return series
    }

    /**
     * Selects a stock symbol and computes its full Technical Analysis report.
     */
    fun selectStock(symbol: String) {
        val quote = _watchList.value.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
        _selectedStock.value = quote
        if (quote != null) {
            val prices = getPriceHistory(quote.symbol, quote.currentPrice)
            _selectedPriceTrend.value = prices
            val report = analysisService.createIntelligenceReport(quote, prices)
            _selectedStockReport.value = report
        } else {
            _selectedPriceTrend.value = emptyList()
        }
    }

    fun getPriceHistory(symbol: String, defaultPrice: Double): List<Double> {
        return priceHistoryCache.getOrPut(symbol) {
            generateSyntheticPriceSeries(defaultPrice, 60)
        }
    }

    /**
     * Computes technical indicators for a given symbol.
     */
    fun getTechnicalIndicators(symbol: String): List<MarketIndicator> {
        val quote = _watchList.value.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
        val price = quote?.currentPrice ?: 100.0
        val history = getPriceHistory(symbol, price)
        return analysisService.generateIndicators(symbol, history)
    }

    /**
     * Creates a complete StockIntelligenceReport for a given symbol.
     */
    fun getStockReport(symbol: String): StockIntelligenceReport {
        val quote = _watchList.value.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
            ?: StockQuote(symbol = symbol, companyName = symbol, currentPrice = 1000.0)
        val history = getPriceHistory(symbol, quote.currentPrice)
        return analysisService.createIntelligenceReport(quote, history)
    }

    /**
     * Computes or generates detailed Option Chain for index / stock derivatives.
     */
    fun getOptionChain(symbol: String): OptionChain {
        val quote = _watchList.value.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
        val spot = quote?.currentPrice ?: 24500.0
        val strikeInterval = when {
            spot > 30000 -> 100.0
            spot > 10000 -> 50.0
            spot > 2000 -> 20.0
            else -> 10.0
        }

        val baseAtm = (Math.round(spot / strikeInterval) * strikeInterval).toDouble()
        val strikes = mutableListOf<OptionStrike>()
        var totalCallOI = 0L
        var totalPutOI = 0L

        // Generate 11 symmetrical strikes around ATM
        for (i in -5..5) {
            val strikePrice = baseAtm + (i * strikeInterval)
            val isAtm = i == 0
            val callLtp = (spot - strikePrice).coerceAtLeast(0.0) + (140.0 - Math.abs(i) * 22.0).coerceAtLeast(12.0)
            val putLtp = (strikePrice - spot).coerceAtLeast(0.0) + (130.0 - Math.abs(i) * 20.0).coerceAtLeast(10.0)

            val callOI = (1500000L - (i * 120000L)).coerceAtLeast(100000L)
            val putOI = (1650000L + (i * 140000L)).coerceAtLeast(100000L)
            totalCallOI += callOI
            totalPutOI += putOI

            val callContract = OptionContract(
                contractId = "${symbol}_${strikePrice.toInt()}_CE",
                optionType = OptionType.CALL,
                strikePrice = strikePrice,
                lastPrice = callLtp,
                change = 4.2,
                changePercent = 2.8,
                openInterest = callOI,
                openInterestChange = 15000L,
                volume = 450000L,
                impliedVolatility = 13.8,
                delta = if (strikePrice < spot) 0.65 else 0.38,
                inTheMoney = strikePrice < spot
            )

            val putContract = OptionContract(
                contractId = "${symbol}_${strikePrice.toInt()}_PE",
                optionType = OptionType.PUT,
                strikePrice = strikePrice,
                lastPrice = putLtp,
                change = -3.8,
                changePercent = -3.1,
                openInterest = putOI,
                openInterestChange = 28000L,
                volume = 520000L,
                impliedVolatility = 14.2,
                delta = if (strikePrice > spot) -0.62 else -0.35,
                inTheMoney = strikePrice > spot
            )

            strikes.add(OptionStrike(strikePrice = strikePrice, call = callContract, put = putContract))
        }

        val pcr = if (totalCallOI > 0) (totalPutOI.toDouble() / totalCallOI.toDouble()) else 1.0
        val sentiment = when {
            pcr >= 1.25 -> MarketSentiment.VERY_BULLISH
            pcr >= 1.05 -> MarketSentiment.BULLISH
            pcr in 0.90..1.04 -> MarketSentiment.NEUTRAL
            pcr in 0.75..0.89 -> MarketSentiment.BEARISH
            else -> MarketSentiment.VERY_BEARISH
        }

        return OptionChain(
            underlyingSymbol = symbol,
            underlyingSpotPrice = spot,
            expiryDate = "2026-11-26 (Weekly Expiry)",
            lotSize = if (symbol.contains("BANK", ignoreCase = true)) 15 else 25,
            strikes = strikes,
            putCallRatio = pcr,
            maxPain = baseAtm,
            totalCallOI = totalCallOI,
            totalPutOI = totalPutOI,
            impliedVolatilityAvg = 14.0,
            sentiment = sentiment
        )
    }

    /**
     * Performs a live quote tick update to simulate market stream fluctuation.
     */
    fun simulateMarketTick() {
        val updated = _watchList.value.map { quote ->
            val tick = (Random.nextDouble() - 0.49) * 0.004
            val newPrice = Math.round((quote.currentPrice * (1.0 + tick)) * 100.0) / 100.0
            val newChange = newPrice - quote.previousClose
            val newChangePct = if (quote.previousClose > 0.0) (newChange / quote.previousClose) * 100.0 else 0.0
            val existingHistory = getPriceHistory(quote.symbol, quote.currentPrice)
            priceHistoryCache[quote.symbol.uppercase()] = (existingHistory + newPrice).takeLast(60)
            quote.copy(
                currentPrice = newPrice,
                change = Math.round(newChange * 100.0) / 100.0,
                changePercent = Math.round(newChangePct * 100.0) / 100.0,
                timestamp = System.currentTimeMillis()
            )
        }
        _watchList.value = updated
        _selectedStock.value?.let { current ->
            selectStock(current.symbol)
        }
    }

    /**
     * Restores the last fetched market quotes and price curves stored in the Room database,
     * allowing the HUD to display the most recent market state immediately while offline.
     */
    suspend fun restoreCachedMarketData(preferredSymbol: String? = null): Boolean {
        val cacheRepo = marketCacheRepository ?: return false
        val snapshots = cacheRepo.loadAllCachedSnapshots()
        if (snapshots.isEmpty()) return false

        val mergedList = _watchList.value.toMutableList()
        snapshots.forEach { snapshot ->
            if (snapshot.historicalCloses.size >= 2) {
                priceHistoryCache[snapshot.quote.symbol.uppercase()] = snapshot.historicalCloses
            }
            val existingIndex = mergedList.indexOfFirst {
                it.symbol.equals(snapshot.quote.symbol, ignoreCase = true)
            }
            if (existingIndex >= 0) {
                mergedList[existingIndex] = snapshot.quote
            } else {
                mergedList.add(0, snapshot.quote)
            }
        }
        _watchList.value = mergedList

        val targetSymbol = preferredSymbol?.takeIf { pref ->
            mergedList.any { it.symbol.equals(pref, ignoreCase = true) }
        } ?: _selectedStock.value?.symbol
            ?: snapshots.first().quote.symbol

        selectStock(targetSymbol)

        val latestCachedAt = snapshots.maxOf { it.cachedAt }
        _marketFeedStatus.value = MarketFeedStatus(
            mode = MarketFeedMode.CACHED_OFFLINE,
            message = "Offline Room cache (${snapshots.size} tickers) • Synced ${formatSyncTime(latestCachedAt)}",
            lastSyncedAt = latestCachedAt,
            isPersistedCache = true,
            cachedSymbolCount = snapshots.size
        )
        return true
    }

    /**
     * Fetches real-time market data for a specific symbol via MarketNetworkService.
     * Persists live and delayed results to Room and falls back to Room cache when offline.
     */
    suspend fun refreshStock(symbol: String): MarketDataResult<StockQuote> {
        _isRefreshingMarket.value = true
        return try {
            when (val result = marketNetworkService.fetchMarketQuote(symbol)) {
                is MarketDataResult.Live -> {
                    applyFetchedQuote(result.data, result.historicalCloses)
                    marketCacheRepository?.saveMarketSnapshot(
                        quote = result.data,
                        historicalCloses = result.historicalCloses,
                        feedMode = MarketFeedMode.LIVE,
                        cachedAt = result.fetchedAt
                    )
                    val cachedCount = marketCacheRepository?.countCachedQuotes() ?: 0
                    _marketFeedStatus.value = MarketFeedStatus(
                        mode = MarketFeedMode.LIVE,
                        message = "Live market feed synced for ${result.data.symbol} (Saved to Room)",
                        lastSyncedAt = result.fetchedAt,
                        isPersistedCache = marketCacheRepository != null,
                        cachedSymbolCount = cachedCount
                    )
                    result
                }
                is MarketDataResult.Delayed -> {
                    applyFetchedQuote(result.data, result.historicalCloses)
                    marketCacheRepository?.saveMarketSnapshot(
                        quote = result.data,
                        historicalCloses = result.historicalCloses,
                        feedMode = MarketFeedMode.DELAYED,
                        cachedAt = result.fetchedAt
                    )
                    val cachedCount = marketCacheRepository?.countCachedQuotes() ?: 0
                    _marketFeedStatus.value = MarketFeedStatus(
                        mode = MarketFeedMode.DELAYED,
                        message = result.delayReason,
                        lastSyncedAt = result.fetchedAt,
                        isPersistedCache = marketCacheRepository != null,
                        cachedSymbolCount = cachedCount
                    )
                    result
                }
                is MarketDataResult.Missing -> {
                    val cachedForSymbol = marketCacheRepository?.loadCachedSnapshot(symbol)
                    if (cachedForSymbol != null) {
                        applyFetchedQuote(cachedForSymbol.quote, cachedForSymbol.historicalCloses)
                        val cachedCount = marketCacheRepository?.countCachedQuotes() ?: 1
                        _marketFeedStatus.value = MarketFeedStatus(
                            mode = MarketFeedMode.CACHED_OFFLINE,
                            message = "${result.message} • Room cache (${formatSyncTime(cachedForSymbol.cachedAt)})",
                            lastSyncedAt = cachedForSymbol.cachedAt,
                            isPersistedCache = true,
                            cachedSymbolCount = cachedCount
                        )
                    } else {
                        val allCached = marketCacheRepository?.loadAllCachedSnapshots().orEmpty()
                        val latestTs = allCached.maxOfOrNull { it.cachedAt } ?: System.currentTimeMillis()
                        _marketFeedStatus.value = MarketFeedStatus(
                            mode = MarketFeedMode.CACHED_OFFLINE,
                            message = if (allCached.isNotEmpty()) {
                                "${result.message} • ${allCached.size} tickers stored in Room"
                            } else {
                                "${result.message} • Showing cached quote"
                            },
                            lastSyncedAt = latestTs,
                            isPersistedCache = allCached.isNotEmpty(),
                            cachedSymbolCount = allCached.size
                        )
                    }
                    result
                }
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            _isRefreshingMarket.value = false
        }
    }

    /**
     * Refreshes the currently selected symbol (or top watchlist item) from the financial API.
     */
    suspend fun refreshActiveMarketFeed() {
        val activeSymbol = _selectedStock.value?.symbol
            ?: _watchList.value.firstOrNull()?.symbol
            ?: "NIFTY50"
        refreshStock(activeSymbol)
    }

    suspend fun clearPersistedMarketCache() {
        marketCacheRepository?.clearCache()
        _marketFeedStatus.value = _marketFeedStatus.value.copy(
            isPersistedCache = false,
            cachedSymbolCount = 0
        )
    }

    private fun formatSyncTime(epochMillis: Long): String {
        return SimpleDateFormat("HH:mm, dd MMM", Locale.getDefault()).format(Date(epochMillis))
    }

    private fun applyFetchedQuote(quote: StockQuote, historicalCloses: List<Double>) {
        if (historicalCloses.size >= 2) {
            priceHistoryCache[quote.symbol.uppercase()] = historicalCloses
        }

        val currentList = _watchList.value.toMutableList()
        val index = currentList.indexOfFirst { it.symbol.equals(quote.symbol, ignoreCase = true) }
        if (index >= 0) {
            currentList[index] = quote
        } else {
            currentList.add(0, quote)
        }
        _watchList.value = currentList

        if (_selectedStock.value == null || _selectedStock.value?.symbol.equals(quote.symbol, ignoreCase = true)) {
            selectStock(quote.symbol)
        }
    }

    fun searchStocks(query: String): List<StockQuote> {
        val q = query.trim().lowercase()
        return _watchList.value.filter {
            it.symbol.lowercase().contains(q) || it.companyName.lowercase().contains(q)
        }
    }

    fun getStockBySymbol(symbol: String): StockQuote? {
        return _watchList.value.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
    }
}
