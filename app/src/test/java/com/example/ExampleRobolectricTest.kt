package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.HudPreferencesManager
import com.example.data.local.HudThemeStyle
import com.example.data.local.JarvisRoomDatabase
import com.example.data.model.StockExchange
import com.example.data.model.StockQuote
import com.example.data.model.VivoDeviceStatus
import com.example.data.repository.DailyGoalRepository
import com.example.data.repository.MarketFeedMode
import com.example.data.repository.MarketFeedStatus
import com.example.data.repository.OfflineCommandRepository
import com.example.data.repository.OfflineExecutionResult
import com.example.device.BatteryDrainMonitor
import com.example.device.FlashlightManager
import com.example.device.PomodoroTimerManager
import com.example.device.VivoDeviceManager
import com.example.ui.components.FuturisticHudOverlay
import com.example.ui.components.HudAudioWaveform
import com.example.ui.components.HudStockTrendChart
import com.example.voice.JarvisTtsManager
import com.example.voice.SpeechRecognitionState
import com.example.voice.SupportedVoiceLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Jarvis AI", appName)
  }

  @Test
  fun `pomodoro timer formatting and progress`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manager = PomodoroTimerManager(context)
    manager.startFocusSession(25)

    assertEquals("25:00", manager.getFormattedTime())
    assertTrue(manager.isRunning.value)
    assertEquals(0f, manager.getProgress(), 0.01f)

    manager.stop()
    assertEquals(false, manager.isRunning.value)
  }

  @Test
  fun `voice personality profiles contain JARVIS classic`() {
    val profiles = JarvisTtsManager.PROFILES
    assertTrue(profiles.isNotEmpty())
    val classic = profiles.firstOrNull { it.id == "JARVIS_CLASSIC" }
    assertNotNull(classic)
    assertEquals("JARVIS Classic", classic?.name)
  }

  @Test
  fun `room database initial seeding contains multilingual commands`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = JarvisRoomDatabase.getInstance(context)
    JarvisRoomDatabase.seedInitialData(db)

    val count = db.offlineCommandDao().countCommands()
    assertTrue(count > 0)

    val commands = db.offlineCommandDao().getAllCommandsList()
    val hasEnglish = commands.any { it.language == "en" }
    val hasHindi = commands.any { it.language == "hi" }
    val hasBengali = commands.any { it.language == "bn" }

    assertTrue("Must contain English commands", hasEnglish)
    assertTrue("Must contain Hindi commands", hasHindi)
    assertTrue("Must contain Bengali commands", hasBengali)
  }

  @Test
  fun `daily goal repository adds and toggles goal`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = DailyGoalRepository(context)

    val goalId = repo.addGoal("Refine Jarvis Neural Engine", "Productivity")
    assertTrue(goalId > 0)

    val goals = repo.todayGoals.first()
    val added = goals.firstOrNull { it.id == goalId }
    assertNotNull(added)
    assertEquals("Refine Jarvis Neural Engine", added?.title)
    assertEquals(false, added?.isCompleted)

    repo.toggleGoal(goalId, true)
    val updatedGoals = repo.todayGoals.first()
    val updated = updatedGoals.firstOrNull { it.id == goalId }
    assertEquals(true, updated?.isCompleted)

    repo.deleteGoal(goalId)
  }

  @Test
  fun `offline command repository matches voice commands in English, Hindi, and Bengali`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val flashManager = FlashlightManager(context)
    val vivoManager = VivoDeviceManager(context)
    val repo = OfflineCommandRepository(context, flashManager, vivoManager)

    // English Match
    val enResult = repo.matchAndExecuteOffline("turn on flashlight", "en")
    assertTrue(enResult is OfflineExecutionResult.Success)
    assertEquals("FLASHLIGHT_ON", (enResult as OfflineExecutionResult.Success).actionType)

    // Hindi Match
    val hiResult = repo.matchAndExecuteOffline("टॉर्च चालू करो", "hi")
    assertTrue(hiResult is OfflineExecutionResult.Success)
    assertEquals("FLASHLIGHT_ON", (hiResult as OfflineExecutionResult.Success).actionType)

    // Bengali Match
    val bnResult = repo.matchAndExecuteOffline("টর্চ জ্বালাও", "bn")
    assertTrue(bnResult is OfflineExecutionResult.Success)
    assertEquals("FLASHLIGHT_ON", (bnResult as OfflineExecutionResult.Success).actionType)
  }

  @Test
  fun `battery drain monitor initialized nominal state`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val monitor = BatteryDrainMonitor(context)

    assertTrue(monitor.currentLevel.value in 0..100)
    assertNotNull(monitor.drainPatternDescription.value)
  }

  @Test
  fun `stock quote bullish and price formatting verification`() {
    val quote = com.example.data.model.StockQuote(
      symbol = "RELIANCE",
      companyName = "Reliance Industries Ltd",
      exchange = com.example.data.model.StockExchange.NSE,
      currentPrice = 2950.50,
      change = 35.50,
      changePercent = 1.22,
      currency = "INR"
    )

    assertTrue(quote.isBullish)
    assertTrue(quote.formattedPrice.contains("2,950.50"))
    assertTrue(quote.formattedChange.contains("+35.50"))
  }

  @Test
  fun `market indicator calculation and signal verification`() {
    val indicator = com.example.data.model.MarketIndicator(
      symbol = "NIFTY50",
      indicatorType = com.example.data.model.IndicatorType.RSI,
      value = 68.5,
      signal = com.example.data.model.IndicatorSignal.BUY,
      description = "Overbought approaching bullish expansion"
    )

    assertEquals("NIFTY50", indicator.symbol)
    assertEquals(com.example.data.model.IndicatorSignal.BUY, indicator.signal)
    assertEquals("BUY", indicator.signal.badge)
  }

  @Test
  fun `option chain PCR and sentiment verification`() {
    val call = com.example.data.model.OptionContract(
      contractId = "NIFTY26NOV24500CE",
      optionType = com.example.data.model.OptionType.CALL,
      strikePrice = 24500.0,
      lastPrice = 145.20,
      openInterest = 1250000L
    )

    val put = com.example.data.model.OptionContract(
      contractId = "NIFTY26NOV24500PE",
      optionType = com.example.data.model.OptionType.PUT,
      strikePrice = 24500.0,
      lastPrice = 85.40,
      openInterest = 1600000L
    )

    val strike = com.example.data.model.OptionStrike(
      strikePrice = 24500.0,
      call = call,
      put = put
    )

    val optionChain = com.example.data.model.OptionChain(
      underlyingSymbol = "NIFTY",
      underlyingSpotPrice = 24520.0,
      expiryDate = "2026-11-26",
      lotSize = 25,
      strikes = listOf(strike),
      putCallRatio = 1.28,
      sentiment = com.example.data.model.MarketSentiment.BULLISH
    )

    assertTrue(optionChain.isPCRBullish)
    assertEquals(1, optionChain.strikes.size)
    assertEquals(24500.0, optionChain.strikes[0].strikePrice, 0.001)
    assertEquals(145.20, optionChain.strikes[0].call?.lastPrice ?: 0.0, 0.001)
  }

  @Test
  fun `technical analysis service computes RSI, MACD, and EMA accurately`() {
    val service = com.example.service.TechnicalAnalysisService()
    val uptrendPrices = (1..40).map { 100.0 + it * 1.5 }

    val rsi = service.calculateRSI(uptrendPrices, 14)
    val ema20 = service.calculateEMA(uptrendPrices, 20)
    val macd = service.calculateMACD(uptrendPrices)

    assertTrue("Uptrend RSI should be > 70", rsi > 70.0)
    assertTrue("EMA20 should be positive and below latest close", ema20 > 100.0 && ema20 < uptrendPrices.last())
    assertTrue("MACD line in steady uptrend should be positive", macd.macdLine > 0.0)
  }

  @Test
  fun `market network service handles live, delayed, and missing market data`() = runBlocking {
    val nowSec = 1763000000L
    val fakeApi = object : com.example.network.MarketApiService {
      override suspend fun getMarketChart(
        symbol: String,
        interval: String,
        range: String
      ): retrofit2.Response<com.example.network.YahooChartResponse> {
        return when (symbol) {
          "^NSEI" -> {
            val responseBody = com.example.network.YahooChartResponse(
              chart = com.example.network.ChartContainer(
                result = listOf(
                  com.example.network.ChartResult(
                    meta = com.example.network.ChartMeta(
                      symbol = "^NSEI",
                      longName = "NIFTY 50",
                      currency = "INR",
                      exchangeName = "NSI",
                      regularMarketPrice = 24610.50,
                      previousClose = 24500.00,
                      regularMarketTime = nowSec - 60, // 1 min ago -> LIVE
                      marketState = "REGULAR"
                    ),
                    indicators = com.example.network.ChartIndicators(
                      quote = listOf(
                        com.example.network.QuoteOhlcv(
                          close = listOf(24400.0, 24450.0, 24500.0, 24550.0, 24610.50)
                        )
                      )
                    )
                  )
                )
              )
            )
            retrofit2.Response.success(responseBody)
          }
          "RELIANCE.NS" -> {
            val responseBody = com.example.network.YahooChartResponse(
              chart = com.example.network.ChartContainer(
                result = listOf(
                  com.example.network.ChartResult(
                    meta = com.example.network.ChartMeta(
                      symbol = "RELIANCE.NS",
                      longName = "Reliance Industries",
                      currency = "INR",
                      exchangeName = "NSI",
                      regularMarketPrice = 2960.0,
                      previousClose = 2950.0,
                      regularMarketTime = nowSec - 3600, // 1 hr ago -> DELAYED
                      marketState = "CLOSED"
                    ),
                    indicators = com.example.network.ChartIndicators(
                      quote = listOf(
                        com.example.network.QuoteOhlcv(
                          close = listOf(2940.0, 2950.0, 2960.0)
                        )
                      )
                    )
                  )
                )
              )
            )
            retrofit2.Response.success(responseBody)
          }
          "RATELIMIT" -> {
            retrofit2.Response.error(
              429,
              okhttp3.ResponseBody.create(null, "Too Many Requests")
            )
          }
          else -> {
            throw java.net.UnknownHostException("Offline")
          }
        }
      }
    }

    val service = com.example.network.MarketNetworkService(
      apiService = fakeApi,
      timeProvider = { nowSec * 1000L }
    )

    // 1. Live result
    val liveResult = service.fetchMarketQuote("NIFTY50")
    assertTrue(liveResult is com.example.network.MarketDataResult.Live)
    assertEquals(24610.50, (liveResult as com.example.network.MarketDataResult.Live).data.currentPrice, 0.01)

    // 2. Delayed result
    val delayedResult = service.fetchMarketQuote("RELIANCE")
    assertTrue(delayedResult is com.example.network.MarketDataResult.Delayed)
    assertTrue((delayedResult as com.example.network.MarketDataResult.Delayed).delayReason.contains("CLOSED"))

    // 3. Rate-limited missing result
    val rateLimitedResult = service.fetchMarketQuote("RATELIMIT")
    assertTrue(rateLimitedResult is com.example.network.MarketDataResult.Missing)
    assertEquals(
      com.example.network.MarketErrorType.RATE_LIMITED,
      (rateLimitedResult as com.example.network.MarketDataResult.Missing).errorType
    )

    // 4. Network error missing result + repository fallback check
    val offlineResult = service.fetchMarketQuote("TCS")
    assertTrue(offlineResult is com.example.network.MarketDataResult.Missing)
    assertEquals(
      com.example.network.MarketErrorType.NETWORK_UNAVAILABLE,
      (offlineResult as com.example.network.MarketDataResult.Missing).errorType
    )

    val repo = com.example.data.repository.StockIntelligenceRepository(marketNetworkService = service)
    repo.refreshStock("TCS")
    assertEquals(
      com.example.data.repository.MarketFeedMode.CACHED_OFFLINE,
      repo.marketFeedStatus.value.mode
    )
    assertNotNull(repo.getStockBySymbol("TCS"))
  }

  @Test
  fun `speech manager configures recognizer intents for English, Hindi, and Bengali`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val speechManager = com.example.voice.SpeechManager(context)

    val enIntent = speechManager.createSpeechIntent("en")
    assertEquals("en-US", enIntent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
    assertEquals("en-US", speechManager.activeLanguageTag.value)

    val hiIntent = speechManager.createSpeechIntent("hi")
    assertEquals("hi-IN", hiIntent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
    assertEquals("hi-IN", speechManager.activeLanguageTag.value)

    val bnIntent = speechManager.createSpeechIntent("bn")
    assertEquals("bn-IN", bnIntent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
    assertEquals("bn-IN", speechManager.activeLanguageTag.value)
  }

  @Test
  @Config(qualifiers = "w411dp-h2800dp")
  fun `futuristic hud overlay renders neon telemetry and responds to interactions`() {
    var micToggled = false
    var dismissed = false
    var triggeredCommand = ""
    var selectedTheme: HudThemeStyle? = null
    var selectedTicker = ""

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      FuturisticHudOverlay(
        visible = true,
        isListening = true,
        isSpeaking = false,
        isProcessing = false,
        isOnline = true,
        rmsLevel = 0.65f,
        speechTranscript = "Turn on flashlight",
        streamingResponse = null,
        statusNotice = "System nominal",
        selectedLanguage = "en",
        deviceStatus = VivoDeviceStatus(
          batteryLevel = 88,
          isTorchOn = true
        ),
        pomodoroFormatted = "24:30",
        isPomodoroRunning = true,
        activeStock = StockQuote(
          symbol = "NIFTY50",
          companyName = "NIFTY 50 Index",
          exchange = StockExchange.NSE,
          currentPrice = 24610.50,
          change = 110.50,
          changePercent = 0.45,
          currency = "INR"
        ),
        activeStockPriceHistory = listOf(24450.0, 24490.0, 24530.0, 24580.0, 24610.50),
        watchList = listOf(
          StockQuote(symbol = "NIFTY50", companyName = "NIFTY 50 Index", currentPrice = 24610.50),
          StockQuote(symbol = "AAPL", companyName = "Apple Inc.", exchange = StockExchange.NASDAQ, currentPrice = 228.50)
        ),
        themeStyle = HudThemeStyle.CYBER_CYAN,
        marketFeedStatus = MarketFeedStatus(mode = MarketFeedMode.LIVE),
        onSelectTicker = { selectedTicker = it },
        onSelectTheme = { selectedTheme = it },
        onMicToggle = { micToggled = true },
        onQuickCommand = { triggeredCommand = it },
        onDismiss = { dismissed = true }
      )
    }

    composeTestRule.mainClock.advanceTimeBy(300)

    composeTestRule.onNodeWithTag("futuristic_hud_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithText("J.A.R.V.I.S // HUD VISOR").assertIsDisplayed()
    composeTestRule.onNodeWithText("88%").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("ON")[0].assertIsDisplayed()
    composeTestRule.onNodeWithText("24:30").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_audio_waveform").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_audio_waveform_canvas").assertIsDisplayed()
    composeTestRule.onNodeWithText("STT STREAM ACTIVE").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_stock_trend_chart").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_stock_trend_canvas").assertIsDisplayed()
    composeTestRule.onNodeWithText("NIFTY50 (NSE)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_overlay_quick_actions_row").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_quick_action_flashlight").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_quick_action_maps").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_quick_action_timer").assertIsDisplayed()

    composeTestRule.onNodeWithTag("hud_theme_chip_stark_amber").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(HudThemeStyle.STARK_AMBER, selectedTheme)

    composeTestRule.onNodeWithTag("hud_overlay_ticker_aapl").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals("AAPL", selectedTicker)

    composeTestRule.onNodeWithTag("hud_overlay_arc_core").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertTrue(micToggled)

    composeTestRule.onNodeWithTag("hud_overlay_quick_cmd_0").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals("Turn on flashlight", triggeredCommand)

    composeTestRule.onNodeWithTag("close_hud_overlay_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertTrue(dismissed)
  }

  @Test
  fun `futuristic hud overlay is hidden when visible is false`() {
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      FuturisticHudOverlay(
        visible = false,
        isListening = false,
        isSpeaking = false,
        isProcessing = false,
        isOnline = false,
        rmsLevel = 0f,
        speechTranscript = "",
        streamingResponse = null,
        statusNotice = "Standby",
        selectedLanguage = "en",
        deviceStatus = VivoDeviceStatus(),
        pomodoroFormatted = "25:00",
        isPomodoroRunning = false,
        activeStock = null,
        onMicToggle = {},
        onQuickCommand = {},
        onDismiss = {}
      )
    }

    composeTestRule.mainClock.advanceTimeBy(300)
    composeTestRule.onNodeWithTag("futuristic_hud_overlay").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hud stock trend chart renders network price trend and triggers refresh`() = runBlocking {
    val nowSec = 1763000000L
    val closesFromApi = listOf(24380.0, 24410.0, 24450.0, 24495.0, 24530.0, 24565.0, 24590.0, 24620.0)
    val fakeApi = object : com.example.network.MarketApiService {
      override suspend fun getMarketChart(
        symbol: String,
        interval: String,
        range: String
      ): retrofit2.Response<com.example.network.YahooChartResponse> {
        val responseBody = com.example.network.YahooChartResponse(
          chart = com.example.network.ChartContainer(
            result = listOf(
              com.example.network.ChartResult(
                meta = com.example.network.ChartMeta(
                  symbol = "^NSEI",
                  longName = "NIFTY 50",
                  currency = "INR",
                  exchangeName = "NSI",
                  regularMarketPrice = 24620.0,
                  previousClose = 24380.0,
                  regularMarketTime = nowSec - 30,
                  marketState = "REGULAR"
                ),
                indicators = com.example.network.ChartIndicators(
                  quote = listOf(com.example.network.QuoteOhlcv(close = closesFromApi))
                )
              )
            )
          )
        )
        return retrofit2.Response.success(responseBody)
      }
    }

    val service = com.example.network.MarketNetworkService(
      apiService = fakeApi,
      timeProvider = { nowSec * 1000L }
    )
    val repo = com.example.data.repository.StockIntelligenceRepository(marketNetworkService = service)
    repo.refreshStock("NIFTY50")

    val syncedTrend = repo.selectedPriceTrend.value
    assertEquals(closesFromApi, syncedTrend)

    var refreshClicked = false
    composeTestRule.setContent {
      HudStockTrendChart(
        stockQuote = repo.selectedStock.value,
        priceHistory = syncedTrend,
        feedStatus = repo.marketFeedStatus.value,
        isRefreshing = false,
        onRefresh = { refreshClicked = true }
      )
    }

    composeTestRule.onNodeWithTag("hud_stock_trend_chart").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_stock_trend_canvas").assertIsDisplayed()
    composeTestRule.onNodeWithText("NIFTY50 (NSE)").assertIsDisplayed()
    composeTestRule.onNodeWithText("LIVE").assertIsDisplayed()
    composeTestRule.onNodeWithText("PRICE").assertIsDisplayed()
    composeTestRule.onNodeWithText("EMA10").assertIsDisplayed()
    composeTestRule.onNodeWithText("8 PTS").assertIsDisplayed()

    composeTestRule.onNodeWithTag("hud_chart_refresh_button").performClick()
    assertTrue(refreshClicked)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hud stock trend chart displays empty state when insufficient points`() {
    composeTestRule.setContent {
      HudStockTrendChart(
        stockQuote = null,
        priceHistory = emptyList(),
        feedStatus = MarketFeedStatus(mode = MarketFeedMode.CACHED_OFFLINE),
        isRefreshing = false,
        onRefresh = {}
      )
    }

    composeTestRule.onNodeWithTag("hud_stock_trend_chart").assertIsDisplayed()
    composeTestRule.onNodeWithText("Tap refresh to load price trend").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hud audio waveform reacts dynamically to speech to text rms levels`() {
    var rmsState by mutableFloatStateOf(0.85f)
    var sttState by mutableStateOf<SpeechRecognitionState>(
      SpeechRecognitionState.Listening(SupportedVoiceLanguage.ENGLISH)
    )
    var listeningFlag by mutableStateOf(true)

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      HudAudioWaveform(
        rmsLevel = rmsState,
        isListening = listeningFlag,
        recognitionState = sttState
      )
    }

    composeTestRule.mainClock.advanceTimeBy(150)

    composeTestRule.onNodeWithTag("hud_audio_waveform").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_audio_waveform_canvas").assertIsDisplayed()
    composeTestRule.onNodeWithText("STT STREAM ACTIVE").assertIsDisplayed()
    composeTestRule.onNodeWithText("INPUT GAIN: 85%").assertIsDisplayed()

    // Switch Speech-to-Text service to Idle
    listeningFlag = false
    rmsState = 0f
    sttState = SpeechRecognitionState.Idle

    composeTestRule.mainClock.advanceTimeBy(150)

    composeTestRule.onNodeWithText("AUDIO STANDBY").assertIsDisplayed()
    composeTestRule.onNodeWithText("GAIN: 5%").assertIsDisplayed()
  }

  @Test
  fun `hud preferences datastore persists tickers, theme, and overlay settings across restarts`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testPrefsFile = java.io.File(context.filesDir, "test_hud_prefs_${System.nanoTime()}.preferences_pb")
    val job1 = kotlinx.coroutines.SupervisorJob()
    val storeScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job1)

    val firstStore = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = storeScope,
      produceFile = { testPrefsFile }
    )
    val manager1 = HudPreferencesManager(firstStore)
    manager1.saveSelectedTicker("NVDA")
    manager1.togglePinnedTicker("TCS")
    manager1.saveThemeStyle(HudThemeStyle.EMERALD_MATRIX)
    manager1.saveHudOverlayOpen(true)
    manager1.saveShowEmaOverlay(false)
    job1.cancel()

    // Simulate app restart with a fresh DataStore instance reading the persisted file
    val job2 = kotlinx.coroutines.SupervisorJob()
    val restartScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job2)
    val secondStore = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = restartScope,
      produceFile = { testPrefsFile }
    )
    val manager2 = HudPreferencesManager(secondStore)
    val restored = manager2.preferencesFlow.first()

    assertEquals("NVDA", restored.selectedTicker)
    assertTrue(restored.pinnedTickers.contains("TCS"))
    assertEquals(HudThemeStyle.EMERALD_MATRIX, restored.themeStyle)
    assertEquals(true, restored.hudOverlayOpen)
    assertEquals(false, restored.showEmaOverlay)

    job2.cancel()
    testPrefsFile.delete()
  }

  @Test
  fun `voice command history repository records, deduplicates, pins, and clears commands`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val inMemoryDb = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.JarvisRoomDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val repo = com.example.data.repository.VoiceCommandHistoryRepository(inMemoryDb.voiceCommandHistoryDao())

      // 1. Record first command
      val firstId = repo.recordCommand(
        commandText = "Turn on flashlight",
        language = "en",
        actionCategory = "device_control",
        responseSummary = "Flashlight engaged, sir.",
        timestamp = 1000L
      )
      assertTrue(firstId > 0L)

      // 2. Record second distinct command at later timestamp
      val secondId = repo.recordCommand(
        commandText = "Analyze NIFTY50",
        language = "en",
        actionCategory = "stock_analysis",
        responseSummary = "Bullish RSI momentum",
        timestamp = 2000L
      )
      assertTrue(secondId > 0L)

      // 3. Repeat first command (case-insensitive deduplication & executedCount increment)
      repo.recordCommand(
        commandText = "turn on flashlight",
        language = "hi",
        actionCategory = "device_control",
        responseSummary = "Torch active",
        timestamp = 3000L
      )

      val afterRepeat = repo.recentCommands.first()
      assertEquals(2, afterRepeat.size)
      assertEquals(firstId, afterRepeat.first().id)
      assertEquals(2, afterRepeat.first().executedCount)
      assertEquals("hi", afterRepeat.first().language)

      // 4. Pin the older stock command so it floats above newer unpinned entries
      repo.setPinned(secondId, true)
      val afterPin = repo.recentCommands.first()
      assertEquals(secondId, afterPin.first().id)
      assertTrue(afterPin.first().isPinned)

      // 5. Delete single entry and clear all
      repo.deleteEntry(firstId)
      assertEquals(1, repo.getRecentCommandsSnapshot().size)

      repo.clearHistory()
      assertEquals(0, repo.getRecentCommandsSnapshot().size)
    } finally {
      inMemoryDb.close()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `recent commands card displays room history and triggers repeat, pin, delete, and clear actions`() {
    val sampleHistory = listOf(
      com.example.data.local.VoiceCommandHistoryEntity(
        id = 101L,
        commandText = "Turn on flashlight",
        language = "en",
        actionCategory = "device_control",
        responseSummary = "Flashlight engaged, sir.",
        executedCount = 2,
        isPinned = false,
        executedAt = System.currentTimeMillis()
      ),
      com.example.data.local.VoiceCommandHistoryEntity(
        id = 102L,
        commandText = "Analyze NIFTY50",
        language = "hi",
        actionCategory = "stock_analysis",
        responseSummary = "RSI 64.2 • Bullish",
        executedCount = 1,
        isPinned = true,
        executedAt = System.currentTimeMillis() - 60_000L
      )
    )

    var repeatedId = -1L
    var toggledPinId = -1L
    var deletedId = -1L
    var clearedAll = false

    composeTestRule.setContent {
      com.example.ui.components.RecentCommandsCard(
        commands = sampleHistory,
        onRepeatCommand = { repeatedId = it.id },
        onTogglePin = { toggledPinId = it.id },
        onDeleteEntry = { deletedId = it },
        onClearAll = { clearedAll = true }
      )
    }

    composeTestRule.onNodeWithTag("recent_voice_commands_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("RECENT VOICE COMMANDS").assertIsDisplayed()
    composeTestRule.onNodeWithText("Turn on flashlight").assertIsDisplayed()
    composeTestRule.onNodeWithText("×2").assertIsDisplayed()
    composeTestRule.onNodeWithText("DEVICE").assertIsDisplayed()
    composeTestRule.onNodeWithText("Analyze NIFTY50").assertIsDisplayed()

    composeTestRule.onNodeWithTag("repeat_history_button_101").performClick()
    assertEquals(101L, repeatedId)

    composeTestRule.onNodeWithTag("pin_history_button_101").performClick()
    assertEquals(101L, toggledPinId)

    composeTestRule.onNodeWithTag("delete_history_button_102").performClick()
    assertEquals(102L, deletedId)

    composeTestRule.onNodeWithTag("clear_voice_history_button").performClick()
    assertTrue(clearedAll)
  }

  @Test
  fun `stock price monitor service triggers push notification and hud alert when threshold crossed`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val inMemoryDb = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      JarvisRoomDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      // Grant POST_NOTIFICATIONS on Robolectric runtime so AndroidStockNotificationDispatcher posts real notification
      val app = org.robolectric.Shadows.shadowOf(context as android.app.Application)
      app.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

      val stockRepo = com.example.data.repository.StockIntelligenceRepository()
      val dispatcher = com.example.service.AndroidStockNotificationDispatcher(context)
      val monitor = com.example.service.StockPriceMonitorService(
        stockRepo = stockRepo,
        alertDao = inMemoryDb.stockPriceAlertDao(),
        notificationDispatcher = dispatcher
      )

      val aboveAlertId = monitor.addAlert(
        symbol = "NIFTY50",
        thresholdPrice = 24600.0,
        direction = com.example.service.ThresholdDirection.ABOVE
      )
      val belowAlertId = monitor.addAlert(
        symbol = "AAPL",
        thresholdPrice = 220.0,
        direction = com.example.service.ThresholdDirection.BELOW
      )
      assertTrue(aboveAlertId > 0L)
      assertTrue(belowAlertId > 0L)

      // 1. Price below target for NIFTY50 and above target for AAPL -> should NOT trigger
      val initialEvents = monitor.evaluatePrices(
        listOf(
          StockQuote(symbol = "NIFTY50", companyName = "NIFTY 50", currentPrice = 24520.0, currency = "INR"),
          StockQuote(symbol = "AAPL", companyName = "Apple Inc.", currentPrice = 228.50, currency = "USD")
        )
      )
      assertTrue(initialEvents.isEmpty())
      assertTrue(monitor.activeHudAlerts.value.isEmpty())

      // 2. NIFTY50 crosses above 24600 -> triggers both local push notification and HUD alert
      val crossedEvents = monitor.evaluatePrices(
        listOf(
          StockQuote(symbol = "NIFTY50", companyName = "NIFTY 50", currentPrice = 24645.25, currency = "INR"),
          StockQuote(symbol = "AAPL", companyName = "Apple Inc.", currentPrice = 225.00, currency = "USD")
        )
      )
      assertEquals(1, crossedEvents.size)
      assertEquals("NIFTY50", crossedEvents.first().symbol)
      assertTrue(crossedEvents.first().pushNotificationSent)
      assertEquals(1, monitor.activeHudAlerts.value.size)

      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
      val postedNotifications = org.robolectric.Shadows.shadowOf(notificationManager).allNotifications
      assertTrue("Local stock push notification should be posted", postedNotifications.isNotEmpty())

      // 3. Re-evaluating same price should NOT double-fire because alert was marked triggered
      val repeatCheck = monitor.evaluatePrices(
        listOf(
          StockQuote(symbol = "NIFTY50", companyName = "NIFTY 50", currentPrice = 24650.0, currency = "INR")
        )
      )
      assertTrue(repeatCheck.isEmpty())

      // 4. Re-arming allows future crossings, and dismissing removes from HUD banner
      monitor.dismissHudAlert(aboveAlertId)
      assertTrue(monitor.activeHudAlerts.value.isEmpty())

      monitor.rearmAlert(aboveAlertId)
      val rearmedTrigger = monitor.evaluatePrices(
        listOf(
          StockQuote(symbol = "NIFTY50", companyName = "NIFTY 50", currentPrice = 24660.0, currency = "INR")
        )
      )
      assertEquals(1, rearmedTrigger.size)
    } finally {
      inMemoryDb.close()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h1100dp")
  fun `stock price alerts card and hud banner support configuring, dismissing, and rearming alerts`() {
    var addedSymbol = ""
    var addedThreshold = 0.0
    var addedDirection: com.example.service.ThresholdDirection? = null
    var rearmedId = -1L
    var deletedId = -1L
    var dismissedBannerId = -1L
    var checkNowClicked = false

    val sampleQuote = StockQuote(
      symbol = "NVDA",
      companyName = "NVIDIA Corporation",
      exchange = StockExchange.NASDAQ,
      currentPrice = 142.20,
      currency = "USD"
    )
    val sampleAlerts = listOf(
      com.example.data.local.StockPriceAlertEntity(
        id = 10L,
        symbol = "NVDA",
        thresholdPrice = 150.00,
        direction = "ABOVE",
        isEnabled = true,
        hasTriggered = false
      ),
      com.example.data.local.StockPriceAlertEntity(
        id = 11L,
        symbol = "AAPL",
        thresholdPrice = 220.00,
        direction = "BELOW",
        isEnabled = false,
        hasTriggered = true,
        lastTriggeredPrice = 219.40
      )
    )
    val sampleBanner = listOf(
      com.example.service.StockPriceAlertEvent(
        alertId = 11L,
        symbol = "AAPL",
        direction = com.example.service.ThresholdDirection.BELOW,
        thresholdPrice = 220.00,
        triggeredPrice = 219.40,
        currency = "USD",
        message = "AAPL spot price $219.40 dropped below threshold $220.00.",
        triggeredAt = System.currentTimeMillis(),
        pushNotificationSent = true
      )
    )

    composeTestRule.setContent {
      androidx.compose.foundation.layout.Column {
        com.example.ui.components.StockHudAlertBanner(
          alerts = sampleBanner,
          onDismissAlert = { dismissedBannerId = it },
          onDismissAll = {}
        )
        com.example.ui.components.StockPriceAlertsCard(
          selectedStock = sampleQuote,
          alerts = sampleAlerts,
          isMonitoring = true,
          hasNotificationPermission = true,
          onRequestNotificationPermission = {},
          onAddAlert = { symbol, threshold, direction ->
            addedSymbol = symbol
            addedThreshold = threshold
            addedDirection = direction
          },
          onToggleAlertEnabled = { _, _ -> },
          onRearmAlert = { rearmedId = it },
          onDeleteAlert = { deletedId = it },
          onCheckNow = { checkNowClicked = true }
        )
      }
    }

    composeTestRule.onNodeWithTag("stock_hud_alert_banner").assertIsDisplayed()
    composeTestRule.onNodeWithText("HUD PRICE ALERT TRIGGERED (1)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dismiss_hud_alert_11").performClick()
    assertEquals(11L, dismissedBannerId)

    composeTestRule.onNodeWithTag("stock_price_alerts_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("alert_direction_below").performClick()
    composeTestRule.onNodeWithTag("add_stock_alert_button").performClick()
    assertEquals("NVDA", addedSymbol)
    assertEquals(com.example.service.ThresholdDirection.BELOW, addedDirection)
    assertTrue(addedThreshold > 0.0)

    composeTestRule.onNodeWithTag("toggle_stock_alert_11").performClick()
    assertEquals(11L, rearmedId)

    composeTestRule.onNodeWithTag("delete_stock_alert_10").performClick()
    assertEquals(10L, deletedId)

    composeTestRule.onNodeWithTag("check_stock_alerts_now_button").performClick()
    assertTrue(checkNowClicked)
  }

  @Test
  fun `system status monitor tracks battery, connectivity, and low battery warnings`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val monitor = com.example.service.SystemStatusMonitorService(
      context = context,
      initialThreshold = 20
    )

    try {
      var callbackTriggeredCount = 0
      var latestWarningText = ""
      monitor.onLowBatteryWarning = { event ->
        callbackTriggeredCount++
        latestWarningText = event.message
      }

      // 1. Connectivity updates cleanly between Wi-Fi, Cellular, and Offline
      monitor.updateConnectivitySnapshot(
        connectivityType = com.example.service.ConnectivityType.WIFI,
        isOnline = true,
        isMetered = false
      )
      assertEquals(com.example.service.ConnectivityType.WIFI, monitor.systemStatus.value.connectivityType)
      assertTrue(monitor.systemStatus.value.isOnline)
      assertEquals("WI-FI • Connected", monitor.systemStatus.value.connectivitySummary)

      monitor.updateConnectivitySnapshot(
        connectivityType = com.example.service.ConnectivityType.CELLULAR,
        isOnline = true,
        isMetered = true
      )
      assertEquals("CELLULAR • Metered", monitor.systemStatus.value.connectivitySummary)

      // 2. Battery above threshold (65% discharging) -> no low battery warning
      val normalBatteryIntent = android.content.Intent(android.content.Intent.ACTION_BATTERY_CHANGED).apply {
        putExtra(android.os.BatteryManager.EXTRA_LEVEL, 65)
        putExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
        putExtra(android.os.BatteryManager.EXTRA_STATUS, android.os.BatteryManager.BATTERY_STATUS_DISCHARGING)
        putExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0)
        putExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 315)
      }
      monitor.evaluateBatteryIntent(normalBatteryIntent)
      assertEquals(65, monitor.systemStatus.value.batteryPercentage)
      assertEquals(false, monitor.systemStatus.value.isLowBattery)
      assertEquals(null, monitor.activeLowBatteryWarning.value)

      // 3. Battery drops to 15% while unplugged -> emits low battery warning once
      val lowBatteryIntent = android.content.Intent(android.content.Intent.ACTION_BATTERY_CHANGED).apply {
        putExtra(android.os.BatteryManager.EXTRA_LEVEL, 15)
        putExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
        putExtra(android.os.BatteryManager.EXTRA_STATUS, android.os.BatteryManager.BATTERY_STATUS_DISCHARGING)
        putExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0)
      }
      monitor.evaluateBatteryIntent(lowBatteryIntent)
      assertEquals(15, monitor.systemStatus.value.batteryPercentage)
      assertTrue(monitor.systemStatus.value.isLowBattery)
      assertNotNull(monitor.activeLowBatteryWarning.value)
      assertEquals(1, callbackTriggeredCount)
      assertTrue(latestWarningText.contains("15%"))

      // 4. Subsequent drop to 14% does not spam duplicate callback while in same low cycle
      monitor.updateBatterySnapshot(percentage = 14, isCharging = false)
      assertEquals(1, callbackTriggeredCount)

      // 5. Plugging in charger clears warning automatically
      monitor.updateBatterySnapshot(percentage = 14, isCharging = true, chargingSource = "AC")
      assertEquals(false, monitor.systemStatus.value.isLowBattery)
      assertEquals(null, monitor.activeLowBatteryWarning.value)

      // 6. Multilingual warning formatting check
      monitor.setLanguage("hi")
      assertTrue(monitor.formatLowBatteryWarning(12, "hi").contains("12%"))
      assertTrue(monitor.formatLowBatteryWarning(12, "bn").contains("12%"))
    } finally {
      monitor.cleanup()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `system status telemetry strip and low battery banner render and respond in hud`() {
    var saverToggled = false
    var dismissed = false

    val sampleStatus = com.example.service.DeviceSystemStatus(
      batteryPercentage = 14,
      isCharging = false,
      chargingSource = "Discharging",
      batteryTemperatureC = 33.0f,
      isPowerSaveMode = false,
      connectivityType = com.example.service.ConnectivityType.WIFI,
      isOnline = true,
      isMetered = false,
      isLowBattery = true,
      lowBatteryThreshold = 20
    )
    val sampleWarning = com.example.service.LowBatteryWarningEvent(
      batteryPercentage = 14,
      threshold = 20,
      message = "Low battery warning, Sir: Power reserves are at 14%. Recommend connecting a charger or engaging Battery Saver.",
      triggeredAt = System.currentTimeMillis()
    )

    composeTestRule.setContent {
      androidx.compose.foundation.layout.Column {
        com.example.ui.components.LowBatteryWarningBanner(
          warning = sampleWarning,
          isPowerSaveActive = false,
          onTogglePowerSave = { saverToggled = true },
          onDismiss = { dismissed = true }
        )
        com.example.ui.components.SystemStatusTelemetryStrip(
          status = sampleStatus
        )
      }
    }

    composeTestRule.onNodeWithTag("low_battery_warning_banner").assertIsDisplayed()
    composeTestRule.onNodeWithText("JARVIS LOW BATTERY WARNING (14%)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("system_status_telemetry_strip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_status_battery").assertIsDisplayed()
    composeTestRule.onNodeWithText("14%").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_status_connectivity").assertIsDisplayed()
    composeTestRule.onNodeWithText("WI-FI").assertIsDisplayed()

    composeTestRule.onNodeWithTag("hud_enable_battery_saver_button").performClick()
    assertTrue(saverToggled)

    composeTestRule.onNodeWithTag("dismiss_low_battery_warning_button").performClick()
    assertTrue(dismissed)
  }

  @Test
  @Config(qualifiers = "w411dp-h1200dp")
  fun `hud settings dialog switches futuristic color palettes and display options`() {
    var activeTheme by mutableStateOf(HudThemeStyle.CYBER_CYAN)
    var showEma by mutableStateOf(true)
    var visorActive by mutableStateOf(false)
    var resetCalled = false
    var closed = false

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme(hudThemeStyle = activeTheme) {
        com.example.ui.components.HudSettingsDialog(
          currentTheme = activeTheme,
          showEmaOverlay = showEma,
          isHudVisorActive = visorActive,
          onSelectTheme = { activeTheme = it },
          onToggleEmaOverlay = { showEma = it },
          onToggleHudVisor = { visorActive = it },
          onResetDefaults = {
            resetCalled = true
            activeTheme = HudThemeStyle.CYBER_CYAN
          },
          onDismiss = { closed = true }
        )
      }
    }

    composeTestRule.onNodeWithTag("hud_settings_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("HUD SETTINGS").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cyberpunk").assertIsDisplayed()
    composeTestRule.onNodeWithText("Matrix").assertIsDisplayed()
    composeTestRule.onNodeWithText("Deep Space").assertIsDisplayed()

    // Switch to Cyberpunk
    composeTestRule.onNodeWithTag("settings_palette_cyberpunk").performScrollTo().performClick()
    assertEquals(HudThemeStyle.CYBERPUNK, activeTheme)

    // Switch to Deep Space
    composeTestRule.onNodeWithTag("settings_palette_deep_space").performScrollTo().performClick()
    assertEquals(HudThemeStyle.DEEP_SPACE, activeTheme)

    // Switch to Matrix
    composeTestRule.onNodeWithTag("settings_palette_emerald_matrix").performScrollTo().performClick()
    assertEquals(HudThemeStyle.EMERALD_MATRIX, activeTheme)

    // Toggle EMA overlay and Visor switches
    composeTestRule.onNodeWithTag("settings_toggle_ema_overlay").performScrollTo().performClick()
    assertEquals(false, showEma)

    composeTestRule.onNodeWithTag("settings_toggle_hud_visor").performScrollTo().performClick()
    assertEquals(true, visorActive)

    // Reset & Close
    composeTestRule.onNodeWithTag("settings_reset_hud_defaults").performScrollTo().performClick()
    assertTrue(resetCalled)
    assertEquals(HudThemeStyle.CYBER_CYAN, activeTheme)

    composeTestRule.onNodeWithTag("close_hud_settings_button").performScrollTo().performClick()
    assertTrue(closed)
  }

  @Test
  fun `hud theme style resolves cyberpunk, matrix, and deep space palettes cleanly`() {
    assertEquals(HudThemeStyle.CYBERPUNK, HudThemeStyle.fromKey("CYBERPUNK"))
    assertEquals(HudThemeStyle.DEEP_SPACE, HudThemeStyle.fromKey("DEEP_SPACE"))
    assertEquals(HudThemeStyle.EMERALD_MATRIX, HudThemeStyle.fromKey("MATRIX"))
    assertEquals(HudThemeStyle.CYBER_CYAN, HudThemeStyle.fromKey("UNKNOWN"))
  }

  @Test
  fun `market cache repository and stock intelligence persist fetched quotes in room and restore offline`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val inMemoryDb = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      JarvisRoomDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val nowSec = 1763050000L
      val niftyCloses = listOf(24510.0, 24560.0, 24615.0, 24685.25)
      val tslaCloses = listOf(312.50, 318.20, 324.80)

      val onlineApi = object : com.example.network.MarketApiService {
        override suspend fun getMarketChart(
          symbol: String,
          interval: String,
          range: String
        ): retrofit2.Response<com.example.network.YahooChartResponse> {
          val isNifty = symbol == "^NSEI"
          val metaSymbol = if (isNifty) "^NSEI" else "TSLA"
          val name = if (isNifty) "NIFTY 50 Index" else "Tesla Inc."
          val price = if (isNifty) 24685.25 else 324.80
          val prev = if (isNifty) 24500.0 else 310.0
          val currency = if (isNifty) "INR" else "USD"
          val exchange = if (isNifty) "NSI" else "NMS"
          val closes = if (isNifty) niftyCloses else tslaCloses
          val responseBody = com.example.network.YahooChartResponse(
            chart = com.example.network.ChartContainer(
              result = listOf(
                com.example.network.ChartResult(
                  meta = com.example.network.ChartMeta(
                    symbol = metaSymbol,
                    longName = name,
                    currency = currency,
                    exchangeName = exchange,
                    regularMarketPrice = price,
                    previousClose = prev,
                    regularMarketTime = nowSec - 45,
                    marketState = "REGULAR"
                  ),
                  indicators = com.example.network.ChartIndicators(
                    quote = listOf(com.example.network.QuoteOhlcv(close = closes))
                  )
                )
              )
            )
          )
          return retrofit2.Response.success(responseBody)
        }
      }

      val cacheRepo = com.example.data.repository.MarketCacheRepository(
        cachedMarketDataDao = inMemoryDb.cachedMarketDataDao(),
        timeProvider = { nowSec * 1000L }
      )
      val onlineService = com.example.network.MarketNetworkService(
        apiService = onlineApi,
        timeProvider = { nowSec * 1000L }
      )
      val onlineRepo = com.example.data.repository.StockIntelligenceRepository(
        marketNetworkService = onlineService,
        marketCacheRepository = cacheRepo
      )

      // 1. Fetch NIFTY50 and custom ticker TSLA while online -> persisted to Room
      val niftyRes = onlineRepo.refreshStock("NIFTY50")
      val tslaRes = onlineRepo.refreshStock("TSLA")
      assertTrue(niftyRes is com.example.network.MarketDataResult.Live)
      assertTrue(tslaRes is com.example.network.MarketDataResult.Live)
      assertEquals(2, cacheRepo.countCachedQuotes())

      // 2. Simulate cold app restart while device is completely offline
      val offlineApi = object : com.example.network.MarketApiService {
        override suspend fun getMarketChart(
          symbol: String,
          interval: String,
          range: String
        ): retrofit2.Response<com.example.network.YahooChartResponse> {
          throw java.net.UnknownHostException("Device is offline")
        }
      }
      val offlineService = com.example.network.MarketNetworkService(
        apiService = offlineApi,
        timeProvider = { (nowSec + 600) * 1000L }
      )
      val offlineRepo = com.example.data.repository.StockIntelligenceRepository(
        marketNetworkService = offlineService,
        marketCacheRepository = cacheRepo
      )

      // Restore cached Room quotes on startup
      val restored = offlineRepo.restoreCachedMarketData(preferredSymbol = "TSLA")
      assertTrue(restored)
      assertEquals("TSLA", offlineRepo.selectedStock.value?.symbol)
      assertEquals(324.80, offlineRepo.selectedStock.value?.currentPrice ?: 0.0, 0.01)
      assertEquals(tslaCloses, offlineRepo.selectedPriceTrend.value)
      assertEquals(MarketFeedMode.CACHED_OFFLINE, offlineRepo.marketFeedStatus.value.mode)
      assertTrue(offlineRepo.marketFeedStatus.value.isPersistedCache)
      assertEquals(2, offlineRepo.marketFeedStatus.value.cachedSymbolCount)

      // 3. Triggering manual refresh while offline falls back to Room-cached NIFTY50 quote & trend
      val offlineRefresh = offlineRepo.refreshStock("NIFTY50")
      assertTrue(offlineRefresh is com.example.network.MarketDataResult.Missing)
      offlineRepo.selectStock("NIFTY50")
      assertEquals(24685.25, offlineRepo.selectedStock.value?.currentPrice ?: 0.0, 0.01)
      assertEquals(niftyCloses, offlineRepo.selectedPriceTrend.value)
      assertTrue(offlineRepo.marketFeedStatus.value.isPersistedCache)
      assertTrue(offlineRepo.marketFeedStatus.value.message.contains("Room cache"))
    } finally {
      inMemoryDb.close()
    }
  }

  @Test
  fun `room migration 3 to 4 creates cached market data table cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_test_${System.nanoTime()}.db"
    val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
      androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbName)
        .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(3) {
          override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
          override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        })
        .build()
    )
    try {
      val supportDb = helper.writableDatabase
      JarvisRoomDatabase.MIGRATION_3_4.migrate(supportDb)

      val cursor = supportDb.query(
        "SELECT name FROM sqlite_master WHERE type='table' AND name='cached_market_data'"
      )
      cursor.use {
        assertTrue("cached_market_data table must exist after MIGRATION_3_4", it.moveToFirst())
      }
    } finally {
      helper.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h1100dp")
  fun `stock intelligence card and chart display room cache badge when offline`() {
    val cachedQuote = StockQuote(
      symbol = "NIFTY50",
      companyName = "NIFTY 50 Index",
      exchange = StockExchange.NSE,
      currentPrice = 24685.25,
      change = 185.25,
      changePercent = 0.76,
      previousClose = 24500.0,
      currency = "INR"
    )
    val offlineRoomStatus = MarketFeedStatus(
      mode = MarketFeedMode.CACHED_OFFLINE,
      message = "Offline Room cache (2 tickers) • Synced 11:15, 13 Nov",
      lastSyncedAt = System.currentTimeMillis(),
      isPersistedCache = true,
      cachedSymbolCount = 2
    )

    composeTestRule.setContent {
      com.example.ui.components.StockMarketIntelligenceCard(
        watchList = listOf(cachedQuote),
        selectedStock = cachedQuote,
        priceHistory = listOf(24500.0, 24550.0, 24610.0, 24685.25),
        report = null,
        feedStatus = offlineRoomStatus,
        isRefreshing = false,
        onSelectSymbol = {},
        onRefreshMarket = {}
      )
    }

    composeTestRule.onNodeWithTag("stock_intelligence_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("stock_card_feed_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_chart_feed_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("market_feed_status_message").assertIsDisplayed()
    composeTestRule.onNodeWithText("Offline Room cache (2 tickers) • Synced 11:15, 13 Nov").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h1200dp")
  fun `task dashboard card switches tabs and triggers firestore goal and reminder callbacks`() {
    val sampleGoals = listOf(
      com.example.data.model.FirestoreDailyGoal(
        id = "goal_1",
        title = "Complete Q4 Portfolio Audit",
        category = "Finance",
        isCompleted = false,
        priority = "high"
      )
    )
    val sampleReminders = listOf(
      com.example.data.model.FirestoreReminder(
        id = "rem_1",
        title = "Call Subrata Sir",
        notes = "Discuss NIFTY alerts",
        dueAtMillis = System.currentTimeMillis() + 3_600_000L,
        priority = "high",
        isCompleted = false
      )
    )

    var addedGoalTitle = ""
    var addedGoalPriority = ""
    var toggledGoalId = ""
    var toggledGoalValue = false
    var deletedGoalId = ""
    var addedReminderTitle = ""
    var addedReminderPriority = ""
    var toggledReminderId = ""
    var deletedReminderId = ""
    var dismissedError = false

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      com.example.ui.components.TaskDashboardCard(
        goals = sampleGoals,
        reminders = sampleReminders,
        isSyncing = true,
        errorMessage = "Sync warning test",
        onAddGoal = { title, _, priority ->
          addedGoalTitle = title
          addedGoalPriority = priority
        },
        onToggleGoal = { id, completed ->
          toggledGoalId = id
          toggledGoalValue = completed
        },
        onDeleteGoal = { deletedGoalId = it },
        onAddReminder = { title, _, _, priority ->
          addedReminderTitle = title
          addedReminderPriority = priority
        },
        onToggleReminder = { id, _ -> toggledReminderId = id },
        onDeleteReminder = { deletedReminderId = it },
        onDismissError = { dismissedError = true }
      )
    }

    composeTestRule.mainClock.advanceTimeBy(200)
    composeTestRule.onNodeWithTag("task_dashboard_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("task_dashboard_sync_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("SYNCING").assertIsDisplayed()
    composeTestRule.onNodeWithTag("task_dashboard_error_banner").assertIsDisplayed()
    composeTestRule.onNodeWithText("DISMISS").performClick()
    assertTrue(dismissedError)

    // Add goal with high priority
    composeTestRule.onNodeWithTag("goal_priority_high").performClick()
    composeTestRule.onNodeWithTag("task_goal_input").performTextInput("Deploy HUD Core")
    composeTestRule.onNodeWithTag("add_task_goal_button").performClick()
    assertEquals("Deploy HUD Core", addedGoalTitle)
    assertEquals("high", addedGoalPriority)

    // Toggle and delete existing goal
    composeTestRule.onNodeWithTag("task_goal_item_goal_1").performClick()
    assertEquals("goal_1", toggledGoalId)
    assertTrue(toggledGoalValue)

    composeTestRule.onNodeWithTag("delete_task_goal_goal_1").performClick()
    assertEquals("goal_1", deletedGoalId)

    // Switch to Reminders tab & create reminder
    composeTestRule.onNodeWithTag("task_dashboard_tab_reminders").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)

    composeTestRule.onNodeWithTag("reminder_priority_high").performClick()
    composeTestRule.onNodeWithTag("task_reminder_title_input").performTextInput("Market Bell")
    composeTestRule.onNodeWithTag("add_task_reminder_button").performClick()
    assertEquals("Market Bell", addedReminderTitle)
    assertEquals("high", addedReminderPriority)

    composeTestRule.onNodeWithTag("task_reminder_item_rem_1").performClick()
    assertEquals("rem_1", toggledReminderId)

    composeTestRule.onNodeWithTag("delete_task_reminder_rem_1").performClick()
    assertEquals("rem_1", deletedReminderId)
  }

  @Test
  @Config(qualifiers = "w411dp-h1800dp")
  fun `task dashboard overlay summary and futuristic hud overlay render with breathing pulse and en hi bn switcher`() {
    val sampleGoals = listOf(
      com.example.data.model.FirestoreDailyGoal(
        id = "g1",
        title = "Calibrate Speech Matrix",
        isCompleted = false,
        priority = "high"
      )
    )
    val sampleReminders = listOf(
      com.example.data.model.FirestoreReminder(
        id = "r1",
        title = "Afternoon Market Check",
        dueAtMillis = System.currentTimeMillis() + 1_800_000L,
        priority = "medium",
        isCompleted = false
      )
    )

    var toggledGoalId = ""
    var selectedLang = ""

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      FuturisticHudOverlay(
        visible = true,
        isListening = false,
        isSpeaking = false,
        isProcessing = false,
        isOnline = true,
        rmsLevel = 0.2f,
        speechTranscript = "",
        streamingResponse = null,
        statusNotice = "HUD nominal",
        selectedLanguage = "en",
        deviceStatus = VivoDeviceStatus(),
        pomodoroFormatted = "25:00",
        isPomodoroRunning = false,
        activeStock = null,
        firestoreGoals = sampleGoals,
        firestoreReminders = sampleReminders,
        onToggleFirestoreGoal = { id, _ -> toggledGoalId = id },
        onSelectLanguage = { selectedLang = it },
        onMicToggle = {},
        onQuickCommand = {},
        onDismiss = {}
      )
    }

    composeTestRule.mainClock.advanceTimeBy(300)
    composeTestRule.onNodeWithTag("futuristic_hud_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_overlay_daily_briefing_strip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_overlay_task_dashboard_summary").assertIsDisplayed()
    composeTestRule.onNodeWithText("Calibrate Speech Matrix").performClick()
    assertEquals("g1", toggledGoalId)

    composeTestRule.onNodeWithTag("hud_overlay_lang_hi").performClick()
    assertEquals("hi", selectedLang)

    composeTestRule.onNodeWithTag("hud_overlay_lang_bn").performClick()
    assertEquals("bn", selectedLang)
  }

  @Test
  fun `jarvis brain extracts multilingual daily goals and reminders in en, hi, and bn`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val deviceManager = VivoDeviceManager(context)
    val brain = com.example.ai.JarvisBrain(
      deviceManager = deviceManager,
      searchService = com.example.search.WebSearchService()
    )

    // English reminder with time offset + urgency
    val enAction = brain.processUserCommand(
      userPrompt = "Remind me to check urgent stock alert in 30 mins",
      currentLanguage = "en",
      activeMemories = emptyList(),
      onStreamChunk = {}
    )
    assertTrue(enAction is com.example.ai.JarvisAction.ReminderCommand)
    val enRem = enAction as com.example.ai.JarvisAction.ReminderCommand
    assertTrue(enRem.title.contains("check urgent stock alert", ignoreCase = true))
    assertEquals("high", enRem.priority)

    // Hindi reminder
    val hiAction = brain.processUserCommand(
      userPrompt = "मुझे याद दिलाओ कि कल सुबह मीटिंग है",
      currentLanguage = "hi",
      activeMemories = emptyList(),
      onStreamChunk = {}
    )
    assertTrue(hiAction is com.example.ai.JarvisAction.ReminderCommand)
    assertTrue((hiAction as com.example.ai.JarvisAction.ReminderCommand).title.contains("मीटिंग"))

    // Bengali reminder
    val bnAction = brain.processUserCommand(
      userPrompt = "আমাকে মনে করিয়ে দাও জরুরি প্রজেক্ট রিপোর্ট পাঠাতে",
      currentLanguage = "bn",
      activeMemories = emptyList(),
      onStreamChunk = {}
    )
    assertTrue(bnAction is com.example.ai.JarvisAction.ReminderCommand)
    val bnRem = bnAction as com.example.ai.JarvisAction.ReminderCommand
    assertEquals("high", bnRem.priority)
    assertTrue(bnRem.title.contains("প্রজেক্ট"))

    // Multilingual Daily Goal extraction
    val bnGoalAction = brain.processUserCommand(
      userPrompt = "নতুন লক্ষ্য প্রতিদিন ৩০ মিনিট পড়াশোনা",
      currentLanguage = "bn",
      activeMemories = emptyList(),
      onStreamChunk = {}
    )
    assertTrue(bnGoalAction is com.example.ai.JarvisAction.DailyGoalCommand)
    assertTrue((bnGoalAction as com.example.ai.JarvisAction.DailyGoalCommand).title.contains("৩০ মিনিট"))
  }

  @Test
  fun `speech manager configures en, hi, and bn recognition intents and localized errors`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val speechManager = com.example.voice.SpeechManager(context)
    try {
      val enIntent = speechManager.createSpeechIntent("en")
      assertEquals("en-US", enIntent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
      assertEquals("en-US", speechManager.activeLanguageTag.value)

      val hiIntent = speechManager.createSpeechIntent("hi")
      assertEquals("hi-IN", hiIntent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
      assertEquals("hi-IN", speechManager.activeLanguageTag.value)

      val bnIntent = speechManager.createSpeechIntent("bn")
      assertEquals("bn-IN", bnIntent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
      assertEquals("bn-IN", speechManager.activeLanguageTag.value)

      speechManager.setLanguage("hi")
      assertEquals("hi-IN", speechManager.activeLanguageTag.value)
      speechManager.clearTranscript()
      assertEquals("", speechManager.speechTranscript.value)
    } finally {
      speechManager.destroy()
    }
  }

  @Test
  fun `contact manager enforces READ_CONTACTS permission and resolves exact, multiple, and missing contacts`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val app = context as android.app.Application
    val contactManager = com.example.device.ContactManager(context)

    // 1. Without READ_CONTACTS permission -> PermissionDenied
    org.robolectric.Shadows.shadowOf(app).denyPermissions(android.Manifest.permission.READ_CONTACTS)
    assertEquals(false, contactManager.hasReadContactsPermission())
    val deniedResult = contactManager.searchContactByName("Rahul")
    assertTrue(deniedResult is com.example.device.ContactLookupResult.PermissionDenied)

    // 2. Grant READ_CONTACTS and register fake ContactsContract ContentProvider
    org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.READ_CONTACTS)
    assertTrue(contactManager.hasReadContactsPermission())

    val fakeProvider = object : android.content.ContentProvider() {
      override fun onCreate(): Boolean = true
      override fun query(
        uri: android.net.Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
      ): android.database.Cursor {
        val cols = arrayOf(
          android.provider.ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
          android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
          android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
          android.provider.ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER
        )
        val cursor = android.database.MatrixCursor(cols)
        val filter = selectionArgs?.firstOrNull()?.replace("%", "")?.lowercase().orEmpty()
        val rows = listOf(
          arrayOf("1", "Rahul Sharma", "+91 98765 43210", "+919876543210"),
          arrayOf("2", "Priya Roy", "+91 91111 22222", "+919111122222"),
          arrayOf("3", "Priya Das", "+91 93333 44444", "+919333344444")
        )
        rows.filter { row -> row[1].lowercase().contains(filter) }.forEach { cursor.addRow(it) }
        return cursor
      }
      override fun getType(uri: android.net.Uri): String? = null
      override fun insert(uri: android.net.Uri, values: android.content.ContentValues?): android.net.Uri? = null
      override fun delete(uri: android.net.Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
      override fun update(uri: android.net.Uri, values: android.content.ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    }
    org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(
      android.provider.ContactsContract.AUTHORITY,
      fakeProvider
    )

    // Exact/single match
    val rahulResult = contactManager.searchContactByName("Rahul")
    assertTrue(rahulResult is com.example.device.ContactLookupResult.Found)
    val rahul = (rahulResult as com.example.device.ContactLookupResult.Found).contact
    assertEquals("Rahul Sharma", rahul.displayName)
    assertEquals("+919876543210", rahul.normalizedNumber)

    // Multiple matches
    val priyaResult = contactManager.searchContactByName("Priya")
    assertTrue(priyaResult is com.example.device.ContactLookupResult.MultipleMatches)
    assertEquals(2, (priyaResult as com.example.device.ContactLookupResult.MultipleMatches).candidates.size)

    // Not found
    val missingResult = contactManager.searchContactByName("NonExistentContact")
    assertTrue(missingResult is com.example.device.ContactLookupResult.NotFound)
  }

  @Test
  fun `vivo device manager initiates dialer and sms intents for resolved contacts`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val shadowApp = org.robolectric.Shadows.shadowOf(context as android.app.Application)
    val deviceManager = VivoDeviceManager(context)
    try {
      val callMsg = deviceManager.makeQuickCall("+91 98765 43210", contactName = "Rahul Sharma")
      assertTrue(callMsg.contains("Rahul Sharma"))
      val dialIntent = shadowApp.nextStartedActivity
      assertNotNull(dialIntent)
      assertEquals(android.content.Intent.ACTION_DIAL, dialIntent.action)
      assertEquals("tel:+919876543210", dialIntent.dataString)

      val smsMsg = deviceManager.sendMessage("+91 98765 43210", "Running 10 mins late", contactName = "Rahul Sharma")
      assertTrue(smsMsg.contains("Rahul Sharma"))
      val smsIntent = shadowApp.nextStartedActivity
      assertNotNull(smsIntent)
      assertEquals(android.content.Intent.ACTION_SENDTO, smsIntent.action)
      assertTrue(smsIntent.dataString?.startsWith("smsto:") == true)
      assertEquals("Running 10 mins late", smsIntent.getStringExtra("sms_body"))
    } finally {
      deviceManager.cleanup()
    }
  }

  @Test
  fun `jarvis brain parses contact call and message commands in en, hi, and bn`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val deviceManager = VivoDeviceManager(context)
    try {
      val brain = com.example.ai.JarvisBrain(
        deviceManager = deviceManager,
        searchService = com.example.search.WebSearchService()
      )

      // English named call vs numeric call
      val callMom = brain.processUserCommand("Call Mom", "en", emptyList()) {}
      assertTrue(callMom is com.example.ai.JarvisAction.ContactCallCommand)
      assertEquals("Mom", (callMom as com.example.ai.JarvisAction.ContactCallCommand).contactName)

      val callDigits = brain.processUserCommand("Call 9876543210", "en", emptyList()) {}
      assertTrue(callDigits is com.example.ai.JarvisAction.DeviceCommand)

      // English named message
      val msgRahul = brain.processUserCommand(
        "Send message to Rahul saying I am on my way",
        "en",
        emptyList()
      ) {}
      assertTrue(msgRahul is com.example.ai.JarvisAction.ContactMessageCommand)
      val enMsg = msgRahul as com.example.ai.JarvisAction.ContactMessageCommand
      assertEquals("Rahul", enMsg.contactName)
      assertEquals("I am on my way", enMsg.messageBody)

      // Hindi call & message
      val hiCall = brain.processUserCommand("राहुल को कॉल करो", "hi", emptyList()) {}
      assertTrue(hiCall is com.example.ai.JarvisAction.ContactCallCommand)
      assertEquals("राहुल", (hiCall as com.example.ai.JarvisAction.ContactCallCommand).contactName)

      val hiMsg = brain.processUserCommand("राहुल को मैसेज भेजो कि मैं आ रहा हूं", "hi", emptyList()) {}
      assertTrue(hiMsg is com.example.ai.JarvisAction.ContactMessageCommand)
      assertEquals("राहुल", (hiMsg as com.example.ai.JarvisAction.ContactMessageCommand).contactName)
      assertTrue(hiMsg.messageBody.contains("मैं आ रहा हूं"))

      // Bengali call & message
      val bnCall = brain.processUserCommand("রাহুলকে কল করো", "bn", emptyList()) {}
      assertTrue(bnCall is com.example.ai.JarvisAction.ContactCallCommand)
      assertEquals("রাহুল", (bnCall as com.example.ai.JarvisAction.ContactCallCommand).contactName)

      val bnMsg = brain.processUserCommand("রাহুলকে মেসেজ পাঠাও আমি আসছি", "bn", emptyList()) {}
      assertTrue(bnMsg is com.example.ai.JarvisAction.ContactMessageCommand)
      assertEquals("রাহুল", (bnMsg as com.example.ai.JarvisAction.ContactMessageCommand).contactName)
      assertEquals("আমি আসছি", bnMsg.messageBody)
    } finally {
      deviceManager.cleanup()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h1100dp")
  fun `pending contact banner and contacts link card handle permission prompt and disambiguation`() {
    var grantedRequested = false
    var selectedCandidateName = ""
    var dismissed = false
    var quickSampleTriggered = ""

    val permissionPending = com.example.ui.PendingContactCommand.PermissionRequired(
      actionType = com.example.device.ContactCommandType.MESSAGE,
      contactName = "Rahul",
      messageBody = "Hello"
    )
    val disambiguationPending = com.example.ui.PendingContactCommand.DisambiguationRequired(
      actionType = com.example.device.ContactCommandType.CALL,
      query = "Priya",
      candidates = listOf(
        com.example.device.ContactMatch("2", "Priya Roy", "+91 91111 22222", "+919111122222"),
        com.example.device.ContactMatch("3", "Priya Das", "+91 93333 44444", "+919333344444")
      )
    )

    var activePending by mutableStateOf<com.example.ui.PendingContactCommand>(permissionPending)
    var hasPermission by mutableStateOf(false)

    composeTestRule.setContent {
      androidx.compose.foundation.layout.Column {
        com.example.ui.components.PendingContactCommandBanner(
          pendingCommand = activePending,
          onRequestContactsPermission = { grantedRequested = true },
          onSelectCandidate = { selectedCandidateName = it.displayName },
          onDismiss = { dismissed = true }
        )
        com.example.ui.components.ContactsLinkStatusCard(
          hasContactsPermission = hasPermission,
          onRequestPermission = { grantedRequested = true },
          onQuickVoiceSample = { quickSampleTriggered = it }
        )
      }
    }

    composeTestRule.onNodeWithTag("pending_contact_command_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("grant_contacts_permission_button").performClick()
    assertTrue(grantedRequested)

    composeTestRule.onNodeWithTag("hud_enable_contacts_button").assertIsDisplayed()

    // Switch to disambiguation & granted state
    activePending = disambiguationPending
    hasPermission = true
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("contact_candidate_1").performClick()
    assertEquals("Priya Das", selectedCandidateName)

    composeTestRule.onNodeWithTag("contacts_permission_granted_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_call_mom_chip").performClick()
    assertEquals("Call Mom", quickSampleTriggered)

    composeTestRule.onNodeWithTag("dismiss_pending_contact_button").performClick()
    assertTrue(dismissed)
  }

  @Test
  fun `vivo device manager dispatches media playback key events and controls stream music volume`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val capturedEvents = mutableListOf<android.view.KeyEvent>()
    val deviceManager = VivoDeviceManager(context) { event ->
      capturedEvents.add(event)
    }
    try {
      // 1. Toggle Play / Pause twice
      val playMsg = deviceManager.toggleMediaPlayPause()
      assertTrue(playMsg.contains("Playing"))
      assertTrue(deviceManager.mediaPlaybackState.value.isPlaying)
      assertEquals(2, capturedEvents.size)
      assertEquals(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, capturedEvents[0].keyCode)
      assertEquals(android.view.KeyEvent.ACTION_DOWN, capturedEvents[0].action)
      assertEquals(android.view.KeyEvent.ACTION_UP, capturedEvents[1].action)

      capturedEvents.clear()
      val pauseMsg = deviceManager.toggleMediaPlayPause()
      assertTrue(pauseMsg.contains("Paused"))
      assertEquals(false, deviceManager.mediaPlaybackState.value.isPlaying)
      assertEquals(2, capturedEvents.size)

      // 2. Skip Next & Previous Track
      capturedEvents.clear()
      val nextMsg = deviceManager.skipNextTrack()
      assertTrue(nextMsg.contains("Skipped Next"))
      assertEquals(android.view.KeyEvent.KEYCODE_MEDIA_NEXT, capturedEvents[0].keyCode)

      capturedEvents.clear()
      val prevMsg = deviceManager.skipPreviousTrack()
      assertTrue(prevMsg.contains("Skipped Previous"))
      assertEquals(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, capturedEvents[0].keyCode)

      // 3. Volume Exact & Mute
      val volMsg = deviceManager.setMediaVolumeExact(7)
      assertTrue(volMsg.contains("Volume set", ignoreCase = true))
      assertEquals(7, deviceManager.mediaPlaybackState.value.currentVolume)
      assertEquals(false, deviceManager.mediaPlaybackState.value.isMuted)

      deviceManager.setVolume(com.example.device.VolumeDirection.MUTE)
      assertEquals(0, deviceManager.mediaPlaybackState.value.currentVolume)
      assertTrue(deviceManager.mediaPlaybackState.value.isMuted)

      deviceManager.setVolume(com.example.device.VolumeDirection.UNMUTE)
      assertEquals(false, deviceManager.mediaPlaybackState.value.isMuted)
    } finally {
      deviceManager.cleanup()
    }
  }

  @Test
  fun `jarvis brain parses multilingual media playback commands in en, hi, and bn`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val capturedKeyCodes = mutableListOf<Int>()
    val deviceManager = VivoDeviceManager(context) { event ->
      if (event.action == android.view.KeyEvent.ACTION_DOWN) {
        capturedKeyCodes.add(event.keyCode)
      }
    }
    try {
      val brain = com.example.ai.JarvisBrain(
        deviceManager = deviceManager,
        searchService = com.example.search.WebSearchService()
      )

      val pauseAction = brain.processUserCommand("Pause music", "en", emptyList()) {}
      assertTrue(pauseAction is com.example.ai.JarvisAction.DeviceCommand)
      assertEquals("media_play_pause", (pauseAction as com.example.ai.JarvisAction.DeviceCommand).actionType)

      val nextAction = brain.processUserCommand("Skip song", "en", emptyList()) {}
      assertTrue(nextAction is com.example.ai.JarvisAction.DeviceCommand)
      assertEquals("media_next", (nextAction as com.example.ai.JarvisAction.DeviceCommand).actionType)

      val prevAction = brain.processUserCommand("Previous track", "en", emptyList()) {}
      assertTrue(prevAction is com.example.ai.JarvisAction.DeviceCommand)
      assertEquals("media_previous", (prevAction as com.example.ai.JarvisAction.DeviceCommand).actionType)

      val hiNext = brain.processUserCommand("अगला गाना", "hi", emptyList()) {}
      assertTrue(hiNext is com.example.ai.JarvisAction.DeviceCommand)
      assertEquals("media_next", (hiNext as com.example.ai.JarvisAction.DeviceCommand).actionType)

      val bnPlay = brain.processUserCommand("গান চালাও", "bn", emptyList()) {}
      assertTrue(bnPlay is com.example.ai.JarvisAction.DeviceCommand)
      assertEquals("media_play_pause", (bnPlay as com.example.ai.JarvisAction.DeviceCommand).actionType)

      assertEquals(
        listOf(
          android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
          android.view.KeyEvent.KEYCODE_MEDIA_NEXT,
          android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS,
          android.view.KeyEvent.KEYCODE_MEDIA_NEXT,
          android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        ),
        capturedKeyCodes
      )
    } finally {
      deviceManager.cleanup()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `media playback control card renders stream status and triggers play pause skip and volume callbacks`() {
    var mediaState by mutableStateOf(
      com.example.device.MediaPlaybackState(
        isPlaying = false,
        lastAction = "Media Deck Standby",
        currentVolume = 6,
        maxVolume = 15,
        isMuted = false
      )
    )
    var playPauseClicks = 0
    var nextClicks = 0
    var prevClicks = 0
    val volumeDirs = mutableListOf<com.example.device.VolumeDirection>()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      com.example.ui.components.MediaPlaybackControlCard(
        mediaState = mediaState,
        onPlayPause = {
          playPauseClicks++
          mediaState = mediaState.copy(isPlaying = !mediaState.isPlaying, lastAction = "Play / Pause toggled")
        },
        onSkipPrevious = { prevClicks++ },
        onSkipNext = { nextClicks++ },
        onVolumeDirection = { dir -> volumeDirs.add(dir) },
        onVolumeExact = {}
      )
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("media_playback_control_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("media_deck_status_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("STANDBY").assertIsDisplayed()
    composeTestRule.onNodeWithTag("media_volume_readout").assertIsDisplayed()
    composeTestRule.onNodeWithText("6/15").assertIsDisplayed()
    composeTestRule.onNodeWithTag("media_volume_slider").assertIsDisplayed()

    composeTestRule.onNodeWithTag("media_play_pause_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(1, playPauseClicks)
    composeTestRule.onNodeWithText("ACTIVE STREAM").assertIsDisplayed()

    composeTestRule.onNodeWithTag("media_next_button").performClick()
    composeTestRule.onNodeWithTag("media_prev_button").performClick()
    composeTestRule.onNodeWithTag("media_vol_up_button").performClick()
    composeTestRule.onNodeWithTag("media_vol_down_button").performClick()
    composeTestRule.onNodeWithTag("media_mute_button").performClick()

    assertEquals(1, nextClicks)
    assertEquals(1, prevClicks)
    assertEquals(
      listOf(
        com.example.device.VolumeDirection.UP,
        com.example.device.VolumeDirection.DOWN,
        com.example.device.VolumeDirection.MUTE
      ),
      volumeDirs
    )
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `daily briefing card displays weather, task overview, and stock alerts and triggers speak and refresh callbacks`() {
    val cal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 14, 9, 30, 0)
    }
    val fixedMorningMillis = cal.timeInMillis

    val goals = listOf(
      com.example.data.model.FirestoreDailyGoal(
        id = "g1",
        title = "Review Portfolio",
        isCompleted = true,
        priority = "high"
      ),
      com.example.data.model.FirestoreDailyGoal(
        id = "g2",
        title = "Ship HUD Briefing",
        isCompleted = false,
        priority = "medium"
      )
    )
    val reminders = listOf(
      com.example.data.model.FirestoreReminder(
        id = "r1",
        title = "Market Open Check",
        dueAtMillis = fixedMorningMillis + 3_600_000L,
        priority = "high",
        isCompleted = false
      )
    )
    val stockAlerts = listOf(
      com.example.data.local.StockPriceAlertEntity(
        id = 1L,
        symbol = "NIFTY50",
        thresholdPrice = 24600.0,
        direction = "ABOVE",
        isEnabled = true,
        hasTriggered = true,
        lastTriggeredPrice = 24625.0
      ),
      com.example.data.local.StockPriceAlertEntity(
        id = 2L,
        symbol = "NVDA",
        thresholdPrice = 150.0,
        direction = "ABOVE",
        isEnabled = true,
        hasTriggered = false
      )
    )
    val activeHudAlerts = listOf(
      com.example.service.StockPriceAlertEvent(
        alertId = 1L,
        symbol = "NIFTY50",
        direction = com.example.service.ThresholdDirection.ABOVE,
        thresholdPrice = 24600.0,
        triggeredPrice = 24625.0,
        currency = "INR",
        message = "NIFTY50 crossed above 24600.00",
        triggeredAt = fixedMorningMillis,
        pushNotificationSent = true
      )
    )

    var speakClicked = false
    var refreshClicked = false

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      com.example.ui.components.DailyBriefingCard(
        weather = com.example.ui.components.WeatherBriefingSnapshot(
          temperatureC = 26,
          condition = "Partly Cloudy",
          location = "Dharmanagar, North Tripura",
          humidityPercent = 64,
          windSummary = "8 km/h NW",
          isOnline = true
        ),
        goals = goals,
        reminders = reminders,
        stockAlerts = stockAlerts,
        activeHudAlerts = activeHudAlerts,
        currentTimeMillis = fixedMorningMillis,
        onSpeakBriefing = { speakClicked = true },
        onRefreshBriefing = { refreshClicked = true }
      )
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("daily_briefing_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("MORNING BRIEFING").assertIsDisplayed()
    composeTestRule.onNodeWithTag("briefing_weather_section").assertIsDisplayed()
    composeTestRule.onNodeWithText("26°C • Partly Cloudy").assertIsDisplayed()
    composeTestRule.onNodeWithTag("briefing_tasks_section").assertIsDisplayed()
    composeTestRule.onNodeWithText("Goals: 1/2 Done • 1 Pending").assertIsDisplayed()
    composeTestRule.onNodeWithTag("briefing_stock_alerts_section").assertIsDisplayed()
    composeTestRule.onNodeWithText("1 Triggered • 1 Armed").assertIsDisplayed()

    composeTestRule.onNodeWithTag("daily_briefing_speak_button").performClick()
    assertTrue(speakClicked)

    composeTestRule.onNodeWithTag("daily_briefing_refresh_button").performClick()
    assertTrue(refreshClicked)
  }

  @Test
  fun `daily briefing speech builder formats en, hi, and bn summaries with weather, tasks, and stock alerts`() {
    val weather = com.example.ui.components.WeatherBriefingSnapshot(
      temperatureC = 28,
      condition = "Clear Sky",
      location = "Dharmanagar"
    )
    val goals = listOf(
      com.example.data.model.FirestoreDailyGoal(id = "1", title = "Code", isCompleted = true),
      com.example.data.model.FirestoreDailyGoal(id = "2", title = "Test", isCompleted = false)
    )
    val reminders = listOf(
      com.example.data.model.FirestoreReminder(id = "r1", title = "Standup", isCompleted = false)
    )
    val alerts = listOf(
      com.example.data.local.StockPriceAlertEntity(
        id = 10L,
        symbol = "AAPL",
        thresholdPrice = 230.0,
        direction = "ABOVE",
        isEnabled = true,
        hasTriggered = false
      )
    )

    val enSummary = com.example.ui.components.buildDailyBriefingSpeechText(
      language = "en",
      weather = weather,
      goals = goals,
      reminders = reminders,
      stockAlerts = alerts,
      activeHudAlerts = emptyList()
    )
    assertTrue(enSummary.contains("28°C"))
    assertTrue(enSummary.contains("1 of 2 daily goals"))
    assertTrue(enSummary.contains("1 pending reminders"))
    assertTrue(enSummary.contains("1 armed"))

    val hiSummary = com.example.ui.components.buildDailyBriefingSpeechText(
      language = "hi",
      weather = weather,
      goals = goals,
      reminders = reminders,
      stockAlerts = alerts,
      activeHudAlerts = emptyList()
    )
    assertTrue(hiSummary.contains("28"))
    assertTrue(hiSummary.contains("दैनिक ब्रीफिंग"))

    val bnSummary = com.example.ui.components.buildDailyBriefingSpeechText(
      language = "bn",
      weather = weather,
      goals = goals,
      reminders = reminders,
      stockAlerts = alerts,
      activeHudAlerts = emptyList()
    )
    assertTrue(bnSummary.contains("28"))
    assertTrue(bnSummary.contains("দৈনিক ব্রিফিং"))
  }

  @Test
  fun `proactive context service analyzes incoming messages and calendar events into quick replies and voice prompts`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val app = context as android.app.Application
    val fixedNow = 1_763_140_000_000L

    // 1. Grant READ_CALENDAR & register fake CalendarContract ContentProvider
    org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.READ_CALENDAR)
    val fakeCalendarProvider = object : android.content.ContentProvider() {
      override fun onCreate(): Boolean = true
      override fun query(
        uri: android.net.Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
      ): android.database.Cursor {
        val cols = arrayOf(
          android.provider.CalendarContract.Events._ID,
          android.provider.CalendarContract.Events.TITLE,
          android.provider.CalendarContract.Events.DTSTART,
          android.provider.CalendarContract.Events.DTEND,
          android.provider.CalendarContract.Events.EVENT_LOCATION,
          android.provider.CalendarContract.Events.ORGANIZER
        )
        val cursor = android.database.MatrixCursor(cols)
        cursor.addRow(
          arrayOf(
            42L,
            "Product Design Sync",
            fixedNow + 20 * 60_000L, // 20 mins from now
            fixedNow + 50 * 60_000L,
            "Room B",
            "lead@example.com"
          )
        )
        return cursor
      }
      override fun getType(uri: android.net.Uri): String? = null
      override fun insert(uri: android.net.Uri, values: android.content.ContentValues?): android.net.Uri? = null
      override fun delete(uri: android.net.Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
      override fun update(uri: android.net.Uri, values: android.content.ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    }
    org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(
      android.provider.CalendarContract.AUTHORITY,
      fakeCalendarProvider
    )

    val fakeAiJson = """
      {
        "suggestions": [
          {
            "type": "QUICK_REPLY",
            "urgency": "HIGH",
            "title": "AI Reply to Rahul",
            "rationale": "Upcoming Product Design Sync starts in 20 mins.",
            "replyRecipient": "Rahul",
            "replyText": "Finishing prep for Product Design Sync, reaching in 10 mins.",
            "voicePrompt": ""
          }
        ]
      }
    """.trimIndent()

    val service = com.example.service.ProactiveContextService(
      context = context,
      customAiJsonProvider = { fakeAiJson },
      timeProvider = { fixedNow }
    )

    assertTrue(service.hasReadCalendarPermission())
    val events = service.fetchUpcomingCalendarEvents()
    assertEquals(1, events.size)
    assertEquals("Product Design Sync", events.first().title)

    service.ingestIncomingMessage(
      sender = "Rahul",
      body = "Where are you? Our sync starts soon.",
      channel = "WhatsApp"
    )

    val suggestions = service.refreshAndAnalyze(language = "en", useAiEnhancement = true)
    assertTrue(suggestions.any { it.type == com.example.service.ProactiveSuggestionType.QUICK_REPLY && it.replyRecipient == "Rahul" })
    assertTrue(suggestions.any { it.sourceTag == "GEMINI AI" })
    assertTrue(suggestions.any { it.type == com.example.service.ProactiveSuggestionType.VOICE_PROMPT && it.voicePrompt.contains("focus", ignoreCase = true) })

    val firstId = suggestions.first().id
    service.dismissSuggestion(firstId)
    assertTrue(service.snapshot.value.suggestions.none { it.id == firstId })
  }

  @Test
  @Config(qualifiers = "w411dp-h1200dp")
  fun `proactive context card and overlay strip render suggestions and handle actions`() {
    var requestedCalendarPerm = false
    var refreshed = false
    var analyzedSender = ""
    var analyzedBody = ""
    var executedId = ""
    var dismissedId = ""

    val quickReply = com.example.service.ProactiveSuggestion(
      id = "qr_1",
      type = com.example.service.ProactiveSuggestionType.QUICK_REPLY,
      urgency = com.example.service.ProactiveUrgency.HIGH,
      title = "Quick Reply to Mom (ETA)",
      rationale = "Mom asked for your ETA.",
      replyRecipient = "Mom",
      replyText = "On my way in 10 mins."
    )
    val voicePrompt = com.example.service.ProactiveSuggestion(
      id = "vp_1",
      type = com.example.service.ProactiveSuggestionType.VOICE_PROMPT,
      urgency = com.example.service.ProactiveUrgency.MEDIUM,
      title = "Prep Focus: Engineering Sync",
      rationale = "Starts in 20 mins.",
      voicePrompt = "Start focus timer for 25 minutes"
    )

    var snapshot by mutableStateOf(
      com.example.service.ProactiveContextSnapshot(
        hasCalendarPermission = false,
        statusMessage = "Standing by for incoming messages or calendar events."
      )
    )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      androidx.compose.foundation.layout.Column {
        com.example.ui.components.ProactiveContextCard(
          snapshot = snapshot,
          onRequestCalendarPermission = { requestedCalendarPerm = true },
          onRefreshContext = { refreshed = true },
          onAnalyzeIncomingMessage = { s, b ->
            analyzedSender = s
            analyzedBody = b
          },
          onExecuteSuggestion = { executedId = it.id },
          onDismissSuggestion = { dismissedId = it }
        )
        com.example.ui.components.ProactiveContextOverlayStrip(
          suggestions = snapshot.suggestions,
          onExecuteTopSuggestion = { executedId = "overlay_${it.id}" }
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("proactive_context_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("grant_calendar_permission_button").performClick()
    assertTrue(requestedCalendarPerm)

    composeTestRule.onNodeWithTag("refresh_proactive_context_button").performClick()
    assertTrue(refreshed)

    composeTestRule.onNodeWithTag("incoming_msg_sender_input").performTextInput("Rahul")
    composeTestRule.onNodeWithTag("incoming_msg_body_input").performTextInput("Call me ASAP")
    composeTestRule.onNodeWithTag("analyze_incoming_msg_button").performClick()
    assertEquals("Rahul", analyzedSender)
    assertEquals("Call me ASAP", analyzedBody)

    // Populate calendar event & suggestions
    snapshot = com.example.service.ProactiveContextSnapshot(
      hasCalendarPermission = true,
      upcomingEvents = listOf(
        com.example.service.CalendarEventSnapshot(
          id = 1L,
          title = "Engineering Sync",
          startMillis = System.currentTimeMillis() + 1_200_000L,
          endMillis = System.currentTimeMillis() + 3_000_000L
        )
      ),
      suggestions = listOf(quickReply, voicePrompt)
    )
    composeTestRule.mainClock.advanceTimeBy(150)

    composeTestRule.onNodeWithTag("calendar_linked_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("next_calendar_event_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("execute_quick_reply_qr_1").performClick()
    assertEquals("qr_1", executedId)

    composeTestRule.onNodeWithTag("execute_voice_prompt_vp_1").performClick()
    assertEquals("vp_1", executedId)

    composeTestRule.onNodeWithTag("hud_overlay_proactive_strip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_overlay_proactive_action_btn").performClick()
    assertEquals("overlay_qr_1", executedId)

    composeTestRule.onNodeWithTag("dismiss_suggestion_qr_1").performClick()
    assertEquals("qr_1", dismissedId)
  }

  @Test
  fun `classifySwipeGesture detects directional swipes and HudPanelMode cycles cleanly`() {
    assertEquals(
      com.example.ui.components.HudSwipeDirection.LEFT,
      com.example.ui.components.classifySwipeGesture(totalDragX = -140f, totalDragY = 12f, thresholdPx = 64f)
    )
    assertEquals(
      com.example.ui.components.HudSwipeDirection.RIGHT,
      com.example.ui.components.classifySwipeGesture(totalDragX = 160f, totalDragY = -10f, thresholdPx = 64f)
    )
    assertEquals(
      com.example.ui.components.HudSwipeDirection.UP,
      com.example.ui.components.classifySwipeGesture(totalDragX = 8f, totalDragY = -120f, thresholdPx = 64f)
    )
    assertEquals(
      com.example.ui.components.HudSwipeDirection.DOWN,
      com.example.ui.components.classifySwipeGesture(totalDragX = -15f, totalDragY = 135f, thresholdPx = 64f)
    )
    assertEquals(
      null,
      com.example.ui.components.classifySwipeGesture(totalDragX = 25f, totalDragY = -30f, thresholdPx = 64f)
    )

    // Panel wrapping check
    assertEquals(
      com.example.ui.components.HudPanelMode.BRIEFING_CONTEXT,
      com.example.ui.components.HudPanelMode.OVERVIEW.next()
    )
    assertEquals(
      com.example.ui.components.HudPanelMode.MARKETS,
      com.example.ui.components.HudPanelMode.OVERVIEW.previous()
    )
    assertEquals(
      com.example.ui.components.HudPanelMode.OVERVIEW,
      com.example.ui.components.HudPanelMode.MARKETS.next()
    )
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hud gesture controller bar cycles panels and dismisses notifications via swipes`() {
    var activePanel by mutableStateOf(com.example.ui.components.HudPanelMode.OVERVIEW)
    var notificationCount by mutableStateOf(2)
    var feedback by mutableStateOf<String?>(null)
    val swipes = mutableListOf<com.example.ui.components.HudSwipeDirection>()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      com.example.ui.components.HudGestureControllerBar(
        activePanel = activePanel,
        activeNotificationCount = notificationCount,
        lastGestureFeedback = feedback,
        onSelectPanel = { panel ->
          activePanel = panel
          feedback = "Panel: ${panel.displayName}"
        },
        onSwipeGesture = { dir ->
          swipes.add(dir)
          when (dir) {
            com.example.ui.components.HudSwipeDirection.LEFT -> {
              activePanel = activePanel.next()
              feedback = "→ ${activePanel.displayName}"
            }
            com.example.ui.components.HudSwipeDirection.RIGHT -> {
              activePanel = activePanel.previous()
              feedback = "← ${activePanel.displayName}"
            }
            com.example.ui.components.HudSwipeDirection.DOWN -> {
              if (notificationCount > 0) {
                notificationCount -= 1
                feedback = "↓ Dismissed top alert"
              }
            }
            com.example.ui.components.HudSwipeDirection.UP -> {
              feedback = "↑ HUD Visor engaged"
            }
          }
        },
        onDismissTopNotification = {
          if (notificationCount > 0) {
            notificationCount -= 1
            feedback = "↓ Dismissed top alert"
          }
        }
      )
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("hud_gesture_controller_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_gesture_trackpad").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_active_panel_label").assertIsDisplayed()

    // 1. Swipe Left on trackpad -> advance panel from OVERVIEW to BRIEFING_CONTEXT
    composeTestRule.onNodeWithTag("hud_gesture_trackpad").performTouchInput { swipeLeft() }
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(com.example.ui.components.HudPanelMode.BRIEFING_CONTEXT, activePanel)
    assertEquals(com.example.ui.components.HudSwipeDirection.LEFT, swipes.last())
    composeTestRule.onNodeWithTag("hud_gesture_feedback_label").assertIsDisplayed()

    // 2. Swipe Right on trackpad -> rewind panel back to OVERVIEW
    composeTestRule.onNodeWithTag("hud_gesture_trackpad").performTouchInput { swipeRight() }
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(com.example.ui.components.HudPanelMode.OVERVIEW, activePanel)

    // 3. Swipe Down on trackpad -> dismiss top active notification
    composeTestRule.onNodeWithTag("hud_gesture_trackpad").performTouchInput { swipeDown() }
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(1, notificationCount)
    assertEquals(com.example.ui.components.HudSwipeDirection.DOWN, swipes.last())

    // 4. Swipe Up on trackpad -> engage HUD Visor trigger
    composeTestRule.onNodeWithTag("hud_gesture_trackpad").performTouchInput { swipeUp() }
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(com.example.ui.components.HudSwipeDirection.UP, swipes.last())

    // 5. Accessible chip selection fallback
    composeTestRule.onNodeWithTag("hud_panel_chip_markets").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(com.example.ui.components.HudPanelMode.MARKETS, activePanel)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `swipe to dismiss hud banner dismisses low battery alert on horizontal swipe`() {
    var dismissed by mutableStateOf(false)
    val warning = com.example.service.LowBatteryWarningEvent(
      batteryPercentage = 14,
      threshold = 20,
      message = "Critical power: 14% remaining.",
      triggeredAt = 1_763_140_000_000L
    )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      if (!dismissed) {
        com.example.ui.components.SwipeToDismissHudBanner(
          onDismiss = { dismissed = true },
          modifier = androidx.compose.ui.Modifier.testTag("test_swipe_dismiss_banner")
        ) {
          com.example.ui.components.LowBatteryWarningBanner(
            warning = warning,
            isPowerSaveActive = false,
            onTogglePowerSave = {},
            onDismiss = { dismissed = true }
          )
        }
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("test_swipe_dismiss_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("test_swipe_dismiss_banner").performTouchInput {
      swipeLeft(startX = right - 20f, endX = left + 20f)
    }
    composeTestRule.mainClock.advanceTimeBy(250)
    assertTrue(dismissed)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `voice interaction history card displays transcripts filters searches and triggers actions`() {
    val sampleInteractions = listOf(
      com.example.data.model.FirestoreVoiceInteraction(
        id = "vi_1",
        userId = "u_1",
        commandTranscript = "Turn on flashlight",
        jarvisResponse = "Flashlight engaged, Sir.",
        language = "en",
        actionCategory = "device_control",
        isPinned = false
      ),
      com.example.data.model.FirestoreVoiceInteraction(
        id = "vi_2",
        userId = "u_1",
        commandTranscript = "बैटरी कितनी है?",
        jarvisResponse = "वर्तमान बैटरी 82% पर है।",
        language = "hi",
        actionCategory = "device_control",
        isPinned = true
      )
    )

    var replayedId: String? = null
    var spokenId: String? = null
    var toggledPinId: String? = null
    var deletedId: String? = null
    var cleared = false

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      androidx.compose.foundation.layout.Column {
        com.example.ui.components.VoiceInteractionHistoryCard(
          interactions = sampleInteractions,
          isSyncing = false,
          onReplayCommand = { replayedId = it.id },
          onSpeakResponse = { spokenId = it.id },
          onTogglePin = { toggledPinId = it.id },
          onDeleteEntry = { deletedId = it },
          onClearAll = { cleared = true },
          expanded = true
        )
        com.example.ui.components.VoiceInteractionOverlayStrip(
          interactions = sampleInteractions,
          onReplayLatest = { replayedId = "overlay_${it.id}" },
          onSpeakLatest = { spokenId = "overlay_${it.id}" }
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("voice_interaction_history_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("voice_history_sync_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("firestore_voice_interaction_vi_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("firestore_voice_interaction_vi_2").assertIsDisplayed()

    // Trigger pin, speak, replay, delete on vi_1
    composeTestRule.onNodeWithTag("pin_voice_interaction_vi_1").performClick()
    assertEquals("vi_1", toggledPinId)

    composeTestRule.onNodeWithTag("speak_voice_interaction_vi_1").performClick()
    assertEquals("vi_1", spokenId)

    composeTestRule.onNodeWithTag("replay_voice_interaction_vi_1").performClick()
    assertEquals("vi_1", replayedId)

    // Filter to Hindi interactions
    composeTestRule.onNodeWithTag("voice_history_filter_hi").performClick()
    composeTestRule.mainClock.advanceTimeBy(100)
    composeTestRule.onNodeWithTag("firestore_voice_interaction_vi_2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("firestore_voice_interaction_vi_1").assertDoesNotExist()

    // Filter to PINNED interactions (vi_2 is pinned)
    composeTestRule.onNodeWithTag("voice_history_filter_pinned").performClick()
    composeTestRule.mainClock.advanceTimeBy(100)
    composeTestRule.onNodeWithTag("firestore_voice_interaction_vi_2").assertIsDisplayed()

    // Reset filter to ALL and search for "flashlight"
    composeTestRule.onNodeWithTag("voice_history_filter_all").performClick()
    composeTestRule.onNodeWithTag("voice_history_search_input").performTextInput("flashlight")
    composeTestRule.mainClock.advanceTimeBy(100)
    composeTestRule.onNodeWithTag("firestore_voice_interaction_vi_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("firestore_voice_interaction_vi_2").assertDoesNotExist()

    // Delete vi_1 and Clear All
    composeTestRule.onNodeWithTag("delete_voice_interaction_vi_1").performClick()
    assertEquals("vi_1", deletedId)

    composeTestRule.onNodeWithTag("clear_firestore_voice_history_button").performClick()
    assertTrue(cleared)

    // Overlay strip actions
    composeTestRule.onNodeWithTag("hud_overlay_voice_history_strip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overlay_speak_latest_interaction_btn").performClick()
    assertEquals("overlay_vi_1", spokenId)
    composeTestRule.onNodeWithTag("overlay_replay_latest_interaction_btn").performClick()
    assertEquals("overlay_vi_1", replayedId)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hud gesture controller includes voice history tab chip`() {
    var activePanel by mutableStateOf(com.example.ui.components.HudPanelMode.OVERVIEW)
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      com.example.ui.components.HudGestureControllerBar(
        activePanel = activePanel,
        activeNotificationCount = 0,
        lastGestureFeedback = null,
        onSelectPanel = { activePanel = it },
        onSwipeGesture = {},
        onDismissTopNotification = {}
      )
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("hud_panel_chip_voice_history").performScrollTo().performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(com.example.ui.components.HudPanelMode.VOICE_HISTORY, activePanel)
  }

  @Test
  fun `biometric auth manager maps capability codes, authenticators by SDK, and builds prompts`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manager = com.example.security.BiometricAuthManager(context)

    assertEquals(
      com.example.security.BiometricCapabilityStatus.AVAILABLE,
      com.example.security.BiometricAuthManager.mapCanAuthenticateResult(
        androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
      )
    )
    assertEquals(
      com.example.security.BiometricCapabilityStatus.NONE_ENROLLED,
      com.example.security.BiometricAuthManager.mapCanAuthenticateResult(
        androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
      )
    )
    assertEquals(
      com.example.security.BiometricCapabilityStatus.NO_HARDWARE,
      com.example.security.BiometricAuthManager.mapCanAuthenticateResult(
        androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE
      )
    )
    assertEquals(
      com.example.security.BiometricCapabilityStatus.UNAVAILABLE,
      com.example.security.BiometricAuthManager.mapCanAuthenticateResult(
        androidx.biometric.BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE
      )
    )

    val api30Auth = manager.allowedAuthenticatorsForSdk(android.os.Build.VERSION_CODES.R)
    assertTrue((api30Auth and androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG) != 0)
    assertTrue((api30Auth and androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK) != 0)
    assertTrue((api30Auth and androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0)

    val api29Auth = manager.allowedAuthenticatorsForSdk(android.os.Build.VERSION_CODES.Q)
    assertEquals(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK, api29Auth)

    val hudPrompt = manager.buildPromptInfo(com.example.security.BiometricAuthPurpose.HUD_ACCESS)
    assertEquals(context.getString(R.string.biometric_hud_title), hudPrompt.title.toString())
    assertEquals(context.getString(R.string.biometric_hud_subtitle), hudPrompt.subtitle.toString())

    val vaultPrompt = manager.buildPromptInfo(com.example.security.BiometricAuthPurpose.SENSITIVE_DATA)
    assertEquals(context.getString(R.string.biometric_vault_title), vaultPrompt.title.toString())

    val settingsPrompt = manager.buildPromptInfo(com.example.security.BiometricAuthPurpose.SECURITY_SETTINGS)
    assertEquals(context.getString(R.string.biometric_settings_title), settingsPrompt.title.toString())

    val enrollIntent = manager.buildBiometricEnrollIntent()
    assertNotNull(enrollIntent.action)
  }

  @Test
  fun `hud preferences datastore persists biometric lock settings and resets cleanly`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testPrefsFile = java.io.File(context.filesDir, "test_biometric_prefs_${System.nanoTime()}.preferences_pb")
    val job1 = kotlinx.coroutines.SupervisorJob()
    val scope1 = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job1)

    val store1 = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = scope1,
      produceFile = { testPrefsFile }
    )
    val manager1 = HudPreferencesManager(store1)
    manager1.saveBiometricHudLockEnabled(true)
    manager1.saveBiometricSensitiveDataLockEnabled(true)
    job1.cancel()

    val job2 = kotlinx.coroutines.SupervisorJob()
    val scope2 = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job2)
    val store2 = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = scope2,
      produceFile = { testPrefsFile }
    )
    val manager2 = HudPreferencesManager(store2)
    val restored = manager2.preferencesFlow.first()

    assertTrue(restored.biometricHudLockEnabled)
    assertTrue(restored.biometricSensitiveDataLockEnabled)

    manager2.resetDefaults()
    val afterReset = manager2.preferencesFlow.first()
    assertEquals(false, afterReset.biometricHudLockEnabled)
    assertEquals(false, afterReset.biometricSensitiveDataLockEnabled)

    job2.cancel()
    testPrefsFile.delete()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `biometric hud lock overlay displays lock state and invokes unlock, enroll, and signout callbacks`() {
    var unlockClicked = false
    var enrollClicked = false
    var signOutClicked = false

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      com.example.ui.components.BiometricHudLockOverlay(
        visible = true,
        capability = com.example.security.BiometricCapabilityStatus.NONE_ENROLLED,
        errorMessage = "Biometric verification required",
        onUnlockClick = { unlockClicked = true },
        onEnrollClick = { enrollClicked = true },
        onSignOutClick = { signOutClicked = true }
      )
    }

    composeTestRule.mainClock.advanceTimeBy(200)
    composeTestRule.onNodeWithTag("biometric_hud_lock_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithText("J.A.R.V.I.S // HUD LOCKED").assertIsDisplayed()
    composeTestRule.onNodeWithTag("biometric_capability_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("biometric_auth_error_banner").assertIsDisplayed()

    composeTestRule.onNodeWithTag("unlock_hud_biometric_button").performClick()
    assertTrue(unlockClicked)

    composeTestRule.onNodeWithTag("enroll_biometrics_button").performClick()
    assertTrue(enrollClicked)

    composeTestRule.onNodeWithTag("biometric_lock_signout_button").performClick()
    assertTrue(signOutClicked)
  }

  @Test
  @Config(qualifiers = "w411dp-h1200dp")
  fun `sensitive data vault gate and biometric security hud card trigger protection actions`() {
    var vaultUnlockClicked = false
    var hudLockToggled: Boolean? = null
    var sensitiveLockToggled: Boolean? = null
    var lockVaultNowClicked = false
    var enrollClicked = false

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      androidx.compose.foundation.layout.Column {
        com.example.ui.components.SensitiveDataVaultGate(
          vaultTitle = "NEURAL MEMORY CORE LOCKED",
          vaultDescription = "Authenticate to unlock personal neural memories.",
          capability = com.example.security.BiometricCapabilityStatus.AVAILABLE,
          errorMessage = "Fingerprint mismatch",
          onUnlockVault = { vaultUnlockClicked = true },
          onEnrollBiometrics = { enrollClicked = true }
        )
        com.example.ui.components.BiometricSecurityHudCard(
          hudLockEnabled = true,
          sensitiveDataLockEnabled = false,
          isSessionVaultUnlocked = true,
          capability = com.example.security.BiometricCapabilityStatus.NONE_ENROLLED,
          onToggleHudLock = { hudLockToggled = it },
          onToggleSensitiveDataLock = { sensitiveLockToggled = it },
          onLockVaultNow = { lockVaultNowClicked = true },
          onEnrollBiometrics = { enrollClicked = true }
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("sensitive_data_vault_gate").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sensitive_vault_error_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("unlock_sensitive_data_button").performClick()
    assertTrue(vaultUnlockClicked)

    composeTestRule.onNodeWithTag("biometric_security_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_lock_vault_now_btn").performClick()
    assertTrue(lockVaultNowClicked)

    composeTestRule.onNodeWithTag("hud_toggle_biometric_hud_lock").performClick()
    assertEquals(false, hudLockToggled)

    composeTestRule.onNodeWithTag("hud_toggle_biometric_sensitive_lock").performClick()
    assertEquals(true, sensitiveLockToggled)

    composeTestRule.onNodeWithTag("card_enroll_biometrics_button").performClick()
    assertTrue(enrollClicked)
  }

  @Test
  @Config(qualifiers = "w411dp-h1200dp")
  fun `hud settings dialog toggles biometric protection switches`() {
    var hudLockToggled: Boolean? = null
    var sensitiveLockToggled: Boolean? = null

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      com.example.ui.components.HudSettingsDialog(
        currentTheme = HudThemeStyle.CYBER_CYAN,
        showEmaOverlay = true,
        isHudVisorActive = false,
        onSelectTheme = {},
        onToggleEmaOverlay = {},
        onToggleHudVisor = {},
        onResetDefaults = {},
        onDismiss = {},
        biometricHudLockEnabled = false,
        biometricSensitiveDataLockEnabled = false,
        biometricCapability = com.example.security.BiometricCapabilityStatus.AVAILABLE,
        onToggleBiometricHudLock = { hudLockToggled = it },
        onToggleBiometricSensitiveLock = { sensitiveLockToggled = it }
      )
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("settings_toggle_biometric_hud_lock").performScrollTo().performClick()
    assertEquals(true, hudLockToggled)

    composeTestRule.onNodeWithTag("settings_toggle_biometric_sensitive_lock").performScrollTo().performClick()
    assertEquals(true, sensitiveLockToggled)
  }

  @Test
  fun `supported voice language detects hindi, bengali, and english transcripts accurately`() {
    assertEquals(
      SupportedVoiceLanguage.HINDI,
      SupportedVoiceLanguage.detectFromText("मेरी बैटरी कितनी प्रतिशत है?", "en")
    )
    assertEquals(
      SupportedVoiceLanguage.BENGALI,
      SupportedVoiceLanguage.detectFromText("আজকের আবহাওয়া কেমন?", "en")
    )
    assertEquals(
      SupportedVoiceLanguage.ENGLISH,
      SupportedVoiceLanguage.detectFromText("Summarize my schedule for today", "en")
    )
    assertEquals(
      SupportedVoiceLanguage.HINDI,
      SupportedVoiceLanguage.detectFromText("Aaj ka weather batao", "hi")
    )
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `voice gemini command status card shows hindi, bengali, gemini routing, and error retry`() {
    var routeState by mutableStateOf<com.example.ui.VoiceGeminiRouteState>(
      com.example.ui.VoiceGeminiRouteState.Idle
    )
    var recognitionState by mutableStateOf<SpeechRecognitionState>(
      SpeechRecognitionState.Listening(SupportedVoiceLanguage.HINDI)
    )
    var langCode by mutableStateOf("hi")
    var listening by mutableStateOf(true)
    var transcript by mutableStateOf("कल सुबह मीटिंग का रिमाइंडर सेट करो")
    var retried = false

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        com.example.ui.components.VoiceGeminiCommandStatusCard(
          selectedLanguage = langCode,
          isListening = listening,
          speechTranscript = transcript,
          recognitionState = recognitionState,
          routeState = routeState,
          onRetryMic = { retried = true }
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("voice_gemini_status_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("voice_gemini_stage_label").assertIsDisplayed()
    composeTestRule.onNodeWithText("लाइव वॉयस ट्रांसक्रिप्शन (hi-IN)").assertIsDisplayed()

    // Transition to RoutingToGemini in Bengali
    listening = false
    langCode = "bn"
    transcript = "আজকের প্রধান খবর বলো"
    recognitionState = SpeechRecognitionState.Processing
    routeState = com.example.ui.VoiceGeminiRouteState.RoutingToGemini(
      transcript = transcript,
      language = SupportedVoiceLanguage.BENGALI,
      confidence = 0.94f
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("ROUTING TO GEMINI (bn-IN)").assertIsDisplayed()

    // Transition to SpeechRecognizer Error with Retry CTA
    transcript = ""
    recognitionState = SpeechRecognitionState.Error(
      errorCode = android.speech.SpeechRecognizer.ERROR_NO_MATCH,
      message = "No speech recognized. Please speak clearly.",
      isRecoverable = false
    )
    routeState = com.example.ui.VoiceGeminiRouteState.Idle
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("VOICE RECOGNITION ERROR").assertIsDisplayed()
    composeTestRule.onNodeWithTag("voice_retry_mic_button").performClick()
    assertTrue(retried)
  }

  @Test
  fun `room migration 4 to 5 creates conversation_history and long_term_memories matching room schema`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = java.io.File(context.cacheDir, "jarvis_migration_test_${System.nanoTime()}.db")
    if (dbFile.exists()) dbFile.delete()

    // Create a version-4 SQLite database matching pre-migration schema
    val sqliteDb = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS `offline_commands` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `pattern` TEXT NOT NULL, `language` TEXT NOT NULL, `actionType` TEXT NOT NULL, `parameter` TEXT NOT NULL, `responseTemplate` TEXT NOT NULL, `category` TEXT NOT NULL)")
    sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS `dictionary_mappings` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `englishTerm` TEXT NOT NULL, `hindiTerm` TEXT NOT NULL, `bengaliTerm` TEXT NOT NULL, `category` TEXT NOT NULL)")
    sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS `daily_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL, `category` TEXT NOT NULL, `dateString` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
    sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS `user_preferences` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))")
    sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS `voice_command_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `commandText` TEXT NOT NULL, `language` TEXT NOT NULL, `actionCategory` TEXT NOT NULL, `responseSummary` TEXT NOT NULL, `executedCount` INTEGER NOT NULL, `isPinned` INTEGER NOT NULL, `executedAt` INTEGER NOT NULL)")
    sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS `stock_price_alerts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `symbol` TEXT NOT NULL, `thresholdPrice` REAL NOT NULL, `direction` TEXT NOT NULL, `isEnabled` INTEGER NOT NULL, `hasTriggered` INTEGER NOT NULL, `lastTriggeredPrice` REAL, `lastTriggeredAt` INTEGER, `createdAt` INTEGER NOT NULL)")
    sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS `cached_market_data` (`symbol` TEXT NOT NULL, `companyName` TEXT NOT NULL, `exchange` TEXT NOT NULL, `currentPrice` REAL NOT NULL, `change` REAL NOT NULL, `changePercent` REAL NOT NULL, `openPrice` REAL NOT NULL, `highPrice` REAL NOT NULL, `lowPrice` REAL NOT NULL, `previousClose` REAL NOT NULL, `volume` INTEGER NOT NULL, `marketCap` INTEGER NOT NULL, `peRatio` REAL, `week52High` REAL NOT NULL, `week52Low` REAL NOT NULL, `currency` TEXT NOT NULL, `priceTimestamp` INTEGER NOT NULL, `historicalClosesSerialized` TEXT NOT NULL, `feedMode` TEXT NOT NULL, `cachedAt` INTEGER NOT NULL, PRIMARY KEY(`symbol`))")
    sqliteDb.execSQL("INSERT INTO `user_preferences` (`key`, `value`) VALUES ('preferred_language', 'hi')")
    sqliteDb.version = 4
    sqliteDb.close()

    // Open with Room using MIGRATION_4_5 (no fallback) so Room validates exact v5 schema match
    val migratedDb = androidx.room.Room.databaseBuilder(
      context,
      JarvisRoomDatabase::class.java,
      dbFile.absolutePath
    )
      .addMigrations(
        JarvisRoomDatabase.MIGRATION_1_2,
        JarvisRoomDatabase.MIGRATION_2_3,
        JarvisRoomDatabase.MIGRATION_3_4,
        JarvisRoomDatabase.MIGRATION_4_5,
        JarvisRoomDatabase.MIGRATION_5_6
      )
      .allowMainThreadQueries()
      .build()

    try {
      assertEquals("hi", migratedDb.userPreferenceDao().getPreference("preferred_language"))
      val turnId = migratedDb.conversationHistoryDao().insertTurn(
        com.example.data.local.ConversationTurnEntity(
          role = "user",
          content = "Test migration turn",
          language = "en"
        )
      )
      assertTrue(turnId > 0L)
      val memId = migratedDb.longTermMemoryDao().upsertMemory(
        com.example.data.local.LongTermMemoryEntity(
          memoryKey = "Migration Check",
          fact = "Schema v6 verified",
          category = "System",
          importanceScore = 9
        )
      )
      assertTrue(memId > 0L)
      migratedDb.smartDeviceDao().upsertDevice(
        com.example.data.local.SmartDeviceEntity(
          id = "mig_light_1",
          userId = "local",
          name = "Studio Lamp",
          room = "Studio",
          deviceType = "LIGHT",
          protocol = "MQTT",
          commandTopic = "home/studio/lamp/set",
          stateTopic = "home/studio/lamp/state",
          payloadFormat = "JSON",
          powerOn = true,
          brightnessPercent = 85,
          targetTempC = 22.0,
          currentTempC = 24.0,
          thermostatMode = "AUTO",
          locked = true,
          online = true
        )
      )
      assertEquals(1, migratedDb.smartDeviceDao().countDevices())
      assertEquals(1, migratedDb.conversationHistoryDao().countTurns())
      assertEquals(1, migratedDb.longTermMemoryDao().countMemories())
    } finally {
      migratedDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `local memory repository stores multilingual conversation turns and builds context summary`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      JarvisRoomDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val repo = com.example.data.repository.LocalMemoryRepository(
        conversationHistoryDao = db.conversationHistoryDao(),
        longTermMemoryDao = db.longTermMemoryDao(),
        userPreferenceDao = db.userPreferenceDao()
      )

      val id1 = repo.recordConversationTurn(
        role = "user",
        content = "मेरा कल का शेड्यूल याद रखो",
        language = "hi",
        commandType = "voice_query",
        timestamp = 1000L
      )
      val id2 = repo.recordConversationTurn(
        role = "jarvis",
        content = "कल सुबह 9 बजे मीटिंग निर्धारित है।",
        language = "hi",
        commandType = "chat",
        timestamp = 2000L
      )
      val id3 = repo.recordConversationTurn(
        role = "user",
        content = "আজ রাতের ডিনারের সময় মনে রাখো",
        language = "bn",
        commandType = "voice_query",
        isImportantMemory = true,
        timestamp = 3000L
      )

      assertTrue(id1 > 0L && id2 > 0L && id3 > 0L)

      val history = repo.conversationHistory.first()
      assertEquals(3, history.size)
      assertEquals("मेरा कल का शेड्यूल याद रखो", history[0].content)
      assertEquals("আজ রাতের ডিনারের সময় মনে রাখো", history[2].content)

      val searchResults = repo.searchConversationHistory("ডিনারের").first()
      assertEquals(1, searchResults.size)
      assertEquals("bn", searchResults[0].language)

      val summary = repo.buildConversationContextSummary(limit = 2)
      assertTrue(summary.contains("JARVIS (hi): कल सुबह 9 बजे"))
      assertTrue(summary.contains("User (bn): আজ রাতের ডিনারের"))

      repo.deleteConversationTurn(id2)
      assertEquals(2, db.conversationHistoryDao().countTurns())

      repo.clearConversationHistory()
      assertEquals(0, db.conversationHistoryDao().countTurns())
    } finally {
      db.close()
    }
  }

  @Test
  fun `long term memory and user preferences persist, deduplicate, merge, and seed cleanly`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      JarvisRoomDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      JarvisRoomDatabase.seedInitialData(db)
      val repo = com.example.data.repository.LocalMemoryRepository(
        conversationHistoryDao = db.conversationHistoryDao(),
        longTermMemoryDao = db.longTermMemoryDao(),
        userPreferenceDao = db.userPreferenceDao()
      )

      // Seeded preferences and long-term identity memories should be populated
      assertEquals("en", repo.getUserPreference("preferred_language"))
      assertEquals("Subrata Nath", repo.getUserPreference("user_name"))
      val seededMemories = repo.longTermMemories.first()
      assertTrue(seededMemories.any { it.memoryKey == "User Identity" })
      assertTrue(seededMemories.any { it.memoryKey == "Home Location" })

      // Upserting by same memoryKey should update existing row cleanly instead of duplicating
      repo.upsertLongTermMemory(
        key = "Favorite Beverage",
        fact = "Black coffee without sugar",
        category = "Preferences",
        importanceScore = 6
      )
      repo.upsertLongTermMemory(
        key = "Favorite Beverage",
        fact = "Assam tea with ginger",
        category = "Preferences",
        importanceScore = 8
      )
      val allLocal = repo.longTermMemories.first()
      assertEquals(1, allLocal.count { it.memoryKey == "Favorite Beverage" })
      assertEquals("Assam tea with ginger", allLocal.first { it.memoryKey == "Favorite Beverage" }.fact)

      // Merging cloud memories with local Room memories avoids duplicates & preserves cloud IDs
      val merged = repo.getMergedMemories(
        listOf(
          com.example.data.model.JarvisMemory(
            id = "cloud_id_1",
            userId = "u_1",
            key = "Favorite Beverage",
            fact = "Assam tea with ginger",
            category = "Preferences"
          ),
          com.example.data.model.JarvisMemory(
            id = "cloud_id_2",
            userId = "u_1",
            key = "Work Project",
            fact = "JARVIS Android HUD",
            category = "Work"
          )
        )
      )
      assertEquals(1, merged.count { it.key == "Favorite Beverage" })
      assertEquals("cloud_id_1", merged.first { it.key == "Favorite Beverage" }.id)
      assertTrue(merged.any { it.key == "User Identity" && it.id.startsWith("room_") })
      assertTrue(merged.any { it.key == "Work Project" })

      // Delete by room_ synthetic ID & verify preference mutations
      val roomIdentityId = merged.first { it.key == "User Identity" }.id
      repo.deleteLongTermMemoryByCloudId(roomIdentityId)
      assertTrue(repo.longTermMemories.first().none { it.memoryKey == "User Identity" })

      repo.setUserPreference("preferred_language", "bn")
      assertEquals("bn", repo.getUserPreference("preferred_language"))
      val prefList = repo.userPreferences.first()
      assertTrue(prefList.any { it.key == "preferred_language" && it.value == "bn" })

      repo.deleteUserPreference("preferred_language")
      assertEquals(null, repo.getUserPreference("preferred_language"))

      repo.clearAllUserPreferences()
      assertTrue(repo.getAllUserPreferences().isEmpty())
    } finally {
      db.close()
    }
  }

  @Test
  fun `system intent handler dispatches wifi panel, volume panel, settings, alarm, and records telemetry`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dispatchedIntents = mutableListOf<android.content.Intent>()
    val deviceManager = VivoDeviceManager(
      context = context,
      intentLauncher = { intent ->
        dispatchedIntents.add(intent)
        true
      }
    )

    try {
      val wifiMsg = deviceManager.toggleWifiPanel(turnOnHint = true, language = "en")
      assertTrue(wifiMsg.contains("Wi-Fi", ignoreCase = true))
      assertEquals(android.provider.Settings.Panel.ACTION_WIFI, dispatchedIntents.last().action)
      assertTrue((dispatchedIntents.last().flags and android.content.Intent.FLAG_ACTIVITY_NEW_TASK) != 0)

      deviceManager.openVolumePanel("en")
      assertEquals(android.provider.Settings.Panel.ACTION_VOLUME, dispatchedIntents.last().action)

      deviceManager.openSystemSetting(com.example.device.SettingType.BLUETOOTH)
      assertEquals(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS, dispatchedIntents.last().action)

      deviceManager.openSystemSetting(com.example.device.SettingType.LOCATION)
      assertEquals(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS, dispatchedIntents.last().action)

      deviceManager.setAlarmIntent(7, 30, "Morning Briefing")
      val alarmIntent = dispatchedIntents.last()
      assertEquals(android.provider.AlarmClock.ACTION_SET_ALARM, alarmIntent.action)
      assertEquals(7, alarmIntent.getIntExtra(android.provider.AlarmClock.EXTRA_HOUR, -1))
      assertEquals(30, alarmIntent.getIntExtra(android.provider.AlarmClock.EXTRA_MINUTES, -1))
      assertEquals("Morning Briefing", alarmIntent.getStringExtra(android.provider.AlarmClock.EXTRA_MESSAGE))

      val telemetry = deviceManager.recentIntentExecutions.value
      assertEquals(5, telemetry.size)
      assertTrue(telemetry.all { it.succeeded })
    } finally {
      deviceManager.cleanup()
    }
  }

  @Test
  fun `jarvis brain routes voice commands for wifi toggle, volume percentage, alarm, and multilingual app launches`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dispatchedIntents = mutableListOf<android.content.Intent>()
    val deviceManager = VivoDeviceManager(
      context = context,
      intentLauncher = { intent ->
        dispatchedIntents.add(intent)
        true
      }
    )
    val brain = com.example.ai.JarvisBrain(
      deviceManager = deviceManager,
      searchService = com.example.search.WebSearchService()
    )

    try {
      // 1. Toggle Wi-Fi via voice
      val wifiAction = brain.processUserCommand(
        userPrompt = "turn on wifi",
        currentLanguage = "en",
        activeMemories = emptyList(),
        isVoiceCommand = true
      ) {}
      assertTrue(wifiAction is com.example.ai.JarvisAction.DeviceCommand)
      assertEquals("setting_wifi", (wifiAction as com.example.ai.JarvisAction.DeviceCommand).actionType)
      assertEquals(android.provider.Settings.Panel.ACTION_WIFI, dispatchedIntents.last().action)

      // 2. Volume percentage via voice
      val volAction = brain.processUserCommand(
        userPrompt = "set volume to 60%",
        currentLanguage = "en",
        activeMemories = emptyList(),
        isVoiceCommand = true
      ) {}
      assertTrue(volAction is com.example.ai.JarvisAction.DeviceCommand)
      assertEquals("volume_level", (volAction as com.example.ai.JarvisAction.DeviceCommand).actionType)
      assertTrue(volAction.responseText.contains("60%"))

      // 3. Open System Volume Panel
      val volPanelAction = brain.processUserCommand(
        userPrompt = "open volume panel",
        currentLanguage = "en",
        activeMemories = emptyList(),
        isVoiceCommand = true
      ) {}
      assertEquals("panel_volume", (volPanelAction as com.example.ai.JarvisAction.DeviceCommand).actionType)
      assertEquals(android.provider.Settings.Panel.ACTION_VOLUME, dispatchedIntents.last().action)

      // 4. Set Alarm via voice
      val alarmAction = brain.processUserCommand(
        userPrompt = "set alarm for 6:45 am",
        currentLanguage = "en",
        activeMemories = emptyList(),
        isVoiceCommand = true
      ) {}
      assertEquals("set_alarm", (alarmAction as com.example.ai.JarvisAction.DeviceCommand).actionType)
      assertEquals(android.provider.AlarmClock.ACTION_SET_ALARM, dispatchedIntents.last().action)
      assertEquals(6, dispatchedIntents.last().getIntExtra(android.provider.AlarmClock.EXTRA_HOUR, -1))
      assertEquals(45, dispatchedIntents.last().getIntExtra(android.provider.AlarmClock.EXTRA_MINUTES, -1))

      // 5. Dynamic app launches across English, Bengali & Hindi
      val spotifyAction = brain.processUserCommand(
        userPrompt = "launch Spotify",
        currentLanguage = "en",
        activeMemories = emptyList(),
        isVoiceCommand = true
      ) {}
      assertEquals("app_launch", (spotifyAction as com.example.ai.JarvisAction.DeviceCommand).actionType)
      assertTrue(spotifyAction.responseText.contains("Spotify", ignoreCase = true))

      val bnCameraAction = brain.processUserCommand(
        userPrompt = "ক্যামেরা খোলো",
        currentLanguage = "bn",
        activeMemories = emptyList(),
        isVoiceCommand = true
      ) {}
      assertEquals("app_launch", (bnCameraAction as com.example.ai.JarvisAction.DeviceCommand).actionType)
      assertEquals(android.provider.MediaStore.ACTION_IMAGE_CAPTURE, dispatchedIntents.last().action)

      val hiChromeAction = brain.processUserCommand(
        userPrompt = "क्रोम खोलो",
        currentLanguage = "hi",
        activeMemories = emptyList(),
        isVoiceCommand = true
      ) {}
      assertEquals("app_launch", (hiChromeAction as com.example.ai.JarvisAction.DeviceCommand).actionType)
      assertTrue(hiChromeAction.responseText.contains("Browser", ignoreCase = true) || hiChromeAction.responseText.contains("Chrome", ignoreCase = true))
    } finally {
      deviceManager.cleanup()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hud scan line overlay renders across animation frames without blocking touches and hides when disabled`() {
    var visible by mutableStateOf(true)
    var activeMode by mutableStateOf(false)
    var alertMode by mutableStateOf(false)
    var underlyingClickedCount by mutableStateOf(0)

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        androidx.compose.foundation.layout.Box(
          modifier = Modifier.fillMaxSize()
        ) {
          androidx.compose.material3.Button(
            onClick = { underlyingClickedCount++ },
            modifier = Modifier.testTag("underlying_hud_action_button")
          ) {
            androidx.compose.material3.Text("Execute Core")
          }
          com.example.ui.components.HudScanLineOverlay(
            visible = visible,
            themeStyle = HudThemeStyle.CYBER_CYAN,
            isActiveMode = activeMode,
            isAlertMode = alertMode
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_scan_line_overlay").assertIsDisplayed()

    // Ensure touch input passes through the scan-line Canvas overlay cleanly
    composeTestRule.onNodeWithTag("underlying_hud_action_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, underlyingClickedCount)

    // Switch into active + alert mode and advance animation clock frames cleanly
    activeMode = true
    alertMode = true
    composeTestRule.mainClock.advanceTimeBy(1400L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_scan_line_overlay").assertIsDisplayed()

    // Disable scan-line overlay and confirm AnimatedVisibility removes it
    visible = false
    composeTestRule.mainClock.advanceTimeBy(400L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_scan_line_overlay").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hud settings dialog toggles scan line overlay and datastore persists preference`(): Unit = runBlocking {
    var scanLineEnabled by mutableStateOf(true)

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        com.example.ui.components.HudSettingsDialog(
          currentTheme = HudThemeStyle.CYBER_CYAN,
          showEmaOverlay = true,
          isHudVisorActive = false,
          onSelectTheme = {},
          onToggleEmaOverlay = {},
          onToggleHudVisor = {},
          onResetDefaults = {},
          onDismiss = {},
          showScanLineOverlay = scanLineEnabled,
          onToggleScanLineOverlay = { scanLineEnabled = it }
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_toggle_scan_line_overlay").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(false, scanLineEnabled)

    // Verify DataStore persists showScanLineOverlay = false across restarts and resets back to true
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testPrefsFile = java.io.File(context.filesDir, "test_scanline_prefs_${System.nanoTime()}.preferences_pb")
    val job1 = kotlinx.coroutines.SupervisorJob()
    val scope1 = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job1)
    val store1 = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = scope1,
      produceFile = { testPrefsFile }
    )
    val manager1 = HudPreferencesManager(store1)
    assertEquals(true, manager1.preferencesFlow.first().showScanLineOverlay)
    manager1.saveShowScanLineOverlay(false)
    job1.cancel()

    val job2 = kotlinx.coroutines.SupervisorJob()
    val scope2 = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job2)
    val store2 = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = scope2,
      produceFile = { testPrefsFile }
    )
    val manager2 = HudPreferencesManager(store2)
    assertEquals(false, manager2.preferencesFlow.first().showScanLineOverlay)
    manager2.resetDefaults()
    assertEquals(true, manager2.preferencesFlow.first().showScanLineOverlay)

    job2.cancel()
    testPrefsFile.delete()
  }

  @Test
  fun `speech manager resolves multilingual transcripts in hindi, bengali, and english and transitions cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val speechManager = com.example.voice.SpeechManager(context)
    val received = mutableListOf<String>()
    speechManager.onResultListener = { received.add(it) }

    try {
      // Hindi voice command
      speechManager.setLanguage("en")
      speechManager.submitExternalRecognitionResult(
        matches = listOf("आज का मौसम कैसा है"),
        confidences = floatArrayOf(0.95f)
      )
      assertEquals("hi-IN", speechManager.activeLanguageTag.value)
      assertEquals(0.95f, speechManager.lastConfidence.value, 0.001f)
      assertTrue(speechManager.recognitionState.value is SpeechRecognitionState.Result)
      assertEquals(
        SupportedVoiceLanguage.HINDI,
        (speechManager.recognitionState.value as SpeechRecognitionState.Result).language
      )

      // Bengali voice command
      speechManager.submitExternalRecognitionResult(
        matches = listOf("আমার লক্ষ্য দেখাও"),
        confidences = floatArrayOf(0.91f)
      )
      assertEquals("bn-IN", speechManager.activeLanguageTag.value)
      assertEquals(
        SupportedVoiceLanguage.BENGALI,
        (speechManager.recognitionState.value as SpeechRecognitionState.Result).language
      )

      // English voice command
      speechManager.setLanguage("en")
      speechManager.submitExternalRecognitionResult(
        matches = listOf("open settings"),
        confidences = floatArrayOf(0.97f)
      )
      assertEquals("en-US", speechManager.activeLanguageTag.value)
      assertEquals(3, received.size)

      // Stop listening when idle stays non-crashing and cancel resets to Idle
      speechManager.cancelListening()
      assertEquals(SpeechRecognitionState.Idle, speechManager.recognitionState.value)
      assertEquals("", speechManager.speechTranscript.value)
    } finally {
      speechManager.destroy()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `voice status card triggers stop listening and system voice dialog fallback actions`() {
    var listening by mutableStateOf(true)
    var recognitionState by mutableStateOf<SpeechRecognitionState>(
      SpeechRecognitionState.Listening(SupportedVoiceLanguage.BENGALI)
    )
    var stopClicked = false
    var systemVoiceClicked = false

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        com.example.ui.components.VoiceGeminiCommandStatusCard(
          selectedLanguage = "bn",
          isListening = listening,
          speechTranscript = "",
          recognitionState = recognitionState,
          routeState = com.example.ui.VoiceGeminiRouteState.Idle,
          onRetryMic = {},
          onStopListening = { stopClicked = true },
          onLaunchSystemVoiceDialog = { systemVoiceClicked = true }
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("voice_stop_listening_button").performClick()
    assertTrue(stopClicked)

    listening = false
    recognitionState = SpeechRecognitionState.Error(
      errorCode = android.speech.SpeechRecognizer.ERROR_CLIENT,
      message = "Speech recognition client error",
      isRecoverable = true
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("voice_system_dialog_button").performClick()
    assertTrue(systemVoiceClicked)
  }

  @Test
  fun `battery manager system service populates battery percentage when sticky broadcast lacks level`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager
    val shadowBm = org.robolectric.Shadows.shadowOf(bm)
    shadowBm.setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY, 73)
    shadowBm.setIntProperty(
      android.os.BatteryManager.BATTERY_PROPERTY_STATUS,
      android.os.BatteryManager.BATTERY_STATUS_DISCHARGING
    )

    val monitor = com.example.service.SystemStatusMonitorService(context = context)
    try {
      val resolved = monitor.refreshBatteryFromBatteryManager()
      assertEquals(73, resolved)
      assertEquals(73, monitor.systemStatus.value.batteryPercentage)
      assertEquals(false, monitor.systemStatus.value.isCharging)

      // Also verify intent without EXTRA_LEVEL falls back to BatteryManager capacity
      shadowBm.setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY, 44)
      val partialIntent = android.content.Intent(android.content.Intent.ACTION_BATTERY_CHANGED).apply {
        putExtra(android.os.BatteryManager.EXTRA_STATUS, android.os.BatteryManager.BATTERY_STATUS_CHARGING)
        putExtra(android.os.BatteryManager.EXTRA_PLUGGED, android.os.BatteryManager.BATTERY_PLUGGED_AC)
      }
      monitor.evaluateBatteryIntent(partialIntent)
      assertEquals(44, monitor.systemStatus.value.batteryPercentage)
      assertTrue(monitor.systemStatus.value.isCharging)
      assertEquals("AC", monitor.systemStatus.value.chargingSource)
    } finally {
      monitor.cleanup()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `jarvis hud top status bar displays live battery percentage and power state`() {
    var batteryPct by mutableStateOf(73)
    var isCharging by mutableStateOf(false)
    var chargingSource by mutableStateOf("Discharging")
    var isLow by mutableStateOf(false)

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        com.example.ui.screens.JarvisTopBar(
          selectedLanguage = "en",
          isMuted = false,
          isHudOverlayActive = false,
          modelName = "Vivo X200",
          isVivo = true,
          onLanguageChange = {},
          onToggleHudOverlay = {},
          onToggleMute = {},
          onSignOutClick = {},
          batteryPercentage = batteryPct,
          isBatteryCharging = isCharging,
          chargingSource = chargingSource,
          isLowBattery = isLow,
          isOnline = true,
          connectivityLabel = "WI-FI"
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_status_bar_telemetry").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_status_bar_battery").assertIsDisplayed()
    composeTestRule.onNodeWithText("73%").assertIsDisplayed()
    composeTestRule.onNodeWithText("NOMINAL").assertIsDisplayed()

    // Drop to low battery
    batteryPct = 18
    isLow = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("18%").assertIsDisplayed()
    composeTestRule.onNodeWithText("LOW POWER").assertIsDisplayed()

    // Plugged into AC charger
    batteryPct = 89
    isCharging = true
    isLow = false
    chargingSource = "AC"
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("89%").assertIsDisplayed()
    composeTestRule.onNodeWithText("AC").assertIsDisplayed()
  }

  @Test
  fun `hey jarvis wake word matcher and detector recognize english, hindi, and bengali hotwords`() {
    // English standalone and inline command
    val enStandalone = com.example.voice.WakeWordMatcher.match("Hey Jarvis")
    assertTrue(enStandalone.matched)
    assertEquals("", enStandalone.remainingCommand)

    val enInline = com.example.voice.WakeWordMatcher.match("Hey Jarvis, turn on Wi-Fi")
    assertTrue(enInline.matched)
    assertEquals("turn on Wi-Fi", enInline.remainingCommand)

    // Hindi hotword + command
    val hiMatch = com.example.voice.WakeWordMatcher.match("हे जार्विस आज का मौसम बताओ", "hi")
    assertTrue(hiMatch.matched)
    assertEquals(SupportedVoiceLanguage.HINDI, hiMatch.detectedLanguage)
    assertEquals("आज का मौसम बताओ", hiMatch.remainingCommand)

    // Bengali hotword + command
    val bnMatch = com.example.voice.WakeWordMatcher.match("হে জার্ভিস আলো জ্বালাও", "bn")
    assertTrue(bnMatch.matched)
    assertEquals(SupportedVoiceLanguage.BENGALI, bnMatch.detectedLanguage)
    assertEquals("আলো জ্বালাও", bnMatch.remainingCommand)

    // Unrelated phrase rejected
    val nonWake = com.example.voice.WakeWordMatcher.match("what is the battery percentage")
    assertEquals(false, nonWake.matched)

    // Detector triggers state update & callback
    val context = ApplicationProvider.getApplicationContext<Context>()
    val detector = com.example.voice.HeyJarvisWakeWordDetector(context)
    var triggeredCommand: String? = null
    detector.onWakeWordDetected = { result ->
      triggeredCommand = result.remainingCommand
    }
    try {
      val result = detector.evaluateTranscriptForWakeWord("Hey Jarvis open calendar")
      assertTrue(result.matched)
      assertEquals("open calendar", triggeredCommand)
      assertEquals(1, detector.detectionCount.value)
      assertTrue(
        detector.wakeWordState.value is com.example.voice.WakeWordState.WakeWordDetected ||
          detector.wakeWordState.value is com.example.voice.WakeWordState.PausedForCommandCapture
      )
    } finally {
      detector.destroy()
    }
  }

  @Test
  fun `android voice interaction session service and bridge emit assist trigger events`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.voice.VoiceInteractionBridge.clearTriggerEvent()

    val sessionService = org.robolectric.Robolectric.buildService(
      com.example.voice.JarvisVoiceInteractionSessionService::class.java
    ).create().get()
    val session = sessionService.onNewSession(null)
    assertTrue(session is com.example.voice.JarvisVoiceInteractionSession)

    com.example.voice.VoiceInteractionBridge.emitTrigger(
      source = "VoiceInteractionSession",
      inlineCommand = "check portfolio",
      assistContextSummary = "Home"
    )
    val event = com.example.voice.VoiceInteractionBridge.latestTriggerEvent.value
    assertNotNull(event)
    assertEquals("check portfolio", event?.inlineCommand)

    val assistIntent = com.example.voice.VoiceInteractionBridge.buildAssistLaunchIntent(
      context = context,
      inlineCommand = "check weather"
    )
    assertEquals(android.content.Intent.ACTION_ASSIST, assistIntent.action)
    assertTrue(assistIntent.getBooleanExtra(com.example.voice.VoiceInteractionBridge.EXTRA_WAKE_WORD_TRIGGERED, false))
    assertEquals("check weather", assistIntent.getStringExtra(com.example.voice.VoiceInteractionBridge.EXTRA_WAKE_COMMAND))
    com.example.voice.VoiceInteractionBridge.clearTriggerEvent()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hey jarvis wake word card toggles standby, triggers hands-free activation, and opens assistant setup`() {
    var wakeEnabled by mutableStateOf(false)
    var wakeState by mutableStateOf<com.example.voice.WakeWordState>(com.example.voice.WakeWordState.Disabled)
    var triggerCount by mutableStateOf(0)
    var assistantSetupClicked = false

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        com.example.ui.components.HeyJarvisWakeWordCard(
          wakeWordEnabled = wakeEnabled,
          wakeWordState = wakeState,
          isSystemAssistantActive = false,
          detectionCount = triggerCount,
          lastDetectedPhrase = if (triggerCount > 0) "Hey Jarvis" else null,
          onToggleWakeWord = { enabled ->
            wakeEnabled = enabled
            wakeState = if (enabled) {
              com.example.voice.WakeWordState.StandbyListening(SupportedVoiceLanguage.ENGLISH)
            } else {
              com.example.voice.WakeWordState.Disabled
            }
          },
          onRequestAssistantRole = { assistantSetupClicked = true },
          onTriggerWakeWord = {
            triggerCount++
            wakeState = com.example.voice.WakeWordState.WakeWordDetected("Hey Jarvis", null)
          }
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hey_jarvis_wake_word_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hey_jarvis_wake_word_switch").performClick()
    composeTestRule.waitForIdle()
    assertTrue(wakeEnabled)
    composeTestRule.onNodeWithText("STANDBY • en-US").assertIsDisplayed()

    composeTestRule.onNodeWithTag("trigger_hey_jarvis_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, triggerCount)
    composeTestRule.onNodeWithText("TRIGGERED (HEY JARVIS)").assertIsDisplayed()

    composeTestRule.onNodeWithTag("set_default_assistant_button").performClick()
    assertTrue(assistantSetupClicked)
  }

  @Test
  fun `jarvis haptic manager dispatches subtle physical cues and respects mute toggle`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
      val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
      vm.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
    }
    val shadowVibrator = org.robolectric.Shadows.shadowOf(vibrator)
    shadowVibrator.setHasVibrator(true)
    shadowVibrator.setHasAmplitudeControl(true)

    val hapticManager = com.example.device.JarvisHapticManager(context)
    assertTrue(hapticManager.isEnabled())
    assertTrue(hapticManager.hasHardwareVibrator())

    assertTrue(hapticManager.perform(com.example.device.JarvisHapticCue.VOICE_RECOGNIZED))
    assertEquals(com.example.device.JarvisHapticCue.VOICE_RECOGNIZED, hapticManager.lastCue.value)
    assertEquals(1, hapticManager.totalCuesDispatched.value)
    assertTrue(shadowVibrator.isVibrating)

    assertTrue(hapticManager.perform(com.example.device.JarvisHapticCue.COMMAND_EXECUTED))
    assertTrue(hapticManager.perform(com.example.device.JarvisHapticCue.SYSTEM_INTERACTION))
    assertTrue(hapticManager.perform(com.example.device.JarvisHapticCue.WAKE_WORD_TRIGGERED))
    assertEquals(4, hapticManager.totalCuesDispatched.value)
    assertEquals(com.example.device.JarvisHapticCue.WAKE_WORD_TRIGGERED, hapticManager.lastCue.value)

    // Muting haptics suppresses subsequent physical cues
    hapticManager.setEnabled(false)
    assertEquals(false, hapticManager.perform(com.example.device.JarvisHapticCue.ERROR_FEEDBACK))
    assertEquals(4, hapticManager.totalCuesDispatched.value)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hud settings dialog toggles haptic command cues and persists preference`(): Unit = runBlocking {
    var hapticEnabled by mutableStateOf(true)

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        com.example.ui.components.HudSettingsDialog(
          currentTheme = HudThemeStyle.CYBER_CYAN,
          showEmaOverlay = true,
          isHudVisorActive = false,
          onSelectTheme = {},
          onToggleEmaOverlay = {},
          onToggleHudVisor = {},
          onResetDefaults = {},
          onDismiss = {},
          hapticFeedbackEnabled = hapticEnabled,
          onToggleHapticFeedback = { hapticEnabled = it }
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_toggle_haptic_feedback").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(false, hapticEnabled)

    // Verify DataStore persists hapticFeedbackEnabled = false across restarts and resets to true
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testPrefsFile = java.io.File(context.filesDir, "test_haptic_prefs_${System.nanoTime()}.preferences_pb")
    val job1 = kotlinx.coroutines.SupervisorJob()
    val scope1 = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job1)
    val store1 = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = scope1,
      produceFile = { testPrefsFile }
    )
    val manager1 = HudPreferencesManager(store1)
    assertEquals(true, manager1.preferencesFlow.first().hapticFeedbackEnabled)
    manager1.saveHapticFeedbackEnabled(false)
    job1.cancel()

    val job2 = kotlinx.coroutines.SupervisorJob()
    val scope2 = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job2)
    val store2 = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = scope2,
      produceFile = { testPrefsFile }
    )
    val manager2 = HudPreferencesManager(store2)
    assertEquals(false, manager2.preferencesFlow.first().hapticFeedbackEnabled)
    manager2.resetDefaults()
    assertEquals(true, manager2.preferencesFlow.first().hapticFeedbackEnabled)

    job2.cancel()
    testPrefsFile.delete()
  }

  @Test
  fun `hud theme style resolves classic blue iron man and stealth mode dark gray red palettes cleanly`(): Unit = runBlocking {
    assertEquals(HudThemeStyle.CLASSIC_BLUE, HudThemeStyle.fromKey("CLASSIC_BLUE"))
    assertEquals(HudThemeStyle.CLASSIC_BLUE, HudThemeStyle.fromKey("IRON_MAN"))
    assertEquals(HudThemeStyle.CLASSIC_BLUE, HudThemeStyle.fromKey("Classic Blue"))
    assertEquals(HudThemeStyle.STEALTH_MODE, HudThemeStyle.fromKey("STEALTH_MODE"))
    assertEquals(HudThemeStyle.STEALTH_MODE, HudThemeStyle.fromKey("STEALTH"))
    assertEquals(HudThemeStyle.STEALTH_MODE, HudThemeStyle.fromKey("Stealth Mode"))

    assertTrue(HudThemeStyle.CLASSIC_BLUE.isClassicBlueMode)
    assertEquals(false, HudThemeStyle.CLASSIC_BLUE.isStealthMode)
    assertTrue(HudThemeStyle.STEALTH_MODE.isStealthMode)
    assertEquals(false, HudThemeStyle.STEALTH_MODE.isClassicBlueMode)

    // Verify Stealth Mode uses dark gray surfaces & crimson red accents
    assertEquals(androidx.compose.ui.graphics.Color(0xFF0D0E12), HudThemeStyle.STEALTH_MODE.backgroundTint)
    assertEquals(androidx.compose.ui.graphics.Color(0xFF181A1F), HudThemeStyle.STEALTH_MODE.surfaceTint)
    assertEquals(androidx.compose.ui.graphics.Color(0xFFEF4444), HudThemeStyle.STEALTH_MODE.accentColor)

    // Verify Classic Blue uses Iron Man holographic arc blue accents
    assertEquals(androidx.compose.ui.graphics.Color(0xFF00D8FF), HudThemeStyle.CLASSIC_BLUE.accentColor)
    assertEquals(androidx.compose.ui.graphics.Color(0xFF1D6FFF), HudThemeStyle.CLASSIC_BLUE.secondaryColor)

    // Verify DataStore persists Stealth Mode across restarts
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testPrefsFile = java.io.File(context.filesDir, "test_stealth_theme_${System.nanoTime()}.preferences_pb")
    val job1 = kotlinx.coroutines.SupervisorJob()
    val scope1 = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job1)
    val store1 = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = scope1,
      produceFile = { testPrefsFile }
    )
    val manager1 = HudPreferencesManager(store1)
    manager1.saveThemeStyle(HudThemeStyle.STEALTH_MODE)
    job1.cancel()

    val job2 = kotlinx.coroutines.SupervisorJob()
    val scope2 = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job2)
    val store2 = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = scope2,
      produceFile = { testPrefsFile }
    )
    val manager2 = HudPreferencesManager(store2)
    assertEquals(HudThemeStyle.STEALTH_MODE, manager2.preferencesFlow.first().themeStyle)

    job2.cancel()
    testPrefsFile.delete()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `hud theme mode switcher toggles between classic blue and stealth mode in hud and overlay`() {
    var activeTheme by mutableStateOf(HudThemeStyle.CLASSIC_BLUE)

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme(hudThemeStyle = activeTheme) {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.HudThemeModeSwitcher(
            currentTheme = activeTheme,
            onSelectTheme = { activeTheme = it }
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_theme_switcher").assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_switch_classic_blue").assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_switch_stealth_mode").assertIsDisplayed()
    composeTestRule.onNodeWithText("Classic Blue").assertIsDisplayed()
    composeTestRule.onNodeWithText("Stealth Mode").assertIsDisplayed()

    // Switch to Stealth Mode (dark gray / red)
    composeTestRule.onNodeWithTag("theme_switch_stealth_mode").performClick()
    composeTestRule.waitForIdle()
    assertEquals(HudThemeStyle.STEALTH_MODE, activeTheme)
    composeTestRule.onNodeWithText("STEALTH MODE").assertIsDisplayed()

    // Switch back to Classic Blue (Iron Man style)
    composeTestRule.onNodeWithTag("theme_switch_classic_blue").performClick()
    composeTestRule.waitForIdle()
    assertEquals(HudThemeStyle.CLASSIC_BLUE, activeTheme)
    composeTestRule.onNodeWithText("CLASSIC BLUE").assertIsDisplayed()
  }

  @Test
  fun `daily briefing service parses rss news, merges schedule weather and headlines, and synthesizes gemini morning summary`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sampleRssXml = """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0">
        <channel>
          <title>Top Stories - Google News</title>
          <item>
            <title>India Semiconductor Corridor Expands - Economic Times</title>
            <source>Economic Times</source>
            <pubDate>Mon, 30 Nov 2026 07:00:00 GMT</pubDate>
          </item>
          <item>
            <title>RBI Announces Digital Rupee Milestone - Mint</title>
            <pubDate>Mon, 30 Nov 2026 06:30:00 GMT</pubDate>
          </item>
        </channel>
      </rss>
    """.trimIndent()

    var capturedPrompt = ""
    var shouldFailAi = false

    val service = com.example.service.DailyBriefingService(
      context = context,
      customWeatherProvider = {
        com.example.ui.components.WeatherBriefingSnapshot(
          temperatureC = 29,
          condition = "Clear Sky",
          location = "Dharmanagar, North Tripura",
          humidityPercent = 58,
          windSummary = "10 km/h",
          isOnline = true
        )
      },
      customNewsProvider = { null }, // Exercises parseRssHeadlines separately and fallback below
      customAiJsonProvider = { prompt ->
        capturedPrompt = prompt
        if (shouldFailAi) throw IllegalStateException("Gemini service unreachable")
        """
          {
            "greeting": "Good morning, Subrata Sir.",
            "executiveSummary": "Clear skies at 29°C in Dharmanagar, one strategy meeting ahead, and strong semiconductor momentum in today's headlines.",
            "scheduleSummary": "10:00 AM Architecture Sync • 1 goal remaining • 1 pending reminder.",
            "weatherSummary": "29°C Clear Sky with light 10 km/h breeze.",
            "newsSummary": "Semiconductor expansion and Digital Rupee milestones lead top headlines.",
            "priorityAction": "Finalize slides before Architecture Sync.",
            "headlines": [
              {
                "title": "India Semiconductor Corridor Expands",
                "source": "Economic Times",
                "category": "Tech",
                "summary": "New fabs greenlit across eastern hubs."
              }
            ]
          }
        """.trimIndent()
      }
    )

    // 1. Verify RSS XML parser extracts headline titles & sources cleanly
    val parsedRss = service.parseRssHeadlines(sampleRssXml)
    assertEquals(2, parsedRss.size)
    assertEquals("India Semiconductor Corridor Expands", parsedRss[0].title)
    assertEquals("Economic Times", parsedRss[0].source)
    assertEquals("RBI Announces Digital Rupee Milestone", parsedRss[1].title)
    assertEquals("Mint", parsedRss[1].source)

    // Verify with customNewsProvider supplying parsed headlines
    val serviceWithRss = com.example.service.DailyBriefingService(
      context = context,
      customWeatherProvider = {
        com.example.ui.components.WeatherBriefingSnapshot(
          temperatureC = 29,
          condition = "Clear Sky",
          location = "Dharmanagar, North Tripura",
          humidityPercent = 58,
          windSummary = "10 km/h",
          isOnline = true
        )
      },
      customNewsProvider = { parsedRss },
      customAiJsonProvider = { prompt ->
        capturedPrompt = prompt
        if (shouldFailAi) throw IllegalStateException("Gemini service unreachable")
        """
          {
            "greeting": "Good morning, Subrata Sir.",
            "executiveSummary": "Clear skies at 29°C in Dharmanagar, Architecture Sync ahead, and semiconductor expansion leads top news.",
            "scheduleSummary": "10:00 AM Architecture Sync • 1 goal remaining • 1 pending reminder.",
            "weatherSummary": "29°C Clear Sky with light 10 km/h breeze.",
            "newsSummary": "Semiconductor expansion leads morning headlines.",
            "priorityAction": "Prepare notes for Architecture Sync.",
            "headlines": [
              {
                "title": "India Semiconductor Corridor Expands",
                "source": "Economic Times",
                "category": "Tech",
                "summary": "New eastern tech corridor approved."
              }
            ]
          }
        """.trimIndent()
      }
    )

    val startMillis = System.currentTimeMillis() + 3_600_000L
    val events = listOf(
      com.example.service.CalendarEventSnapshot(
        id = 101L,
        title = "Architecture Sync",
        startMillis = startMillis,
        endMillis = startMillis + 1_800_000L,
        location = "Command Lab"
      )
    )
    val goals = listOf(
      com.example.data.model.FirestoreDailyGoal(id = "g1", title = "Ship Daily Briefing", isCompleted = false, priority = "high")
    )
    val reminders = listOf(
      com.example.data.model.FirestoreReminder(id = "r1", title = "Market Open Check", dueAtMillis = System.currentTimeMillis() + 1_800_000L, isCompleted = false)
    )

    // 2. Verify Success generation & prompt inclusion of schedule, weather, and headlines
    val result = serviceWithRss.generateMorningBriefing(
      language = "en",
      calendarEvents = events,
      goals = goals,
      reminders = reminders,
      refreshFeeds = true
    )
    assertTrue(result is com.example.service.GeminiBriefingUiState.Success)
    val success = result as com.example.service.GeminiBriefingUiState.Success
    assertEquals("Good morning, Subrata Sir.", success.briefing.greeting)
    assertTrue(success.briefing.executiveSummary.contains("29°C"))
    assertEquals("Prepare notes for Architecture Sync.", success.briefing.priorityAction)
    assertEquals(1, success.briefing.headlines.size)
    assertTrue(capturedPrompt.contains("Architecture Sync"))
    assertTrue(capturedPrompt.contains("Ship Daily Briefing"))
    assertTrue(capturedPrompt.contains("Market Open Check"))
    assertTrue(capturedPrompt.contains("29°C"))
    assertTrue(capturedPrompt.contains("India Semiconductor Corridor Expands"))

    // 3. Verify Error state surfaces failures transparently without mock fallback
    shouldFailAi = true
    val errorResult = serviceWithRss.generateMorningBriefing(
      language = "en",
      calendarEvents = events,
      goals = goals,
      reminders = reminders,
      refreshFeeds = false
    )
    assertTrue(errorResult is com.example.service.GeminiBriefingUiState.Error)
    assertTrue((errorResult as com.example.service.GeminiBriefingUiState.Error).message.contains("unreachable"))
  }

  @Test
  fun `jarvis brain routes multilingual daily briefing voice commands`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val deviceManager = VivoDeviceManager(context)
    try {
      val brain = com.example.ai.JarvisBrain(
        deviceManager = deviceManager,
        searchService = com.example.search.WebSearchService()
      )

      val enBriefing = brain.processUserCommand("Give me my morning briefing", "en", emptyList()) {}
      assertTrue(enBriefing is com.example.ai.JarvisAction.DailyBriefingCommand)

      val hiBriefing = brain.processUserCommand("सुबह की ब्रीफिंग सुनाओ", "hi", emptyList()) {}
      assertTrue(hiBriefing is com.example.ai.JarvisAction.DailyBriefingCommand)

      val bnBriefing = brain.processUserCommand("সকালের ব্রিফিং দাও", "bn", emptyList()) {}
      assertTrue(bnBriefing is com.example.ai.JarvisAction.DailyBriefingCommand)
    } finally {
      deviceManager.cleanup()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h1200dp")
  fun `daily briefing card renders news headlines and gemini morning summary loading success and error states`() {
    var aiState by mutableStateOf<com.example.service.GeminiBriefingUiState>(
      com.example.service.GeminiBriefingUiState.Idle
    )
    var generateClicks = 0

    val sampleHeadlines = listOf(
      com.example.service.NewsHeadlineItem(
        title = "Quantum Grid Breakthrough Announced",
        source = "Tech Wire",
        category = "Science",
        summary = "Efficiency jumps 30%"
      ),
      com.example.service.NewsHeadlineItem(
        title = "Clean Energy Investment Hits Record",
        source = "Global Markets"
      )
    )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        androidx.compose.foundation.layout.Column(
          modifier = androidx.compose.ui.Modifier.verticalScroll(
            androidx.compose.foundation.rememberScrollState()
          )
        ) {
          com.example.ui.components.DailyBriefingCard(
            weather = com.example.ui.components.WeatherBriefingSnapshot(
              temperatureC = 27,
              condition = "Clear Sky",
              location = "Dharmanagar",
              isOnline = true
            ),
            goals = emptyList(),
            reminders = emptyList(),
            stockAlerts = emptyList(),
            activeHudAlerts = emptyList(),
            calendarEventCount = 3,
            newsHeadlines = sampleHeadlines,
            aiBriefingState = aiState,
            onGenerateAiBriefing = {
              generateClicks++
              aiState = com.example.service.GeminiBriefingUiState.Loading
            }
          )
        }
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("briefing_news_section").assertIsDisplayed()
    composeTestRule.onNodeWithText("Quantum Grid Breakthrough Announced").assertIsDisplayed()
    composeTestRule.onNodeWithTag("daily_briefing_ai_panel").assertIsDisplayed()

    // 1. Tap GENERATE -> Loading state
    composeTestRule.onNodeWithTag("daily_briefing_generate_ai_button").performScrollTo().performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(1, generateClicks)
    composeTestRule.onNodeWithTag("daily_briefing_ai_loading").assertIsDisplayed()

    // 2. Success state displays synthesized summary and priority action
    aiState = com.example.service.GeminiBriefingUiState.Success(
      com.example.service.GeminiMorningBriefing(
        greeting = "Good morning, Subrata Sir.",
        executiveSummary = "You have 3 calendar events with clear 27°C skies and quantum tech leading today's headlines.",
        scheduleSummary = "3 calendar events synced.",
        weatherSummary = "27°C Clear Sky.",
        newsSummary = "Quantum tech breakthrough leads news.",
        priorityAction = "Review morning strategy deck.",
        headlines = sampleHeadlines
      )
    )
    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("daily_briefing_ai_summary_panel").assertIsDisplayed()
    composeTestRule.onNodeWithText("Good morning, Subrata Sir.").assertIsDisplayed()
    composeTestRule.onNodeWithText("PRIORITY: Review morning strategy deck.").assertIsDisplayed()

    // 3. Error state displays transparent Gemini failure banner
    aiState = com.example.service.GeminiBriefingUiState.Error("Gemini API connection failed")
    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("daily_briefing_ai_error").assertIsDisplayed()
    composeTestRule.onNodeWithText("Gemini API connection failed").assertIsDisplayed()
  }

  @Test
  fun `vivo device manager and system intent handler dispatch set timer and open maps intents`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val capturedIntents = mutableListOf<android.content.Intent>()
    val deviceManager = VivoDeviceManager(
      context = context,
      intentLauncher = { intent ->
        capturedIntents.add(intent)
        true
      }
    )
    try {
      // 1. Set Timer Intent (10 minutes = 600 seconds)
      val timerMsg = deviceManager.setTimerIntent(minutes = 10, label = "JARVIS 10m Timer")
      assertTrue(timerMsg.contains("10 min"))
      val timerIntent = capturedIntents.last()
      assertEquals(android.provider.AlarmClock.ACTION_SET_TIMER, timerIntent.action)
      assertEquals(600, timerIntent.getIntExtra(android.provider.AlarmClock.EXTRA_LENGTH, -1))
      assertEquals("JARVIS 10m Timer", timerIntent.getStringExtra(android.provider.AlarmClock.EXTRA_MESSAGE))

      // 2. Open Maps Intent
      val mapsMsg = deviceManager.openApp(com.example.device.KnownApp.MAPS)
      assertTrue(mapsMsg.contains("Maps", ignoreCase = true))
      assertEquals(2, capturedIntents.size)
    } finally {
      deviceManager.cleanup()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h1200dp")
  fun `hud quick actions grid renders one tap flashlight maps timer buttons and toggles reactive states`() {
    var torchOn by mutableStateOf(false)
    var saverOn by mutableStateOf(false)
    var feedback by mutableStateOf<String?>(null)
    var mapsClicked = 0
    val timerRequests = mutableListOf<Int>()
    var wifiClicked = 0
    var alarmClicked = 0
    var calendarClicked = 0
    var briefingClicked = 0

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme(hudThemeStyle = HudThemeStyle.CLASSIC_BLUE) {
        com.example.ui.components.HudQuickActionsGrid(
          isFlashlightOn = torchOn,
          isBatterySaverActive = saverOn,
          lastActionFeedback = feedback,
          onToggleFlashlight = {
            torchOn = !torchOn
            feedback = if (torchOn) "Flash Active" else "Flash Standby"
          },
          onOpenMaps = {
            mapsClicked++
            feedback = "Maps Launched"
          },
          onSetTimer = { mins ->
            timerRequests.add(mins)
            feedback = "Timer Started"
          },
          onWifiClick = {
            wifiClicked++
            feedback = "Wi-Fi Panel"
          },
          onAlarmClick = {
            alarmClicked++
            feedback = "Alarm Setter"
          },
          onCalendarClick = {
            calendarClicked++
            feedback = "Calendar Open"
          },
          onBatterySaverClick = {
            saverOn = !saverOn
            feedback = if (saverOn) "Eco Active" else "Eco Standby"
          },
          onSpeakBriefing = {
            briefingClicked++
            feedback = "Briefing TTS"
          }
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150)
    composeTestRule.onNodeWithTag("hud_quick_actions_grid").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_flashlight").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_maps").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_timer").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_wifi").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_alarm").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_calendar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_battery_saver").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_action_briefing").assertIsDisplayed()

    // Toggle Flashlight ON
    composeTestRule.onNodeWithTag("quick_action_flashlight").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertTrue(torchOn)
    composeTestRule.onNodeWithText("Torch ON", substring = false).assertIsDisplayed()

    // Open Maps
    composeTestRule.onNodeWithTag("quick_action_maps").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(1, mapsClicked)

    // Set default 5m Timer + switch preset chip to 15m
    composeTestRule.onNodeWithTag("quick_action_timer").performClick()
    composeTestRule.onNodeWithTag("quick_timer_chip_15").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)
    assertEquals(listOf(5, 15), timerRequests)
    composeTestRule.onNodeWithText("15M").assertIsDisplayed()

    // Trigger remaining quick controls
    composeTestRule.onNodeWithTag("quick_action_wifi").performClick()
    composeTestRule.onNodeWithTag("quick_action_alarm").performClick()
    composeTestRule.onNodeWithTag("quick_action_calendar").performClick()
    composeTestRule.onNodeWithTag("quick_action_battery_saver").performClick()
    composeTestRule.onNodeWithTag("quick_action_briefing").performClick()
    composeTestRule.mainClock.advanceTimeBy(150)

    assertEquals(1, wifiClicked)
    assertEquals(1, alarmClicked)
    assertEquals(1, calendarClicked)
    assertTrue(saverOn)
    assertEquals(1, briefingClicked)
    composeTestRule.onNodeWithText("Saver ON").assertIsDisplayed()
  }

  @Test
  fun `low battery below 20 percent dispatches system push notification via BatteryManager monitoring`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val app = org.robolectric.Shadows.shadowOf(context as android.app.Application)
    app.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

    val bm = context.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager
    val shadowBm = org.robolectric.Shadows.shadowOf(bm)
    shadowBm.setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY, 55)
    shadowBm.setIntProperty(
      android.os.BatteryManager.BATTERY_PROPERTY_STATUS,
      android.os.BatteryManager.BATTERY_STATUS_DISCHARGING
    )

    val dispatcher = com.example.service.AndroidLowBatteryNotificationDispatcher(context)
    val monitor = com.example.service.SystemStatusMonitorService(
      context = context,
      initialThreshold = 20,
      notificationDispatcher = dispatcher
    )

    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    try {
      // 1. Exact 20% is NOT below 20% -> must not trigger low-battery notification
      shadowBm.setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY, 20)
      monitor.refreshBatteryFromBatteryManager()
      assertEquals(false, monitor.systemStatus.value.isLowBattery)
      assertEquals(null, monitor.activeLowBatteryWarning.value)

      // 2. Drops to 19% (below 20%) while discharging -> dispatches OS push notification
      shadowBm.setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY, 19)
      val pct = monitor.refreshBatteryFromBatteryManager()
      assertEquals(19, pct)
      assertTrue(monitor.systemStatus.value.isLowBattery)
      val event = monitor.activeLowBatteryWarning.value
      assertNotNull(event)
      assertTrue(event!!.pushNotificationSent)
      assertNotNull(monitor.lastNotificationSentAt.value)

      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        val channel = notificationManager.getNotificationChannel(
          com.example.service.AndroidLowBatteryNotificationDispatcher.CHANNEL_ID
        )
        assertNotNull("Low battery alert notification channel should exist", channel)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, channel.importance)
      }

      val notifications = org.robolectric.Shadows.shadowOf(notificationManager).allNotifications
      assertTrue("Low battery notification should be posted", notifications.isNotEmpty())
      val latestExtras = notifications.last().extras
      val title = latestExtras.getString(android.app.Notification.EXTRA_TITLE).orEmpty()
      assertTrue("Title should include 19%", title.contains("19%"))

      val countAfter19 = notifications.size

      // 3. Further drop to 12% in same cycle does not spam duplicate notifications
      monitor.updateBatterySnapshot(percentage = 12, isCharging = false)
      assertEquals(countAfter19, org.robolectric.Shadows.shadowOf(notificationManager).allNotifications.size)

      // 4. Plugging in charger clears warning & resets cycle; next drop below 20% notifies again
      monitor.updateBatterySnapshot(percentage = 12, isCharging = true, chargingSource = "AC")
      assertEquals(false, monitor.systemStatus.value.isLowBattery)
      assertEquals(null, monitor.activeLowBatteryWarning.value)

      // 5. Revoking POST_NOTIFICATIONS fails safely with pushNotificationSent = false
      app.denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
      monitor.updateBatterySnapshot(percentage = 18, isCharging = false)
      val unpermittedEvent = monitor.activeLowBatteryWarning.value
      assertNotNull(unpermittedEvent)
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        assertEquals(false, unpermittedEvent!!.pushNotificationSent)
      }

      // 6. Granting permission + toggling monitor notifications ON dispatches pending alert
      app.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
      monitor.setLowBatteryNotificationsEnabled(false)
      monitor.updateBatterySnapshot(percentage = 25, isCharging = false)
      monitor.updateBatterySnapshot(percentage = 17, isCharging = false)
      assertEquals(false, monitor.activeLowBatteryWarning.value?.pushNotificationSent)

      monitor.setLowBatteryNotificationsEnabled(true)
      assertTrue(monitor.activeLowBatteryWarning.value?.pushNotificationSent == true)
    } finally {
      monitor.cleanup()
    }
  }

  @Test
  @Config(qualifiers = "w411dp-h1200dp")
  fun `low battery alert preference and banner notification permission state work properly`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefsManager = com.example.data.local.HudPreferencesManager(context)
    prefsManager.saveLowBatteryNotificationEnabled(false)
    assertEquals(false, prefsManager.preferencesFlow.first().lowBatteryNotificationEnabled)
    prefsManager.resetDefaults()
    assertEquals(true, prefsManager.preferencesFlow.first().lowBatteryNotificationEnabled)

    var notificationToggleCalls = mutableListOf<Boolean>()
    var requestedNotifPermission = false
    val sentWarning = com.example.service.LowBatteryWarningEvent(
      batteryPercentage = 16,
      threshold = 20,
      message = "Low battery warning, Sir: Power reserves are at 16%.",
      triggeredAt = System.currentTimeMillis(),
      pushNotificationSent = true
    )
    val unpermittedWarning = sentWarning.copy(pushNotificationSent = false)

    var showSettingsDialog by mutableStateOf(false)
    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        if (!showSettingsDialog) {
          androidx.compose.foundation.layout.Column {
            com.example.ui.components.LowBatteryWarningBanner(
              warning = sentWarning,
              isPowerSaveActive = false,
              onTogglePowerSave = {},
              onDismiss = {},
              hasNotificationPermission = true
            )
            com.example.ui.components.LowBatteryWarningBanner(
              warning = unpermittedWarning,
              isPowerSaveActive = false,
              onTogglePowerSave = {},
              onDismiss = {},
              hasNotificationPermission = false,
              onRequestNotificationPermission = { requestedNotifPermission = true }
            )
          }
        } else {
          com.example.ui.components.HudSettingsDialog(
            currentTheme = com.example.data.local.HudThemeStyle.CLASSIC_BLUE,
            showEmaOverlay = true,
            isHudVisorActive = false,
            onSelectTheme = {},
            onToggleEmaOverlay = {},
            onToggleHudVisor = {},
            onResetDefaults = {},
            onDismiss = {},
            lowBatteryNotificationEnabled = true,
            onToggleLowBatteryNotification = { notificationToggleCalls.add(it) }
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("PUSH ALERT SENT").assertIsDisplayed()
    composeTestRule.onNodeWithText("NOTIFICATION PERMISSION NEEDED").assertIsDisplayed()
    composeTestRule.onNodeWithTag("enable_battery_notifications_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(requestedNotifPermission)

    showSettingsDialog = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_toggle_low_battery_alert")
      .performScrollTo()
      .assertIsDisplayed()
      .performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf(false), notificationToggleCalls)
  }

  private class InMemoryFakeSmartHomeTransport : com.example.smarthome.SmartHomeTransport {
    private val _connectionStatus = MutableStateFlow<com.example.data.model.BrokerConnectionStatus>(
      com.example.data.model.BrokerConnectionStatus.Disconnected
    )
    override val connectionStatus: StateFlow<com.example.data.model.BrokerConnectionStatus> = _connectionStatus

    private val _incomingMessages = kotlinx.coroutines.flow.MutableSharedFlow<com.example.data.model.SmartHomeTelemetryMessage>(
      extraBufferCapacity = 32
    )
    override val incomingMessages: kotlinx.coroutines.flow.Flow<com.example.data.model.SmartHomeTelemetryMessage> =
      _incomingMessages

    val subscribedTopics = mutableListOf<String>()
    val publishedMessages = mutableListOf<com.example.data.model.SmartHomeTelemetryMessage>()

    override suspend fun connect(config: com.example.data.model.MqttBrokerConfig): Result<Unit> {
      _connectionStatus.value = com.example.data.model.BrokerConnectionStatus.Connected
      return Result.success(Unit)
    }

    override suspend fun disconnect() {
      _connectionStatus.value = com.example.data.model.BrokerConnectionStatus.Disconnected
    }

    override suspend fun subscribe(topicFilter: String): Result<Unit> {
      subscribedTopics.add(topicFilter)
      return Result.success(Unit)
    }

    override suspend fun publish(
      topic: String,
      payload: String,
      qos: Int,
      retained: Boolean
    ): Result<Unit> {
      publishedMessages.add(com.example.data.model.SmartHomeTelemetryMessage(topic, payload))
      return Result.success(Unit)
    }

    suspend fun emitTelemetry(topic: String, payload: String) {
      _incomingMessages.emit(com.example.data.model.SmartHomeTelemetryMessage(topic, payload))
    }

    override fun cleanup() {
      _connectionStatus.value = com.example.data.model.BrokerConnectionStatus.Disconnected
    }
  }

  @Test
  fun `smart home manager handles MQTT light thermostat lock safety gate and telemetry sync`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      JarvisRoomDatabase::class.java
    ).allowMainThreadQueries().build()
    val dataStore = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
      scope = CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob())
    ) {
      java.io.File(context.cacheDir, "test_mqtt_prefs_${System.nanoTime()}.preferences_pb")
    }
    val brokerPrefs = com.example.data.local.MqttBrokerPreferencesManager(dataStore)
    val repo = com.example.data.repository.SmartHomeRepository(
      smartDeviceDao = db.smartDeviceDao(),
      db = null,
      auth = null
    )
    val fakeTransport = InMemoryFakeSmartHomeTransport()
    val managerScope = CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined + kotlinx.coroutines.SupervisorJob())
    val manager = com.example.smarthome.SmartHomeManager(
      repository = repo,
      brokerPrefs = brokerPrefs,
      transport = fakeTransport,
      scope = managerScope
    )

    try {
      val light = manager.saveDevice(
        com.example.data.model.FirestoreSmartDevice(
          id = "light_living",
          name = "Living Room Light",
          room = "Living Room",
          deviceType = com.example.data.model.SmartDeviceType.LIGHT.name,
          protocol = com.example.data.model.SmartHomeProtocol.MQTT.name,
          commandTopic = "home/living/light/set",
          stateTopic = "home/living/light/state",
          payloadFormat = com.example.data.model.MqttPayloadFormat.JSON.name,
          powerOn = false,
          brightnessPercent = 100
        )
      ).getOrThrow()

      val thermostat = manager.saveDevice(
        com.example.data.model.FirestoreSmartDevice(
          id = "thermo_bed",
          name = "Bedroom Thermostat",
          room = "Bedroom",
          deviceType = com.example.data.model.SmartDeviceType.THERMOSTAT.name,
          protocol = com.example.data.model.SmartHomeProtocol.MQTT.name,
          commandTopic = "home/bedroom/thermostat/set",
          stateTopic = "home/bedroom/thermostat/state",
          payloadFormat = com.example.data.model.MqttPayloadFormat.JSON.name,
          targetTempC = 24.0,
          currentTempC = 26.5,
          thermostatMode = com.example.data.model.ThermostatMode.AUTO.name
        )
      ).getOrThrow()

      val lock = manager.saveDevice(
        com.example.data.model.FirestoreSmartDevice(
          id = "lock_front",
          name = "Front Door Lock",
          room = "Entry",
          deviceType = com.example.data.model.SmartDeviceType.SMART_LOCK.name,
          protocol = com.example.data.model.SmartHomeProtocol.MQTT.name,
          commandTopic = "home/entry/lock/set",
          stateTopic = "home/entry/lock/state",
          payloadFormat = com.example.data.model.MqttPayloadFormat.JSON.name,
          locked = true
        )
      ).getOrThrow()

      manager.saveBrokerConfig(
        com.example.data.model.MqttBrokerConfig(
          host = "192.168.1.50",
          port = 1883,
          username = "jarvis",
          password = "secret"
        ),
        connectNow = true
      ).getOrThrow()

      assertTrue(manager.connectionStatus.value.isConnected)
      assertTrue(fakeTransport.subscribedTopics.contains("home/living/light/state"))
      assertTrue(fakeTransport.subscribedTopics.contains("home/entry/lock/state"))

      // Light control + brightness
      val lightRes = manager.setLightBrightness(light, 45, "en") as com.example.smarthome.SmartHomeActionResult.Executed
      assertTrue(lightRes.publishedOverMqtt)
      assertEquals(45, lightRes.device.brightnessPercent)
      assertTrue(fakeTransport.publishedMessages.any {
        it.topic == "home/living/light/set" && it.payload.contains("\"brightness_pct\":45")
      })

      // Thermostat setpoint
      val thermoRes = manager.setThermostatTemperature(thermostat, 21.5, "en") as com.example.smarthome.SmartHomeActionResult.Executed
      assertTrue(thermoRes.publishedOverMqtt)
      assertEquals(21.5, thermoRes.device.targetTempC, 0.01)

      // Smart Lock: Unlock requires confirmation gate first (no immediate MQTT unlock publish)
      val unlockAttempt = manager.requestLockStateChange(lock, targetLocked = false, fromVoice = true, lang = "en")
      assertTrue(unlockAttempt is com.example.smarthome.SmartHomeActionResult.RequiresUnlockConfirmation)
      assertNotNull(manager.pendingUnlockConfirmation.value)
      assertTrue(fakeTransport.publishedMessages.none { it.topic == "home/entry/lock/set" && it.payload.contains("UNLOCK") })

      // Confirm pending unlock -> publishes UNLOCK & updates state
      val confirmed = manager.confirmPendingUnlock() as com.example.smarthome.SmartHomeActionResult.Executed
      assertFalse(confirmed.device.locked)
      assertNull(manager.pendingUnlockConfirmation.value)
      assertTrue(fakeTransport.publishedMessages.any {
        it.topic == "home/entry/lock/set" && it.payload.contains("\"state\":\"UNLOCK\"")
      })

      // Lock executes immediately without confirmation
      val lockImmediate = manager.requestLockStateChange(confirmed.device, targetLocked = true, fromVoice = true, lang = "en")
      assertTrue(lockImmediate is com.example.smarthome.SmartHomeActionResult.Executed)
      assertTrue((lockImmediate as com.example.smarthome.SmartHomeActionResult.Executed).device.locked)

      // Inbound MQTT telemetry updates Room state
      fakeTransport.emitTelemetry("home/bedroom/thermostat/state", "{\"current_temp\":22.0,\"hvac_mode\":\"COOL\"}")
      kotlinx.coroutines.delay(50)
      val syncedThermo = repo.getAllDevicesSnapshot().first { it.id == "thermo_bed" }
      assertEquals(22.0, syncedThermo.currentTempC, 0.01)
      assertEquals("COOL", syncedThermo.thermostatMode)
    } finally {
      manager.cleanup()
      db.close()
    }
  }

  @Test
  fun `jarvis brain parses multilingual smart home commands in English Hindi and Bengali`() {
    // Light ON/OFF & Brightness
    val dimLight = com.example.ai.JarvisBrain.parseSmartHomeCommand("Dim living room light to 35%", "en")
    assertNotNull(dimLight)
    assertEquals(com.example.data.model.SmartDeviceType.LIGHT, dimLight!!.intent.deviceTypeHint)
    assertEquals(com.example.smarthome.SmartHomeVoiceOperation.SET_BRIGHTNESS, dimLight.intent.operation)
    assertEquals(35, dimLight.intent.brightnessPercent)

    val hiLightOn = com.example.ai.JarvisBrain.parseSmartHomeCommand("बेडरूम की लाइट चालू करो", "hi")
    assertNotNull(hiLightOn)
    assertEquals(com.example.data.model.SmartDeviceType.LIGHT, hiLightOn!!.intent.deviceTypeHint)
    assertEquals(com.example.smarthome.SmartHomeVoiceOperation.TURN_ON, hiLightOn.intent.operation)

    val bnLightOff = com.example.ai.JarvisBrain.parseSmartHomeCommand("লিভিং রুমের লাইট বন্ধ করো", "bn")
    assertNotNull(bnLightOff)
    assertEquals(com.example.data.model.SmartDeviceType.LIGHT, bnLightOff!!.intent.deviceTypeHint)
    assertEquals(com.example.smarthome.SmartHomeVoiceOperation.TURN_OFF, bnLightOff.intent.operation)

    // Thermostat with Indic digits
    val bnTemp = com.example.ai.JarvisBrain.parseSmartHomeCommand("তাপমাত্রা ২২ ডিগ্রি করো", "bn")
    assertNotNull(bnTemp)
    assertEquals(com.example.data.model.SmartDeviceType.THERMOSTAT, bnTemp!!.intent.deviceTypeHint)
    assertEquals(com.example.smarthome.SmartHomeVoiceOperation.SET_TEMPERATURE, bnTemp.intent.operation)
    assertEquals(22.0, bnTemp.intent.targetTempC ?: 0.0, 0.01)

    // Smart Lock: lock & unlock
    val enUnlock = com.example.ai.JarvisBrain.parseSmartHomeCommand("Unlock front door", "en")
    assertNotNull(enUnlock)
    assertEquals(com.example.data.model.SmartDeviceType.SMART_LOCK, enUnlock!!.intent.deviceTypeHint)
    assertEquals(com.example.smarthome.SmartHomeVoiceOperation.UNLOCK, enUnlock.intent.operation)

    val hiLock = com.example.ai.JarvisBrain.parseSmartHomeCommand("दरवाजा लॉक करो", "hi")
    assertNotNull(hiLock)
    assertEquals(com.example.data.model.SmartDeviceType.SMART_LOCK, hiLock!!.intent.deviceTypeHint)
    assertEquals(com.example.smarthome.SmartHomeVoiceOperation.LOCK, hiLock.intent.operation)

    // Must not intercept phone flashlight
    assertNull(com.example.ai.JarvisBrain.parseSmartHomeCommand("Turn on flashlight", "en"))
  }

  @Test
  @Config(qualifiers = "w411dp-h1200dp")
  fun `smart home control panel dialogs and unlock confirmation render and dispatch actions`() {
    val light = com.example.data.model.FirestoreSmartDevice(
      id = "dev_light",
      name = "Desk Lamp",
      room = "Study",
      deviceType = "LIGHT",
      protocol = "MQTT",
      commandTopic = "home/study/lamp/set",
      stateTopic = "home/study/lamp/state",
      powerOn = false,
      brightnessPercent = 80
    )
    val lock = com.example.data.model.FirestoreSmartDevice(
      id = "dev_lock",
      name = "Main Door Lock",
      room = "Entry",
      deviceType = "SMART_LOCK",
      protocol = "MQTT",
      commandTopic = "home/entry/lock/set",
      locked = true
    )

    var toggledLight: Boolean? = null
    var lockRequestedTarget: Boolean? = null
    var unlockConfirmed = false
    var savedDevice: com.example.data.model.FirestoreSmartDevice? = null
    var savedBroker: com.example.data.model.MqttBrokerConfig? = null
    var showBrokerDialog by mutableStateOf(false)
    var showAddDialog by mutableStateOf(false)
    var pendingUnlock by mutableStateOf<com.example.data.model.PendingSmartLockUnlock?>(null)

    composeTestRule.setContent {
      com.example.ui.theme.JarvisTheme {
        androidx.compose.foundation.layout.Column(
          modifier = Modifier.verticalScroll(rememberScrollState())
        ) {
          com.example.ui.components.SmartHomeControlPanel(
            devices = listOf(light, lock),
            brokerConfig = com.example.data.model.MqttBrokerConfig(host = "broker.local", port = 1883),
            connectionStatus = com.example.data.model.BrokerConnectionStatus.Connected,
            smartHomeNotice = "MQTT broker linked",
            onConnectBroker = {},
            onDisconnectBroker = {},
            onOpenBrokerConfig = { showBrokerDialog = true },
            onOpenAddDevice = { showAddDialog = true },
            onToggleLight = { _, on -> toggledLight = on },
            onChangeLightBrightness = { _, _ -> },
            onChangeThermostatTemp = { _, _ -> },
            onChangeThermostatMode = { _, _ -> },
            onRequestLockToggle = { d, locked ->
              lockRequestedTarget = locked
              if (!locked) {
                pendingUnlock = com.example.data.model.PendingSmartLockUnlock(
                  deviceId = d.id,
                  deviceName = d.name,
                  room = d.room,
                  requestedViaVoice = false
                )
              }
            },
            onDeleteDevice = {}
          )
        }

        if (showBrokerDialog) {
          com.example.ui.components.MqttBrokerConfigDialog(
            initialConfig = com.example.data.model.MqttBrokerConfig(),
            onSaveAndConnect = { cfg, _ -> savedBroker = cfg },
            onDismiss = { showBrokerDialog = false }
          )
        }

        if (showAddDialog) {
          com.example.ui.components.AddSmartDeviceDialog(
            baseTopicPrefix = "home",
            onSaveDevice = { d -> savedDevice = d },
            onDismiss = { showAddDialog = false }
          )
        }

        pendingUnlock?.let { p ->
          com.example.ui.components.SmartLockUnlockConfirmDialog(
            pending = p,
            requireBiometricsNotice = false,
            onConfirm = { unlockConfirmed = true },
            onDismiss = { pendingUnlock = null }
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("smart_home_broker_status_badge").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("smart_light_switch_dev_light").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(true, toggledLight)

    // Unlock button triggers safety confirmation dialog
    composeTestRule.onNodeWithTag("smart_lock_toggle_dev_lock").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(false, lockRequestedTarget)
    composeTestRule.onNodeWithTag("smart_lock_confirm_unlock_btn").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertTrue(unlockConfirmed)
    pendingUnlock = null
    composeTestRule.waitForIdle()

    // Open Add Device dialog and save a new thermostat
    composeTestRule.onNodeWithTag("smart_home_add_device_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("add_device_name_input").performScrollTo().performTextInput("Hall AC")
    composeTestRule.onNodeWithTag("add_device_type_thermostat").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("add_device_save_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("Hall AC", savedDevice?.name)
    assertEquals("THERMOSTAT", savedDevice?.deviceType)

    // Open Broker Config dialog and save host
    composeTestRule.onNodeWithTag("smart_home_broker_config_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mqtt_broker_host_input").performScrollTo().performTextInput("192.168.1.99")
    composeTestRule.onNodeWithTag("mqtt_broker_save_connect_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("192.168.1.99", savedBroker?.host)
  }
}
