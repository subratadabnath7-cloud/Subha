package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.JarvisRoomDatabase
import com.example.data.local.StockPriceAlertDao
import com.example.data.local.StockPriceAlertEntity
import com.example.data.model.StockQuote
import com.example.data.repository.StockIntelligenceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

enum class ThresholdDirection(val label: String, val symbolText: String) {
    ABOVE("Above", "≥"),
    BELOW("Below", "≤");

    companion object {
        fun fromRaw(raw: String): ThresholdDirection {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ABOVE
        }
    }
}

data class StockPriceAlertEvent(
    val alertId: Long,
    val symbol: String,
    val direction: ThresholdDirection,
    val thresholdPrice: Double,
    val triggeredPrice: Double,
    val currency: String,
    val message: String,
    val triggeredAt: Long,
    val pushNotificationSent: Boolean
)

fun interface StockNotificationDispatcher {
    fun dispatchPriceAlert(event: StockPriceAlertEvent): Boolean
}

/**
 * Dispatches local Android push notifications on a dedicated high-priority channel
 * when a monitored stock price crosses a user-defined threshold.
 */
class AndroidStockNotificationDispatcher(
    private val context: Context
) : StockNotificationDispatcher {

    companion object {
        const val CHANNEL_ID = "jarvis_stock_alerts"
    }

    init {
        createChannelIfNeeded()
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.stock_alert_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.stock_alert_channel_description)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    override fun dispatchPriceAlert(event: StockPriceAlertEvent): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return false
            }
        }

        return try {
            createChannelIfNeeded()
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("alert_symbol", event.symbol)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                event.alertId.toInt(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val directionVerb = if (event.direction == ThresholdDirection.ABOVE) "crossed above" else "dropped below"
            val title = "JARVIS Alert: ${event.symbol} $directionVerb ${formatPriceWithCurrency(event.thresholdPrice, event.currency)}"

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(event.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(event.message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(
                (10_000 + (event.alertId % 50_000)).toInt(),
                notification
            )
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

/**
 * Monitors tracked stock prices in real time and triggers both local push notifications
 * and in-app HUD alerts whenever a stock crosses a user-defined price threshold.
 */
class StockPriceMonitorService internal constructor(
    private val stockRepo: StockIntelligenceRepository,
    private val alertDao: StockPriceAlertDao,
    private val notificationDispatcher: StockNotificationDispatcher,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    constructor(
        context: Context,
        stockRepo: StockIntelligenceRepository
    ) : this(
        stockRepo = stockRepo,
        alertDao = JarvisRoomDatabase.getInstance(context).stockPriceAlertDao(),
        notificationDispatcher = AndroidStockNotificationDispatcher(context.applicationContext)
    )

    val allAlerts: Flow<List<StockPriceAlertEntity>> = alertDao.observeAllAlerts()

    private val _activeHudAlerts = MutableStateFlow<List<StockPriceAlertEvent>>(emptyList())
    val activeHudAlerts: StateFlow<List<StockPriceAlertEvent>> = _activeHudAlerts.asStateFlow()

    private val _isMonitoring = MutableStateFlow(false)
    val isMonitoring: StateFlow<Boolean> = _isMonitoring.asStateFlow()

    private val _lastCheckedAt = MutableStateFlow<Long?>(null)
    val lastCheckedAt: StateFlow<Long?> = _lastCheckedAt.asStateFlow()

    private var watchJob: Job? = null
    private var pollJob: Job? = null

    fun startMonitoring(
        scope: CoroutineScope,
        pollIntervalMs: Long = 45_000L
    ) {
        if (_isMonitoring.value) return
        _isMonitoring.value = true

        watchJob = scope.launch {
            stockRepo.watchList.collect { quotes ->
                if (quotes.isNotEmpty()) {
                    evaluatePrices(quotes)
                }
            }
        }

        pollJob = scope.launch {
            while (isActive) {
                delay(pollIntervalMs)
                try {
                    val armedSymbols = alertDao.getArmedAlertsList()
                        .map { it.symbol.uppercase() }
                        .distinct()
                    for (symbol in armedSymbols) {
                        stockRepo.refreshStock(symbol)
                    }
                    evaluatePrices(stockRepo.watchList.value)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Graceful handling during offline/intermittent polling
                }
            }
        }
    }

    fun stopMonitoring() {
        watchJob?.cancel()
        pollJob?.cancel()
        watchJob = null
        pollJob = null
        _isMonitoring.value = false
    }

    suspend fun addAlert(
        symbol: String,
        thresholdPrice: Double,
        direction: ThresholdDirection
    ): Long {
        val cleanSymbol = symbol.trim().uppercase()
        if (cleanSymbol.isEmpty() || thresholdPrice <= 0.0) return -1L

        val entry = StockPriceAlertEntity(
            symbol = cleanSymbol,
            thresholdPrice = thresholdPrice,
            direction = direction.name,
            isEnabled = true,
            hasTriggered = false,
            createdAt = timeProvider()
        )
        val id = alertDao.insertAlert(entry)
        return id
    }

    suspend fun setAlertEnabled(id: Long, enabled: Boolean) {
        alertDao.setAlertEnabled(id, enabled)
    }

    suspend fun rearmAlert(id: Long) {
        alertDao.rearmAlert(id)
    }

    suspend fun deleteAlert(id: Long) {
        alertDao.deleteAlertById(id)
        dismissHudAlert(id)
    }

    fun dismissHudAlert(alertId: Long) {
        _activeHudAlerts.update { list -> list.filterNot { it.alertId == alertId } }
    }

    fun dismissAllHudAlerts() {
        _activeHudAlerts.value = emptyList()
    }

    /**
     * Checks all armed thresholds against the supplied quotes and triggers local push notifications
     * plus HUD alert banners for any crossed thresholds.
     */
    suspend fun evaluatePrices(quotes: List<StockQuote>): List<StockPriceAlertEvent> {
        val now = timeProvider()
        _lastCheckedAt.value = now
        val armedAlerts = alertDao.getArmedAlertsList()
        if (armedAlerts.isEmpty()) return emptyList()

        val quoteBySymbol = quotes.associateBy { it.symbol.uppercase() }
        val triggeredEvents = mutableListOf<StockPriceAlertEvent>()

        for (alert in armedAlerts) {
            val quote = quoteBySymbol[alert.symbol.uppercase()] ?: continue
            val direction = ThresholdDirection.fromRaw(alert.direction)
            val crossed = when (direction) {
                ThresholdDirection.ABOVE -> quote.currentPrice >= alert.thresholdPrice
                ThresholdDirection.BELOW -> quote.currentPrice <= alert.thresholdPrice
            }

            if (crossed) {
                alertDao.markAlertTriggered(
                    id = alert.id,
                    triggeredPrice = quote.currentPrice,
                    triggeredAt = now
                )

                val directionLabel = if (direction == ThresholdDirection.ABOVE) "crossed above" else "dropped below"
                val message = "${quote.symbol} spot price ${formatPriceWithCurrency(quote.currentPrice, quote.currency)} " +
                    "$directionLabel threshold ${formatPriceWithCurrency(alert.thresholdPrice, quote.currency)}."

                val baseEvent = StockPriceAlertEvent(
                    alertId = alert.id,
                    symbol = quote.symbol,
                    direction = direction,
                    thresholdPrice = alert.thresholdPrice,
                    triggeredPrice = quote.currentPrice,
                    currency = quote.currency,
                    message = message,
                    triggeredAt = now,
                    pushNotificationSent = false
                )

                val dispatched = notificationDispatcher.dispatchPriceAlert(baseEvent)
                val finalEvent = baseEvent.copy(pushNotificationSent = dispatched)
                triggeredEvents.add(finalEvent)
            }
        }

        if (triggeredEvents.isNotEmpty()) {
            _activeHudAlerts.update { existing ->
                val triggeredIds = triggeredEvents.map { it.alertId }.toSet()
                (triggeredEvents + existing.filterNot { it.alertId in triggeredIds }).take(6)
            }
        }

        return triggeredEvents
    }

    /**
     * Refreshes tracked symbols from the network service and immediately evaluates thresholds.
     */
    suspend fun checkNow(): List<StockPriceAlertEvent> {
        val armedSymbols = alertDao.getArmedAlertsList()
            .map { it.symbol.uppercase() }
            .distinct()
        if (armedSymbols.isEmpty()) {
            stockRepo.refreshActiveMarketFeed()
        } else {
            for (symbol in armedSymbols) {
                stockRepo.refreshStock(symbol)
            }
        }
        return evaluatePrices(stockRepo.watchList.value)
    }
}

private fun formatPriceWithCurrency(price: Double, currency: String): String {
    val prefix = if (currency.equals("USD", ignoreCase = true)) "$" else "₹"
    return "$prefix${String.format(Locale.US, "%,.2f", price)}"
}
