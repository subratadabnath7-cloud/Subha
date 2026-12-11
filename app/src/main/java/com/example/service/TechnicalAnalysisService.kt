package com.example.service

import com.example.data.model.IndicatorSignal
import com.example.data.model.IndicatorType
import com.example.data.model.MarketIndicator
import com.example.data.model.MarketSentiment
import com.example.data.model.StockIntelligenceReport
import com.example.data.model.StockQuote
import com.example.data.model.TimeFrame
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Technical analysis results for MACD (Moving Average Convergence Divergence).
 */
data class MacdResult(
    val macdLine: Double,
    val signalLine: Double,
    val histogram: Double,
    val signal: IndicatorSignal,
    val description: String
)

/**
 * Technical analysis results for Bollinger Bands.
 */
data class BollingerBandsResult(
    val upperBand: Double,
    val middleBand: Double,
    val lowerBand: Double,
    val bandwidthPercent: Double,
    val signal: IndicatorSignal,
    val description: String
)

/**
 * Service class performing quantitative & technical analysis calculations
 * such as RSI, MACD, EMA, SMA, and Bollinger Bands on stock price series.
 */
class TechnicalAnalysisService {

    /**
     * Calculates Exponential Moving Average (EMA) for a specific period.
     * Formula: EMA_t = (Price_t * k) + (EMA_{t-1} * (1 - k)), where k = 2 / (period + 1)
     */
    fun calculateEMA(prices: List<Double>, period: Int): Double {
        if (prices.isEmpty() || period <= 0) return 0.0
        if (prices.size <= period) return prices.average()

        val k = 2.0 / (period + 1.0)
        // Initialize with SMA of the first `period` elements
        var ema = prices.take(period).average()

        for (i in period until prices.size) {
            ema = (prices[i] * k) + (ema * (1.0 - k))
        }
        return ema
    }

    /**
     * Calculates the full EMA time series over a given price series.
     */
    fun calculateEMASeries(prices: List<Double>, period: Int): List<Double> {
        if (prices.isEmpty() || period <= 0) return emptyList()
        val result = mutableListOf<Double>()
        val k = 2.0 / (period + 1.0)

        var ema = prices.take(period.coerceAtMost(prices.size)).average()
        for (i in prices.indices) {
            if (i < period - 1) {
                result.add(prices.take(i + 1).average())
            } else if (i == period - 1) {
                result.add(ema)
            } else {
                ema = (prices[i] * k) + (ema * (1.0 - k))
                result.add(ema)
            }
        }
        return result
    }

    /**
     * Calculates Simple Moving Average (SMA).
     */
    fun calculateSMA(prices: List<Double>, period: Int): Double {
        if (prices.isEmpty() || period <= 0) return 0.0
        val window = prices.takeLast(period)
        return window.average()
    }

    /**
     * Calculates Relative Strength Index (RSI) using Wilder's smoothing technique.
     * Standard default period is 14.
     */
    fun calculateRSI(prices: List<Double>, period: Int = 14): Double {
        if (prices.size < period + 1) return 50.0

        var gains = 0.0
        var losses = 0.0

        // Calculate initial average gain/loss
        for (i in 1..period) {
            val change = prices[i] - prices[i - 1]
            if (change >= 0) gains += change else losses += -change
        }

        var avgGain = gains / period
        var avgLoss = losses / period

        // Apply Wilder's smoothed moving average for subsequent periods
        for (i in (period + 1) until prices.size) {
            val change = prices[i] - prices[i - 1]
            val gain = if (change > 0) change else 0.0
            val loss = if (change < 0) -change else 0.0

            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
        }

        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        val rsi = 100.0 - (100.0 / (1.0 + rs))
        return rsi.coerceIn(0.0, 100.0)
    }

    /**
     * Calculates MACD (Moving Average Convergence Divergence).
     * Fast Period = 12, Slow Period = 26, Signal Period = 9.
     */
    fun calculateMACD(
        prices: List<Double>,
        fastPeriod: Int = 12,
        slowPeriod: Int = 26,
        signalPeriod: Int = 9
    ): MacdResult {
        if (prices.size < slowPeriod) {
            return MacdResult(
                macdLine = 0.0,
                signalLine = 0.0,
                histogram = 0.0,
                signal = IndicatorSignal.NEUTRAL,
                description = "Insufficient price history for MACD calculation"
            )
        }

        val fastEMASeries = calculateEMASeries(prices, fastPeriod)
        val slowEMASeries = calculateEMASeries(prices, slowPeriod)

        val macdSeries = mutableListOf<Double>()
        for (i in slowPeriod - 1 until prices.size) {
            macdSeries.add(fastEMASeries[i] - slowEMASeries[i])
        }

        val macdLine = macdSeries.lastOrNull() ?: 0.0
        val signalLine = calculateEMA(macdSeries, signalPeriod)
        val histogram = macdLine - signalLine

        val signal = when {
            histogram > 0.5 && macdLine > signalLine -> IndicatorSignal.STRONG_BUY
            histogram > 0 -> IndicatorSignal.BUY
            histogram < -0.5 && macdLine < signalLine -> IndicatorSignal.STRONG_SELL
            histogram < 0 -> IndicatorSignal.SELL
            else -> IndicatorSignal.NEUTRAL
        }

        val description = when {
            macdLine > signalLine && histogram > 0 -> "Bullish MACD crossover: Upward momentum accelerating"
            macdLine < signalLine && histogram < 0 -> "Bearish MACD crossover: Downward distribution pressure"
            else -> "MACD convergence near signal baseline"
        }

        return MacdResult(
            macdLine = macdLine,
            signalLine = signalLine,
            histogram = histogram,
            signal = signal,
            description = description
        )
    }

    /**
     * Calculates Bollinger Bands (20-period SMA, +/- 2 Standard Deviations).
     */
    fun calculateBollingerBands(
        prices: List<Double>,
        period: Int = 20,
        numStdDev: Double = 2.0
    ): BollingerBandsResult {
        if (prices.size < period) {
            val avg = prices.average()
            return BollingerBandsResult(
                upperBand = avg * 1.05,
                middleBand = avg,
                lowerBand = avg * 0.95,
                bandwidthPercent = 10.0,
                signal = IndicatorSignal.NEUTRAL,
                description = "Bollinger baseline established"
            )
        }

        val window = prices.takeLast(period)
        val middleBand = window.average()
        val variance = window.map { (it - middleBand).pow(2) }.average()
        val stdDev = sqrt(variance)

        val upperBand = middleBand + (numStdDev * stdDev)
        val lowerBand = middleBand - (numStdDev * stdDev)
        val bandwidthPercent = if (middleBand > 0) ((upperBand - lowerBand) / middleBand) * 100.0 else 0.0

        val currentPrice = prices.last()
        val signal = when {
            currentPrice <= lowerBand -> IndicatorSignal.STRONG_BUY // Oversold bounce opportunity
            currentPrice >= upperBand -> IndicatorSignal.SELL       // Overbought resistance test
            currentPrice > middleBand -> IndicatorSignal.BUY        // Above 20 SMA
            else -> IndicatorSignal.NEUTRAL
        }

        val description = when {
            currentPrice <= lowerBand -> "Price touching Lower Bollinger Band (Potential mean-reversion bounce)"
            currentPrice >= upperBand -> "Price at Upper Bollinger Band (Testing upper volatility envelope)"
            else -> "Price trading within normal volatility bands"
        }

        return BollingerBandsResult(
            upperBand = upperBand,
            middleBand = middleBand,
            lowerBand = lowerBand,
            bandwidthPercent = bandwidthPercent,
            signal = signal,
            description = description
        )
    }

    /**
     * Generates a comprehensive collection of MarketIndicator models for a given symbol and price history.
     */
    fun generateIndicators(
        symbol: String,
        prices: List<Double>,
        timeframe: TimeFrame = TimeFrame.DAILY
    ): List<MarketIndicator> {
        val indicators = mutableListOf<MarketIndicator>()
        val currentPrice = prices.lastOrNull() ?: 0.0

        // 1. RSI Indicator
        val rsiVal = calculateRSI(prices, 14)
        val rsiSignal = when {
            rsiVal <= 25.0 -> IndicatorSignal.STRONG_BUY
            rsiVal <= 35.0 -> IndicatorSignal.BUY
            rsiVal >= 80.0 -> IndicatorSignal.STRONG_SELL
            rsiVal >= 70.0 -> IndicatorSignal.SELL
            else -> IndicatorSignal.NEUTRAL
        }
        val rsiDesc = when {
            rsiVal < 30.0 -> "RSI oversold ($rsiVal). Value zone."
            rsiVal > 70.0 -> "RSI overbought ($rsiVal). Resistance zone."
            else -> "RSI balanced at ${String.format("%.1f", rsiVal)}"
        }
        indicators.add(
            MarketIndicator(
                symbol = symbol,
                indicatorType = IndicatorType.RSI,
                value = rsiVal,
                signal = rsiSignal,
                description = rsiDesc,
                period = 14,
                timeframe = timeframe
            )
        )

        // 2. MACD Indicator
        val macd = calculateMACD(prices)
        indicators.add(
            MarketIndicator(
                symbol = symbol,
                indicatorType = IndicatorType.MACD,
                value = macd.macdLine,
                secondaryValue = macd.signalLine,
                tertiaryValue = macd.histogram,
                signal = macd.signal,
                description = macd.description,
                timeframe = timeframe
            )
        )

        // 3. EMA 20 Indicator
        val ema20 = calculateEMA(prices, 20)
        val ema20Signal = if (currentPrice >= ema20) IndicatorSignal.BUY else IndicatorSignal.SELL
        indicators.add(
            MarketIndicator(
                symbol = symbol,
                indicatorType = IndicatorType.EMA,
                value = ema20,
                signal = ema20Signal,
                description = if (currentPrice >= ema20) "Trading above 20 EMA short-term trend" else "Below 20 EMA short-term trend",
                period = 20,
                timeframe = timeframe
            )
        )

        // 4. EMA 50 Indicator
        val ema50 = calculateEMA(prices, 50)
        val ema50Signal = if (currentPrice >= ema50) IndicatorSignal.BUY else IndicatorSignal.SELL
        indicators.add(
            MarketIndicator(
                symbol = symbol,
                indicatorType = IndicatorType.EMA,
                value = ema50,
                signal = ema50Signal,
                description = if (currentPrice >= ema50) "Holding above 50 EMA institutional trendline" else "Below 50 EMA institutional trendline",
                period = 50,
                timeframe = timeframe
            )
        )

        // 5. EMA 200 Indicator (Major Golden/Death Cross baseline)
        val ema200 = calculateEMA(prices, 200)
        val ema200Signal = if (currentPrice >= ema200) IndicatorSignal.STRONG_BUY else IndicatorSignal.STRONG_SELL
        indicators.add(
            MarketIndicator(
                symbol = symbol,
                indicatorType = IndicatorType.EMA,
                value = ema200,
                signal = ema200Signal,
                description = if (currentPrice >= ema200) "Macro Bull Market (Above 200 EMA)" else "Macro Bear Phase (Below 200 EMA)",
                period = 200,
                timeframe = timeframe
            )
        )

        // 6. Bollinger Bands Indicator
        val bb = calculateBollingerBands(prices)
        indicators.add(
            MarketIndicator(
                symbol = symbol,
                indicatorType = IndicatorType.BOLLINGER_BANDS,
                value = bb.middleBand,
                secondaryValue = bb.upperBand,
                tertiaryValue = bb.lowerBand,
                signal = bb.signal,
                description = bb.description,
                period = 20,
                timeframe = timeframe
            )
        )

        return indicators
    }

    /**
     * Synthesizes technical indicators into a high-level StockIntelligenceReport.
     */
    fun createIntelligenceReport(
        quote: StockQuote,
        prices: List<Double>
    ): StockIntelligenceReport {
        val indicators = generateIndicators(quote.symbol, prices)

        // Calculate aggregate technical score (0 - 100)
        var buyCount = 0
        var sellCount = 0
        indicators.forEach { ind ->
            when (ind.signal) {
                IndicatorSignal.STRONG_BUY -> buyCount += 2
                IndicatorSignal.BUY -> buyCount += 1
                IndicatorSignal.STRONG_SELL -> sellCount += 2
                IndicatorSignal.SELL -> sellCount += 1
                IndicatorSignal.NEUTRAL -> {}
            }
        }

        val totalWeight = (indicators.size * 2).coerceAtLeast(1)
        val technicalScore = (((buyCount.toDouble() / totalWeight) * 100).toInt() + 20).coerceIn(10, 95)

        val sentiment = when {
            technicalScore >= 75 -> MarketSentiment.VERY_BULLISH
            technicalScore >= 60 -> MarketSentiment.BULLISH
            technicalScore in 45..59 -> MarketSentiment.NEUTRAL
            technicalScore in 30..44 -> MarketSentiment.BEARISH
            else -> MarketSentiment.VERY_BEARISH
        }

        val currentPrice = quote.currentPrice
        val supportLevel = prices.takeLast(20).minOrNull()?.times(0.99) ?: (currentPrice * 0.97)
        val resistanceLevel = prices.takeLast(20).maxOrNull()?.times(1.01) ?: (currentPrice * 1.03)

        val summary = "${quote.companyName} (${quote.symbol}) trading at ${quote.formattedPrice}. " +
                "Technical score: $technicalScore/100 (${sentiment.description}). " +
                "Key Support at ${String.format("%.2f", supportLevel)}, Resistance at ${String.format("%.2f", resistanceLevel)}."

        return StockIntelligenceReport(
            symbol = quote.symbol,
            companyName = quote.companyName,
            currentQuote = quote,
            overallSentiment = sentiment,
            technicalScore = technicalScore,
            keyIndicators = indicators,
            supportLevel = supportLevel,
            resistanceLevel = resistanceLevel,
            aiExecutiveSummary = summary
        )
    }
}
