package com.binance.spot.testnet.trader.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.binance.spot.testnet.trader.TradingRepository
import com.binance.spot.testnet.trader.ui.ScanScreen
import com.binance.spot.testnet.trader.ui.TradeScreen
import com.binance.spot.testnet.trader.ui.JournalScreen
import com.binance.spot.testnet.trader.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private lateinit var tradingRepo: TradingRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize TradingRepository with application context
        tradingRepo = TradingRepository(this)
        // Start foreground service for continuous scanning
        val serviceIntent = Intent(this, com.binance.spot.testnet.trader.service.TradingForegroundService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(this, serviceIntent)
        } else {
            startService(serviceIntent)
        }
        setContent { MainApp() }
    }

    @Composable
    fun MainApp() {
        val tabs = listOf("Scan", "Trade", "Journal", "Settings")
        var selectedTab by remember { mutableStateOf(tabs[0]) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Binance Spot Scanner") },
                    actions = {
                        IconButton(onClick = { /* Open Settings */ }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                )
            },
            content = { padding ->
                TabRow(
                    selectedTabIndex = tabs.indexOf(selectedTab),
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = (selectedTab == tab),
                            onClick = { selectedTab = tab },
                            text = { Text(tab) }
                        )
                    }
                }

                Box(modifier = Modifier.padding(padding)) {
                    when (selectedTab) {
                        "Scan" -> ScanScreen(tradingRepo)
                        "Trade" -> TradeScreen(tradingRepo)
                        "Journal" -> JournalScreen(tradingRepo)
                        "Settings" -> SettingsScreen(tradingRepo)
                    }
                }
            }
        )
    }
}

@Composable
fun ScanScreen(tradingRepo: TradingRepository) {
    val results = tradingRepo.getResults()
    val symbols = results.keys.toList()

    LazyColumn {
        items(symbols) { symbol ->
            val result = results[symbol] ?: continue
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .height(60.dp),
                contentAlignment = androidx.compose.ui.Alignment.CenterHorizontally
            ) {
                val color = result.state.stateColor()
                Box(
                    modifier = Modifier
                        .background(color)
                        .padding(16.dp)
                        .height(48.dp)
                        .clickable {
                            // Optional: open detailed view
                        }
                ) {
                    Text(
                        text = "${symbol} - ${result.state.name} - ${"%.2f".format(result.gapPercent)}% gap",
                        color = androidx.compose.ui.text.style.TextStyle(color = androidx.compose.ui.graphics.Color.White)
                    )
                }
            }
        }
    }
}

@Composable
fun TradeScreen(tradingRepo: TradingRepository) {
    val positions = tradingRepo.positionsList()
    val context = androidx.compose.runtime.LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trade") },
                actions = {
                    IconButton(onClick = { /* Open position dialog */ }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Position")
                    }
                }
            )
        },
        content = { padding ->
            Column(modifier = Modifier.padding(padding)) {
                positions.forEach { position ->
                    PositionItem(position)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { /* Open new trade dialog */ }) {
                    Text("Open New Trade")
                }
            }
        }
    )
}

@Composable
fun PositionItem(position: com.binance.spot.testnet.trader.domain.model.OpenPosition) {
    // Display position details with action buttons
}

@Composable
fun JournalScreen(tradingRepo: TradingRepository) {
    val journal = tradingRepo.journalList()
    LazyColumn {
        items(journal) { entry ->
            JournalItem(entry)
        }
    }
}

@Composable
fun JournalItem(entry: com.binance.spot.testnet.trader.domain.model.JournalEntry) {
    // Display journal entry details
}

@Composable
fun SettingsScreen(tradingRepo: TradingRepository) {
    val settings = tradingRepo.settings()
    var newCalmGap by remember { mutableStateOf(settings.calmGapThresholdPercent) }
    var newBreakoutGap by remember { mutableStateOf(settings.breakoutGapThresholdPercent) }
    var newExitGap by remember { mutableStateOf(settings.exitGapThresholdPercent) }

    Column(modifier = Modifier.padding(16.dp)) {
        Text("Scan Settings", style = androidx.compose.material3.MaterialTheme.typography.h5)
        Spacer(modifier = Modifier.height(8.dp))

        TextField(
            value = newCalmGap.toString(),
            onValueChange = { newCalmGap = it.toDouble() },
            label = { Text("Calm Gap Threshold (%)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))

        TextField(
            value = newBreakoutGap.toString(),
            onValueChange = { newBreakoutGap = it.toDouble() },
            label = { Text("Breakout Gap Threshold (%)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))

        TextField(
            value = newExitGap.toString(),
            onValueChange = { newExitGap = it.toDouble() },
            label = { Text("Exit Gap Threshold (%)") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = {
            val newSettings = settings.copy(
                calmGapThresholdPercent = newCalmGap,
                breakoutGapThresholdPercent = newBreakoutGap,
                exitGapThresholdPercent = newExitGap
            )
            tradingRepo.saveSettings(newSettings)
        }) {
            Text("Save Settings")
        }
    }
}