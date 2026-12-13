package com.binance.spot.testnet.trader.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.binance.spot.testnet.trader.TraderApplication
import com.binance.spot.testnet.trader.data.repository.ScanRepository
import com.binance.spot.testnet.trader.data.repository.TradingRepository
import com.binance.spot.testnet.trader.domain.model.JournalEntry
import com.binance.spot.testnet.trader.domain.model.OpenPosition
import com.binance.spot.testnet.trader.domain.model.ScanState
import com.binance.spot.testnet.trader.domain.model.TokenScanResult
import com.binance.spot.testnet.trader.service.TradingForegroundService

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    private lateinit var tradingRepo: TradingRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tradingRepo = TradingRepository(this)
        val serviceIntent = Intent(this, TradingForegroundService::class.java)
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
                        IconButton(onClick = { }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings"
                            )
                        }
                    }
                )
            },
            content = { padding ->
                TabRow(
                    selectedTabIndex = tabs.indexOf(selectedTab),
                    containerColor = Color(0xFF0B0E11)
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

    @Composable
    fun ScanScreen(tradingRepo: TradingRepository) {
        val results = tradingRepo.getResults()
        val symbols = results.keys.filter { results[it] != null }.toList()

        LazyColumn {
            items(symbols) { symbol ->
                val result = results[symbol]!!
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        .height(60.dp)
                ) {
                    val color = tradingRepo.stateColor(result.state)
                    Box(
                        modifier = Modifier
                            .background(color)
                            .padding(16.dp)
                            .height(48.dp)
                            .clickable { /* Optional: open detailed view */ }
                    ) {
                        Text(
                            text = "${symbol} - ${result.state.name} - ${"%.2f".format(result.gapPercent)}% gap",
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun TradeScreen(tradingRepo: TradingRepository) {
        val positions = tradingRepo.positionsList()

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Trade") },
                    actions = {
                        IconButton(onClick = { }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Position"
                            )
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
    fun PositionItem(position: OpenPosition) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .background(Color(0xFF1A1D23))
                .padding(12.dp)
        ) {
            Column {
                Text(
                    text = position.symbol,
                    style = TextStyle(fontWeight = FontWeight.Bold)
                )
                Text(text = "Entry: ${"%.4f".format(position.entryPrice)}")
                Text(text = "Qty: ${"%.4f".format(position.quantity)}")
                Text(text = "Opened: ${position.entryTime}")
            }
        }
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
    fun JournalItem(entry: JournalEntry) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .background(Color(0xFF1A1D23))
                .padding(12.dp)
        ) {
            Column {
                Text(
                    text = "${entry.symbol} - ${entry.action}",
                    style = TextStyle(fontWeight = FontWeight.Bold)
                )
                Text(text = "Price: ${"%.4f".format(entry.price)}")
                Text(text = "PnL: ${"%.2f".format(entry.pnlPercent)}%")
                Text(text = entry.message)
            }
        }
    }

    @Composable
    fun SettingsScreen(tradingRepo: TradingRepository) {
        val settings = tradingRepo.settings()
        var newCalmGap by remember { mutableStateOf(settings.calmGapThresholdPercent) }
        var newBreakoutGap by remember { mutableStateOf(settings.breakoutGapThresholdPercent) }
        var newExitGap by remember { mutableStateOf(settings.exitGapThresholdPercent) }

        Column(modifier = Modifier.padding(16.dp)) {
            Text("Scan Settings", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(8.dp))

            TextField(
                value = newCalmGap.toString(),
                onValueChange = { newCalmGap = it.toDoubleOrNull() ?: newCalmGap },
                label = { Text("Calm Gap Threshold (%)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            TextField(
                value = newBreakoutGap.toString(),
                onValueChange = { newBreakoutGap = it.toDoubleOrNull() ?: newBreakoutGap },
                label = { Text("Breakout Gap Threshold (%)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            TextField(
                value = newExitGap.toString(),
                onValueChange = { newExitGap = it.toDoubleOrNull() ?: newExitGap },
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
}

/** Mappe un ScanState vers une couleur Compose. */
fun stateColor(state: ScanState): Color = when (state) {
    ScanState.CALM_PHASE -> Color(0xFF4CAF50)   // vert calme
    ScanState.BREAKOUT_START -> Color(0xFFFF5722) // orange cassure
    ScanState.POSITION_OPEN -> Color(0xFF2196F3)  // bleu position
    ScanState.EXIT_SIGNAL -> Color(0xFFFF5722)
    ScanState.NORMAL -> Color(0xFF757575)      // gris neutre
}

/** Convertit un Int ARGB en Color. */
fun Int.toColor(): Color = Color(this)