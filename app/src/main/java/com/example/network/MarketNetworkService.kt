package com.example.network

import android.util.Log
import com.example.data.model.StockExchange
import com.example.data.model.StockQuote
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

private const val TAG = "MarketNetworkService"
private const val BASE_URL = "https://query1.finance.yahoo.com/"
private const val DELAY_THRESHOLD_MS = 15 * 60 * 1000L // 15 minutes

// ---------------- Moshi DTOs for Financial Chart API ----------------

@JsonClass(generateAdapter = true)
data class YahooChartResponse(
    @Json(name = "chart") val chart: ChartContainer? = null
)

@JsonClass(generateAdapter = true)
data class ChartContainer(
    @Json(name = "result") val result: List<ChartResult>? = null,
    @Json(name = "error") val error: ChartApiError? = null
)

@JsonClass(generateAdapter = true)
data class ChartApiError(
    @Json(name = "code") val code: String? = null,
    @Json(name = "description") val description: String? = null
)

@JsonClass(generateAdapter = true)
data class ChartResult(
    @Json(name = "meta") val meta: ChartMeta? = null,
    @Json(name = "timestamp") val timestamp: List<Long>? = null,
    @Json(name = "indicators") val indicators: ChartIndicators? = null
)

@JsonClass(generateAdapter = true)
data class ChartMeta(
    @Json(name = "symbol") val symbol: String? = null,
    @Json(name = "currency") val currency: String? = null,
    @Json(name = "exchangeName") val exchangeName: String? = null,
    @Json(name = "fullExchangeName") val fullExchangeName: String? = null,
    @Json(name = "longName") val longName: String? = null,
    @Json(name = "shortName") val shortName: String? = null,
    @Json(name = "regularMarketPrice") val regularMarketPrice: Double? = null,
    @Json(name = "chartPreviousClose") val chartPreviousClose: Double? = null,
    @Json(name = "previousClose") val previousClose: Double? = null,
    @Json(name = "regularMarketDayHigh") val regularMarketDayHigh: Double? = null,
    @Json(name = "regularMarketDayLow") val regularMarketDayLow: Double? = null,
    @Json(name = "regularMarketVolume") val regularMarketVolume: Long? = null,
    @Json(name = "fiftyTwoWeekHigh") val fiftyTwoWeekHigh: Double? = null,
    @Json(name = "fiftyTwoWeekLow") val fiftyTwoWeekLow: Double? = null,
    @Json(name = "regularMarketTime") val regularMarketTime: Long? = null,
    @Json(name = "marketState") val marketState: String? = null
)

@JsonClass(generateAdapter = true)
data class ChartIndicators(
    @Json(name = "quote") val quote: List<QuoteOhlcv>? = null
)

@JsonClass(generateAdapter = true)
data class QuoteOhlcv(
    @Json(name = "open") val open: List<Double?>? = null,
    @Json(name = "high") val high: List<Double?>? = null,
    @Json(name = "low") val low: List<Double?>? = null,
    @Json(name = "close") val close: List<Double?>? = null,
    @Json(name = "volume") val volume: List<Long?>? = null
)

// ---------------- Retrofit API Interface ----------------

interface MarketApiService {
    @GET("v8/finance/chart/{symbol}")
    suspend fun getMarketChart(
        @Path("symbol") symbol: String,
        @Query("interval") interval: String = "1d",
        @Query("range") range: String = "3mo"
    ): Response<YahooChartResponse>
}

// ---------------- Domain Result & Error Models ----------------

enum class MarketErrorType {
    NETWORK_UNAVAILABLE,
    TIMEOUT,
    RATE_LIMITED,
    SYMBOL_NOT_FOUND,
    DATA_INCOMPLETE,
    DELAYED_FEED,
    SERVER_ERROR,
    UNKNOWN
}

sealed interface MarketDataResult<out T> {
    data class Live<T>(
        val data: T,
        val historicalCloses: List<Double>,
        val fetchedAt: Long = System.currentTimeMillis()
    ) : MarketDataResult<T>

    data class Delayed<T>(
        val data: T,
        val historicalCloses: List<Double>,
        val delayReason: String,
        val ageMillis: Long,
        val fetchedAt: Long = System.currentTimeMillis()
    ) : MarketDataResult<T>

    data class Missing(
        val symbol: String,
        val errorType: MarketErrorType,
        val message: String
    ) : MarketDataResult<Nothing>
}

/**
 * Retrofit-based Network Service for fetching real-time equity and index market data,
 * complete with validation and error handling for missing or delayed market feeds.
 */
class MarketNetworkService(
    private val apiService: MarketApiService = createDefaultApiService(),
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {

    companion object {
        fun createDefaultApiService(baseUrl: String = BASE_URL): MarketApiService {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }

            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", "Mozilla/5.0 (Android; JarvisAI-StockEngine/1.0)")
                        .header("Accept", "application/json")
                        .build()
                    chain.proceed(request)
                }
                .addInterceptor(logging)
                .build()

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(MarketApiService::class.java)
        }

        /**
         * Maps Jarvis market symbols (e.g. NIFTY50, RELIANCE, AAPL) to Yahoo Finance ticker symbols.
         */
        fun resolveTickerSymbol(symbol: String): String {
            val clean = symbol.trim().uppercase()
            return when (clean) {
                "NIFTY50", "NIFTY" -> "^NSEI"
                "BANKNIFTY" -> "^NSEBANK"
                "SENSEX" -> "^BSESN"
                "RELIANCE", "TCS", "INFY", "HDFCBANK", "TATAMOTORS", "SBIN", "ICICIBANK", "WIPRO" -> "$clean.NS"
                else -> clean
            }
        }
    }

    suspend fun fetchMarketQuote(
        displaySymbol: String,
        interval: String = "1d",
        range: String = "3mo"
    ): MarketDataResult<StockQuote> = withContext(Dispatchers.IO) {
        val ticker = resolveTickerSymbol(displaySymbol)
        try {
            val response = apiService.getMarketChart(
                symbol = ticker,
                interval = interval,
                range = range
            )

            if (!response.isSuccessful) {
                return@withContext mapHttpError(displaySymbol, response.code(), response.message())
            }

            val body = response.body()
            val chart = body?.chart
            if (chart == null) {
                return@withContext MarketDataResult.Missing(
                    symbol = displaySymbol,
                    errorType = MarketErrorType.DATA_INCOMPLETE,
                    message = "Empty chart payload returned for $displaySymbol"
                )
            }

            if (chart.error != null) {
                return@withContext MarketDataResult.Missing(
                    symbol = displaySymbol,
                    errorType = MarketErrorType.SYMBOL_NOT_FOUND,
                    message = chart.error.description ?: "Market error: ${chart.error.code}"
                )
            }

            val result = chart.result?.firstOrNull()
            val meta = result?.meta
            if (result == null || meta == null || meta.regularMarketPrice == null) {
                return@withContext MarketDataResult.Missing(
                    symbol = displaySymbol,
                    errorType = MarketErrorType.DATA_INCOMPLETE,
                    message = "Missing price quote metadata for $displaySymbol"
                )
            }

            val quoteOhlcv = result.indicators?.quote?.firstOrNull()
            val historicalCloses = quoteOhlcv?.close
                ?.filterNotNull()
                ?.filter { it > 0.0 }
                .orEmpty()

            val currentPrice = meta.regularMarketPrice
            val prevClose = meta.previousClose
                ?: meta.chartPreviousClose
                ?: historicalCloses.dropLast(1).lastOrNull()
                ?: currentPrice

            val change = currentPrice - prevClose
            val changePercent = if (prevClose > 0.0) (change / prevClose) * 100.0 else 0.0

            val openPrice = quoteOhlcv?.open?.lastOrNull() ?: currentPrice
            val dayHigh = meta.regularMarketDayHigh ?: quoteOhlcv?.high?.lastOrNull() ?: currentPrice
            val dayLow = meta.regularMarketDayLow ?: quoteOhlcv?.low?.lastOrNull() ?: currentPrice
            val volume = meta.regularMarketVolume ?: quoteOhlcv?.volume?.lastOrNull() ?: 0L

            val exchange = when {
                meta.exchangeName?.contains("NSI", ignoreCase = true) == true ||
                    ticker.endsWith(".NS") || ticker.startsWith("^NSE") -> StockExchange.NSE
                meta.exchangeName?.contains("BSE", ignoreCase = true) == true ||
                    ticker.endsWith(".BO") || ticker == "^BSESN" -> StockExchange.BSE
                meta.exchangeName?.contains("NYQ", ignoreCase = true) == true -> StockExchange.NYSE
                else -> StockExchange.NASDAQ
            }

            val quoteTimeMillis = (meta.regularMarketTime ?: 0L) * 1000L
            val now = timeProvider()
            val ageMillis = if (quoteTimeMillis > 0L) (now - quoteTimeMillis).coerceAtLeast(0L) else 0L

            val quote = StockQuote(
                symbol = displaySymbol.uppercase(),
                companyName = meta.longName ?: meta.shortName ?: displaySymbol.uppercase(),
                exchange = exchange,
                currentPrice = Math.round(currentPrice * 100.0) / 100.0,
                change = Math.round(change * 100.0) / 100.0,
                changePercent = Math.round(changePercent * 100.0) / 100.0,
                openPrice = openPrice,
                highPrice = dayHigh,
                lowPrice = dayLow,
                previousClose = prevClose,
                volume = volume,
                week52High = meta.fiftyTwoWeekHigh ?: dayHigh,
                week52Low = meta.fiftyTwoWeekLow ?: dayLow,
                currency = meta.currency ?: if (exchange == StockExchange.NSE || exchange == StockExchange.BSE) "INR" else "USD",
                timestamp = if (quoteTimeMillis > 0L) quoteTimeMillis else now
            )

            // Detect missing historical candles or delayed market feed
            val marketState = meta.marketState.orEmpty()
            val isMarketClosedOrDelayed = (marketState.isNotBlank() && marketState != "REGULAR") ||
                (quoteTimeMillis > 0L && ageMillis > DELAY_THRESHOLD_MS)

            if (historicalCloses.isEmpty()) {
                return@withContext MarketDataResult.Delayed(
                    data = quote,
                    historicalCloses = listOf(prevClose, currentPrice),
                    delayReason = "Intraday candle history unavailable; using latest spot quote",
                    ageMillis = ageMillis,
                    fetchedAt = now
                )
            }

            if (isMarketClosedOrDelayed) {
                val reason = if (marketState.isNotBlank() && marketState != "REGULAR") {
                    "Market session: $marketState (Delayed/Last Close Feed)"
                } else {
                    "Quote delayed by ${ageMillis / 60000L} mins"
                }
                return@withContext MarketDataResult.Delayed(
                    data = quote,
                    historicalCloses = historicalCloses,
                    delayReason = reason,
                    ageMillis = ageMillis,
                    fetchedAt = now
                )
            }

            return@withContext MarketDataResult.Live(
                data = quote,
                historicalCloses = historicalCloses,
                fetchedAt = now
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Log.w(TAG, "Timeout fetching market data for $displaySymbol: ${e.message}")
            return@withContext MarketDataResult.Missing(
                symbol = displaySymbol,
                errorType = MarketErrorType.TIMEOUT,
                message = "Market feed request timed out for $displaySymbol"
            )
        } catch (e: UnknownHostException) {
            Log.w(TAG, "No network fetching market data for $displaySymbol: ${e.message}")
            return@withContext MarketDataResult.Missing(
                symbol = displaySymbol,
                errorType = MarketErrorType.NETWORK_UNAVAILABLE,
                message = "No internet connection for live market feed"
            )
        } catch (e: IOException) {
            Log.w(TAG, "IO failure fetching market data for $displaySymbol: ${e.message}")
            return@withContext MarketDataResult.Missing(
                symbol = displaySymbol,
                errorType = MarketErrorType.NETWORK_UNAVAILABLE,
                message = "Network error while contacting market API: ${e.localizedMessage ?: "I/O failure"}"
            )
        } catch (e: HttpException) {
            return@withContext mapHttpError(displaySymbol, e.code(), e.message())
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error fetching market data for $displaySymbol: ${e.message}", e)
            return@withContext MarketDataResult.Missing(
                symbol = displaySymbol,
                errorType = MarketErrorType.UNKNOWN,
                message = "Market parsing failure: ${e.localizedMessage ?: "Unknown error"}"
            )
        }
    }

    private fun mapHttpError(symbol: String, code: Int, httpMessage: String): MarketDataResult.Missing {
        val (type, msg) = when (code) {
            404 -> MarketErrorType.SYMBOL_NOT_FOUND to "Ticker symbol '$symbol' not found on exchange"
            429 -> MarketErrorType.RATE_LIMITED to "Market API rate limit reached. Using cached feed."
            in 500..599 -> MarketErrorType.SERVER_ERROR to "Financial data provider error (HTTP $code)"
            else -> MarketErrorType.UNKNOWN to "Market API HTTP $code: $httpMessage"
        }
        return MarketDataResult.Missing(
            symbol = symbol,
            errorType = type,
            message = msg
        )
    }
}
