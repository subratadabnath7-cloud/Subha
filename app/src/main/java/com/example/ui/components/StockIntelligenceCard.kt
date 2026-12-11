package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.IndicatorSignal
import com.example.data.model.StockIntelligenceReport
import com.example.data.model.StockQuote
import com.example.data.repository.MarketFeedMode
import com.example.data.repository.MarketFeedStatus
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisSurfaceBorder
import com.example.ui.theme.JarvisSurfaceVariant
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary

@Composable
fun StockMarketIntelligenceCard(
    watchList: List<StockQuote>,
    selectedStock: StockQuote?,
    priceHistory: List<Double> = emptyList(),
    pinnedTickers: Set<String> = emptySet(),
    showEmaOverlay: Boolean = true,
    report: StockIntelligenceReport?,
    feedStatus: MarketFeedStatus,
    isRefreshing: Boolean,
    onSelectSymbol: (String) -> Unit,
    onTogglePinSymbol: (String) -> Unit = {},
    onRefreshMarket: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse = rememberHudPulseState(isActive = isRefreshing, label = "StockCardPulse")
    val pulseAccent = if (feedStatus.mode == MarketFeedMode.LIVE) JarvisGreen else JarvisCyan
    Card(
        modifier = modifier
            .fillMaxWidth()
            .hudAmbientGlow(
                glowColor = pulseAccent,
                glowAlpha = pulse.glowAlpha,
                cornerRadius = 14.dp,
                breathingScale = 1f
            )
            .testTag("stock_intelligence_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, pulseAccent.copy(alpha = pulse.borderAlpha))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header: Title, Live/Delayed/Offline Badge, and Refresh Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.ShowChart,
                        contentDescription = "Market Intelligence",
                        tint = JarvisCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MARKET INTELLIGENCE ENGINE",
                        color = JarvisCyanLight,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (badgeText, badgeColor) = when (feedStatus.mode) {
                        MarketFeedMode.LIVE -> "LIVE FEED" to JarvisGreen
                        MarketFeedMode.DELAYED -> "DELAYED" to JarvisAmber
                        MarketFeedMode.CACHED_OFFLINE -> {
                            if (feedStatus.isPersistedCache) "ROOM CACHE" to JarvisAmber
                            else "CACHED" to JarvisTextSecondary
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(badgeColor.copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("stock_card_feed_badge")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .hudDotPulse(pulse)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(badgeColor)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = badgeText,
                            color = badgeColor,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = onRefreshMarket,
                        enabled = !isRefreshing,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("refresh_market_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = JarvisCyan,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sync Live Market Feed",
                                tint = JarvisCyanLight,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Watchlist Symbol Chips (Pinned user tickers sorted first)
            if (watchList.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                val orderedList = watchList.sortedByDescending { pinnedTickers.contains(it.symbol.uppercase()) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    orderedList.forEach { quote ->
                        val isSelected = selectedStock?.symbol == quote.symbol
                        val isPinned = pinnedTickers.contains(quote.symbol.uppercase())
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) JarvisCyan.copy(alpha = 0.2f) else JarvisSurfaceVariant)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) JarvisCyan else JarvisSurfaceBorder,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectSymbol(quote.symbol) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("stock_chip_${quote.symbol.lowercase()}")
                        ) {
                            if (isPinned) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "Pinned Ticker",
                                    tint = JarvisAmber,
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clickable { onTogglePinSymbol(quote.symbol) }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = quote.symbol,
                                color = if (isSelected) JarvisCyanLight else JarvisTextSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (selectedStock != null) {
                Spacer(modifier = Modifier.height(12.dp))
                val trendColor = if (selectedStock.isBullish) JarvisGreen else JarvisRed

                // Spot Price & Delta Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedStock.companyName} • ${selectedStock.exchange.name}",
                            color = JarvisTextSecondary,
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = selectedStock.formattedPrice,
                            color = JarvisTextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(trendColor.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = if (selectedStock.isBullish) {
                                Icons.AutoMirrored.Filled.TrendingUp
                            } else {
                                Icons.AutoMirrored.Filled.TrendingDown
                            },
                            contentDescription = null,
                            tint = trendColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = selectedStock.formattedChange,
                            color = trendColor,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (priceHistory.size >= 2) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HudStockTrendChart(
                        stockQuote = selectedStock,
                        priceHistory = priceHistory,
                        feedStatus = feedStatus,
                        isRefreshing = isRefreshing,
                        onRefresh = onRefreshMarket,
                        compact = true,
                        showEmaOverlay = showEmaOverlay
                    )
                }
            }

            if (report != null) {
                Spacer(modifier = Modifier.height(10.dp))

                // Technical Score Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TECHNICAL SCORE: ${report.technicalScore}/100",
                        color = JarvisTextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = report.overallSentiment.description.uppercase(),
                        color = if (report.technicalScore >= 60) JarvisGreen else if (report.technicalScore < 45) JarvisRed else JarvisAmber,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                LinearProgressIndicator(
                    progress = { report.technicalScore / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (report.technicalScore >= 60) JarvisGreen else if (report.technicalScore < 45) JarvisRed else JarvisAmber,
                    trackColor = JarvisSurfaceBorder
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Key Indicators (RSI, MACD, EMA)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    report.keyIndicators.take(4).forEach { indicator ->
                        val signalColor = when (indicator.signal) {
                            IndicatorSignal.STRONG_BUY, IndicatorSignal.BUY -> JarvisGreen
                            IndicatorSignal.STRONG_SELL, IndicatorSignal.SELL -> JarvisRed
                            IndicatorSignal.NEUTRAL -> JarvisAmber
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(JarvisSurfaceVariant)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${indicator.indicatorType.name} (${indicator.period})",
                                    color = JarvisTextPrimary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = indicator.description,
                                    color = JarvisTextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = String.format("%.2f", indicator.value),
                                    color = JarvisCyanLight,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = indicator.signal.badge,
                                    color = signalColor,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            // Feed status message (e.g. Live, Delayed session, or Room-cached offline fallback notice)
            Text(
                text = feedStatus.message,
                color = if (feedStatus.mode == MarketFeedMode.CACHED_OFFLINE && feedStatus.isPersistedCache) {
                    JarvisAmber
                } else {
                    JarvisTextSecondary
                },
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.testTag("market_feed_status_message")
            )
        }
    }
}
