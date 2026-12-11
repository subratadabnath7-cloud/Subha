package com.example.data.model

import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.NumberFormat
import java.util.Locale

/**
 * Core Stock Market exchanges supported by the Jarvis Stock Intelligence engine.
 */
enum class StockExchange {
    NSE,        // National Stock Exchange of India
    BSE,        // Bombay Stock Exchange
    NASDAQ,     // National Association of Securities Dealers Automated Quotations
    NYSE,       // New York Stock Exchange
    MCX         // Multi Commodity Exchange
}

/**
 * Technical and quantitative indicator types.
 */
enum class IndicatorType(val displayName: String) {
    RSI("Relative Strength Index"),
    MACD("Moving Average Convergence Divergence"),
    SMA("Simple Moving Average"),
    EMA("Exponential Moving Average"),
    BOLLINGER_BANDS("Bollinger Bands"),
    VWAP("Volume Weighted Average Price"),
    ATR("Average True Range"),
    SUPER_TREND("SuperTrend"),
    STOCHASTIC("Stochastic Oscillator")
}

/**
 * Automated trading and analytics signal rating.
 */
enum class IndicatorSignal(val badge: String) {
    STRONG_BUY("STRONG BUY"),
    BUY("BUY"),
    NEUTRAL("NEUTRAL"),
    SELL("SELL"),
    STRONG_SELL("STRONG SELL")
}

/**
 * Timeframe resolutions for technical charting & indicator calculation.
 */
enum class TimeFrame(val code: String, val label: String) {
    ONE_MINUTE("1m", "1 Min"),
    FIVE_MINUTES("5m", "5 Min"),
    FIFTEEN_MINUTES("15m", "15 Min"),
    ONE_HOUR("1h", "1 Hour"),
    DAILY("1d", "Daily"),
    WEEKLY("1w", "Weekly")
}

/**
 * Overall market sentiment categorization.
 */
enum class MarketSentiment(val description: String) {
    VERY_BULLISH("Extreme Bullish Momentum"),
    BULLISH("Bullish Trend"),
    NEUTRAL("Sideways / Consolidation"),
    BEARISH("Bearish Trend"),
    VERY_BEARISH("Extreme Bearish Pressure")
}

/**
 * Derivatives Option contract classification.
 */
enum class OptionType {
    CALL, // CE (Call European)
    PUT   // PE (Put European)
}

/**
 * Real-time and historical equity quotation model.
 */
@IgnoreExtraProperties
data class StockQuote(
    val symbol: String = "",
    val companyName: String = "",
    val exchange: StockExchange = StockExchange.NSE,
    val currentPrice: Double = 0.0,
    val change: Double = 0.0,
    val changePercent: Double = 0.0,
    val openPrice: Double = 0.0,
    val highPrice: Double = 0.0,
    val lowPrice: Double = 0.0,
    val previousClose: Double = 0.0,
    val volume: Long = 0L,
    val marketCap: Long = 0L,
    val peRatio: Double? = null,
    val week52High: Double = 0.0,
    val week52Low: Double = 0.0,
    val currency: String = "INR",
    val timestamp: Long = System.currentTimeMillis()
) {
    val isBullish: Boolean
        get() = change >= 0.0

    val formattedPrice: String
        get() {
            val symbolPrefix = if (currency == "INR") "₹" else "$"
            return String.format(Locale.US, "%s%,.2f", symbolPrefix, currentPrice)
        }

    val formattedChange: String
        get() {
            val sign = if (change >= 0.0) "+" else ""
            return String.format(Locale.US, "%s%.2f (%.2f%%)", sign, change, changePercent)
        }
}

/**
 * Technical indicator metrics and momentum signal evaluations.
 */
@IgnoreExtraProperties
data class MarketIndicator(
    val symbol: String = "",
    val indicatorType: IndicatorType = IndicatorType.RSI,
    val value: Double = 0.0,
    val signal: IndicatorSignal = IndicatorSignal.NEUTRAL,
    val description: String = "",
    val period: Int = 14,
    val timeframe: TimeFrame = TimeFrame.DAILY,
    val secondaryValue: Double? = null, // e.g. Signal line for MACD, Upper Band for Bollinger
    val tertiaryValue: Double? = null,  // e.g. Histogram for MACD, Lower Band for Bollinger
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Individual Option Contract (Call or Put) with Greek telemetry.
 */
@IgnoreExtraProperties
data class OptionContract(
    val contractId: String = "",
    val optionType: OptionType = OptionType.CALL,
    val strikePrice: Double = 0.0,
    val lastPrice: Double = 0.0,
    val change: Double = 0.0,
    val changePercent: Double = 0.0,
    val openInterest: Long = 0L,
    val openInterestChange: Long = 0L,
    val volume: Long = 0L,
    val impliedVolatility: Double = 0.0,
    val bid: Double = 0.0,
    val ask: Double = 0.0,
    val delta: Double? = null,
    val gamma: Double? = null,
    val theta: Double? = null,
    val vega: Double? = null,
    val inTheMoney: Boolean = false
)

/**
 * Symmetric strike level containing both Call (CE) and Put (PE) contracts.
 */
data class OptionStrike(
    val strikePrice: Double,
    val call: OptionContract?,
    val put: OptionContract?
)

/**
 * Complete Option Chain structure for derivatives intelligence (e.g. NIFTY, BANKNIFTY).
 */
@IgnoreExtraProperties
data class OptionChain(
    val underlyingSymbol: String = "",
    val underlyingSpotPrice: Double = 0.0,
    val expiryDate: String = "",
    val lotSize: Int = 50,
    val strikes: List<OptionStrike> = emptyList(),
    val putCallRatio: Double = 1.0,        // PCR: Total Put OI / Total Call OI
    val maxPain: Double = 0.0,             // Strike where option sellers lose least
    val totalCallOI: Long = 0L,
    val totalPutOI: Long = 0L,
    val impliedVolatilityAvg: Double = 0.0,
    val sentiment: MarketSentiment = MarketSentiment.NEUTRAL,
    val timestamp: Long = System.currentTimeMillis()
) {
    val isPCRBullish: Boolean
        get() = putCallRatio > 1.0
}

/**
 * Comprehensive AI Stock Intelligence synthesis report for Jarvis voice briefings.
 */
@IgnoreExtraProperties
data class StockIntelligenceReport(
    val symbol: String = "",
    val companyName: String = "",
    val currentQuote: StockQuote? = null,
    val overallSentiment: MarketSentiment = MarketSentiment.NEUTRAL,
    val technicalScore: Int = 50, // 0 to 100
    val keyIndicators: List<MarketIndicator> = emptyList(),
    val optionChainSummary: OptionChain? = null,
    val supportLevel: Double = 0.0,
    val resistanceLevel: Double = 0.0,
    val aiExecutiveSummary: String = "",
    val generatedAt: Long = System.currentTimeMillis()
)
