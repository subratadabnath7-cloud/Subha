package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StockQuote
import com.example.data.repository.MarketFeedMode
import com.example.data.repository.MarketFeedStatus
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanLight
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose HUD line chart component rendering real-time equity/index price trends
 * fetched from MarketNetworkService, complete with EMA overlay, translucent neon fill,
 * previous-close baseline, and interactive crosshair scrubbing.
 */
@Composable
fun HudStockTrendChart(
    stockQuote: StockQuote?,
    priceHistory: List<Double>,
    feedStatus: MarketFeedStatus,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showEmaOverlay: Boolean = true
) {
    val cleanPrices = remember(priceHistory) {
        priceHistory.filter { it.isFinite() && it > 0.0 }
    }

    val isBullish = stockQuote?.isBullish ?: run {
        if (cleanPrices.size >= 2) cleanPrices.last() >= cleanPrices.first() else true
    }
    val trendAccent = if (isBullish) JarvisGreen else JarvisRed

    var selectedIndex by remember(stockQuote?.symbol, cleanPrices.size) {
        mutableStateOf<Int?>(null)
    }

    val currencySymbol = if (stockQuote?.currency == "INR") "₹" else "$"
    val priceFormatter = remember(currencySymbol) {
        val locale = if (currencySymbol == "₹") Locale("en", "IN") else Locale.US
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    val emaSeries = remember(cleanPrices, showEmaOverlay) {
        if (showEmaOverlay && cleanPrices.size >= 8) computeEmaSeries(cleanPrices, period = 10) else emptyList()
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hud_stock_trend_chart"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = JarvisSurface.copy(alpha = 0.58f)
        ),
        border = BorderStroke(1.dp, trendAccent.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            // Top Row: Ticker Title, Feed Mode Pill, Spot / Scrubbed Price & Sync Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = "Stock Price Trend",
                        tint = trendAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (stockQuote != null) {
                                    "${stockQuote.symbol} (${stockQuote.exchange.name})"
                                } else {
                                    "MARKET TREND"
                                },
                                color = JarvisTextPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val (feedLabel, feedColor) = when (feedStatus.mode) {
                                MarketFeedMode.LIVE -> "LIVE" to JarvisGreen
                                MarketFeedMode.DELAYED -> "DELAYED" to JarvisAmber
                                MarketFeedMode.CACHED_OFFLINE -> {
                                    if (feedStatus.isPersistedCache) "ROOM CACHE" to JarvisAmber
                                    else "CACHED" to JarvisCyan
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(feedColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                    .testTag("hud_chart_feed_badge")
                            ) {
                                Text(
                                    text = feedLabel,
                                    color = feedColor,
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        val activePointIndex = selectedIndex?.coerceIn(0, (cleanPrices.size - 1).coerceAtLeast(0))
                        val subtitleText = when {
                            activePointIndex != null && cleanPrices.isNotEmpty() -> {
                                val ptPrice = cleanPrices[activePointIndex]
                                "PT #${activePointIndex + 1}/${cleanPrices.size}: $currencySymbol${priceFormatter.format(ptPrice)}"
                            }
                            stockQuote != null -> "${stockQuote.formattedPrice}  ${stockQuote.formattedChange}"
                            else -> "Awaiting market ticker"
                        }
                        Text(
                            text = subtitleText,
                            color = if (activePointIndex != null) JarvisCyanLight else trendAccent,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("hud_chart_refresh_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = JarvisCyanLight,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Market Trend",
                            tint = JarvisCyanLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val chartHeight = if (compact) 110.dp else 148.dp

            if (cleanPrices.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x55040B16)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ShowChart,
                            contentDescription = null,
                            tint = JarvisCyan.copy(alpha = 0.6f),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isRefreshing) "Syncing real-time price curve..." else "Tap refresh to load price trend",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            } else {
                val minPrice = cleanPrices.minOrNull() ?: 0.0
                val maxPrice = cleanPrices.maxOrNull() ?: 0.0
                val prevClose = stockQuote?.previousClose?.takeIf { it > 0.0 } ?: cleanPrices.first()
                val combinedMin = minOf(minPrice, prevClose)
                val combinedMax = maxOf(maxPrice, prevClose)
                val span = (combinedMax - combinedMin).takeIf { it > 1e-6 } ?: (combinedMax * 0.02).coerceAtLeast(1.0)
                val paddedMin = combinedMin - span * 0.10
                val paddedMax = combinedMax + span * 0.10
                val totalSpan = (paddedMax - paddedMin).coerceAtLeast(1e-6)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x66061326),
                                    Color(0x44030812)
                                )
                            )
                        )
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartHeight - 16.dp)
                            .testTag("hud_stock_trend_canvas")
                            .pointerInput(cleanPrices) {
                                detectTapGestures(
                                    onPress = { offset ->
                                        val idx = mapXToIndex(offset.x, size.width.toFloat(), cleanPrices.size)
                                        selectedIndex = idx
                                        tryAwaitRelease()
                                    }
                                )
                            }
                            .pointerInput(cleanPrices) {
                                detectHorizontalDragGestures(
                                    onDragEnd = { },
                                    onHorizontalDrag = { change, _ ->
                                        selectedIndex = mapXToIndex(
                                            change.position.x,
                                            size.width.toFloat(),
                                            cleanPrices.size
                                        )
                                    }
                                )
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || h <= 0f) return@Canvas

                        // 1. Subtle horizontal telemetry grid lines
                        val gridSteps = 3
                        for (g in 0..gridSteps) {
                            val gy = (h / gridSteps) * g
                            drawLine(
                                color = JarvisCyan.copy(alpha = 0.12f),
                                start = Offset(0f, gy),
                                end = Offset(w, gy),
                                strokeWidth = 1f
                            )
                        }

                        // 2. Previous close dashed baseline
                        val prevY = (h - ((prevClose - paddedMin) / totalSpan) * h).toFloat().coerceIn(0f, h)
                        drawLine(
                            color = JarvisTextSecondary.copy(alpha = 0.45f),
                            start = Offset(0f, prevY),
                            end = Offset(w, prevY),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )

                        // 3. Map price points to Canvas coordinates
                        val stepX = w / (cleanPrices.size - 1).coerceAtLeast(1)
                        val points = cleanPrices.mapIndexed { idx, value ->
                            val x = idx * stepX
                            val y = (h - ((value - paddedMin) / totalSpan) * h).toFloat().coerceIn(2f, h - 2f)
                            Offset(x, y)
                        }

                        // Build smooth Bezier line & gradient area fill paths
                        val linePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 1 until points.size) {
                                val prev = points[i - 1]
                                val curr = points[i]
                                val midX = (prev.x + curr.x) / 2f
                                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, h)
                            lineTo(points.first().x, h)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    trendAccent.copy(alpha = 0.30f),
                                    trendAccent.copy(alpha = 0.08f),
                                    Color.Transparent
                                )
                            )
                        )

                        // 4. EMA-10 Cyan Overlay Curve
                        if (emaSeries.size == cleanPrices.size) {
                            val emaPath = Path().apply {
                                val firstY = (h - ((emaSeries.first() - paddedMin) / totalSpan) * h)
                                    .toFloat().coerceIn(2f, h - 2f)
                                moveTo(0f, firstY)
                                for (i in 1 until emaSeries.size) {
                                    val x = i * stepX
                                    val y = (h - ((emaSeries[i] - paddedMin) / totalSpan) * h)
                                        .toFloat().coerceIn(2f, h - 2f)
                                    lineTo(x, y)
                                }
                            }
                            drawPath(
                                path = emaPath,
                                color = JarvisCyan.copy(alpha = 0.65f),
                                style = Stroke(
                                    width = 1.4.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f), 0f)
                                )
                            )
                        }

                        // 5. Outer neon glow + core price trend stroke
                        drawPath(
                            path = linePath,
                            color = trendAccent.copy(alpha = 0.24f),
                            style = Stroke(
                                width = 6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = trendAccent,
                            style = Stroke(
                                width = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // 6. Terminal pulse dot at latest price
                        val lastPt = points.last()
                        drawCircle(
                            color = trendAccent.copy(alpha = 0.32f),
                            radius = 7.dp.toPx(),
                            center = lastPt
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3.dp.toPx(),
                            center = lastPt
                        )

                        // 7. Interactive scrub crosshair & point indicator
                        val activeIdx = selectedIndex?.coerceIn(0, points.lastIndex)
                        if (activeIdx != null) {
                            val pt = points[activeIdx]
                            drawLine(
                                color = JarvisCyanLight.copy(alpha = 0.75f),
                                start = Offset(pt.x, 0f),
                                end = Offset(pt.x, h),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )
                            drawCircle(
                                color = JarvisCyanLight.copy(alpha = 0.35f),
                                radius = 8.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = JarvisCyanLight,
                                radius = 4.dp.toPx(),
                                center = pt
                            )
                        }
                    }

                    // Top-left Legend Chip inside Canvas Container
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x99040B16))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(trendAccent)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "PRICE",
                            color = JarvisTextPrimary,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        if (emaSeries.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(JarvisCyan)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "EMA10",
                                color = JarvisCyanLight,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Range Telemetry Footer (LOW / HIGH / PREV / SAMPLES)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "L: $currencySymbol${priceFormatter.format(minPrice)}",
                        color = JarvisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "H: $currencySymbol${priceFormatter.format(maxPrice)}",
                        color = JarvisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "PREV: $currencySymbol${priceFormatter.format(prevClose)}",
                        color = JarvisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${cleanPrices.size} PTS",
                        color = JarvisCyanLight,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun mapXToIndex(x: Float, width: Float, count: Int): Int {
    if (count <= 1 || width <= 0f) return 0
    val ratio = (x / width).coerceIn(0f, 1f)
    return (ratio * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

private fun computeEmaSeries(prices: List<Double>, period: Int): List<Double> {
    if (prices.isEmpty()) return emptyList()
    val multiplier = 2.0 / (period + 1)
    val result = ArrayList<Double>(prices.size)
    var ema = prices.first()
    result.add(ema)
    for (i in 1 until prices.size) {
        ema = (prices[i] - ema) * multiplier + ema
        result.add(ema)
    }
    return result
}
