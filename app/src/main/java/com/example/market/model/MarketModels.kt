package com.example.market.model

data class StockQuote(
    val symbol: String,
    val name: String,
    val exchange: String = "NSE", // NSE or BSE
    val currentPrice: Double,
    val change: Double,
    val changePercent: Double,
    val dayHigh: Double,
    val dayLow: Double,
    val openPrice: Double,
    val previousClose: Double,
    val volume: Long,
    val vwap: Double,
    val high52Week: Double,
    val low52Week: Double,
    val marketCap: String,
    val sector: String,
    val isIndex: Boolean = false,
    val lastUpdated: String = "Live • NSE Data Feed"
)

data class CandleStickData(
    val timestamp: Long,
    val timeLabel: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long
)

data class TechnicalIndicators(
    val symbol: String,
    val currentPrice: Double,
    val rsi14: Double,
    val rsiStatus: String, // "Overbought (>70)", "Oversold (<30)", "Neutral (30-70)"
    val macdLine: Double,
    val signalLine: Double,
    val macdHistogram: Double,
    val macdSignal: String, // "Bullish Crossover", "Bearish Crossover", "Neutral"
    val ema9: Double,
    val ema21: Double,
    val ema50: Double,
    val ema200: Double,
    val emaTrend: String, // "Strong Bullish (Price > All EMAs)", "Bullish", "Bearish", "Death Cross"
    val sma20: Double,
    val sma50: Double,
    val vwap: Double,
    val vwapStatus: String, // "Above VWAP (Intraday Bullish)", "Below VWAP"
    val bollingerUpper: Double,
    val bollingerMiddle: Double,
    val bollingerLower: Double,
    val bollingerBandwidth: Double,
    val pivotPoint: Double,
    val resistance1: Double,
    val resistance2: Double,
    val resistance3: Double,
    val support1: Double,
    val support2: Double,
    val support3: Double,
    val candlestickPattern: String, // "Bullish Hammer", "Bearish Engulfing", "Doji"
    val multiTimeframeAnalysis: Map<String, String>, // "15m" to "Bullish", "1H" to "Bullish", "1D" to "Strong Bullish"
    val overallTechnicalScore: Int // 0 to 100
)

data class OptionStrike(
    val strikePrice: Double,
    // Call Options (CE)
    val callLtp: Double,
    val callOi: Long,
    val callChangeInOi: Long,
    val callIv: Double,
    val callDelta: Double,
    val callTheta: Double,
    // Put Options (PE)
    val putLtp: Double,
    val putOi: Long,
    val putChangeInOi: Long,
    val putIv: Double,
    val putDelta: Double,
    val putTheta: Double,
    val isAtm: Boolean = false
)

data class OptionChainSummary(
    val symbol: String,
    val spotPrice: Double,
    val expiryDate: String,
    val strikes: List<OptionStrike>,
    val putCallRatio: Double, // Total Put OI / Total Call OI
    val pcrSentiment: String, // "Strongly Bullish (>1.3)", "Mildly Bullish (1.0 - 1.3)", "Neutral (0.8 - 1.0)", "Bearish (<0.8)"
    val maxPainStrike: Double,
    val highestCallOiStrike: Double, // Key Resistance
    val highestPutOiStrike: Double, // Key Support
    val totalCallOi: Long,
    val totalPutOi: Long,
    val ivPercentile: Double
)

enum class MarketBias {
    BULLISH, BEARISH, SIDEWAYS_NEUTRAL
}

data class MarketPrediction(
    val symbol: String,
    val currentPrice: Double,
    val predictedBias: MarketBias,
    val upProbability: Int, // e.g. 68%
    val downProbability: Int, // e.g. 18%
    val sidewaysProbability: Int, // e.g. 14%
    val entryZoneMin: Double,
    val entryZoneMax: Double,
    val target1: Double,
    val target2: Double,
    val stopLoss: Double,
    val riskRewardRatio: String, // e.g. "1:2.4"
    val primaryDrivers: List<String>,
    val bullishSignals: List<String>,
    val bearishWarnings: List<String>,
    val invalidationCondition: String,
    val confidenceGrade: String, // "High (A+)", "Moderate (B)", "Speculative"
    val generatedAt: Long = System.currentTimeMillis()
)

data class MarketNewsItem(
    val id: String,
    val headline: String,
    val source: String,
    val timestampText: String,
    val sentiment: String, // "BULLISH", "BEARISH", "NEUTRAL"
    val summary: String,
    val relatedSector: String
)

data class PaperPosition(
    val id: Long = 0,
    val symbol: String,
    val instrumentType: String, // "EQUITY", "CE", "PE"
    val strikePrice: Double = 0.0,
    val quantity: Int,
    val buyPrice: Double,
    val currentPrice: Double,
    val pnl: Double = (currentPrice - buyPrice) * quantity,
    val pnlPercent: Double = if (buyPrice > 0) ((currentPrice - buyPrice) / buyPrice) * 100 else 0.0,
    val timestamp: Long = System.currentTimeMillis()
)
