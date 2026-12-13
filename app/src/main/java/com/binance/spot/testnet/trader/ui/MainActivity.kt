package com.binance.spot.testnet.trader.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
                Column(modifier = Modifier.padding(padding)) {
                    TabRow(
                        selectedTabIndex = tabs.indexOf(selectedTab),
                        containerColor = Color(0xFF0B0E11),
                        contentColor = Color.White
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            Tab(
                                selected = (selectedTab == tab),
                                onClick = { selectedTab = tab },
                                text = { Text(tab) }
                            )
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        when (selectedTab) {
                            "Scan" -> ScanScreen(tradingRepo)
                            "Trade" -> TradeScreen(tradingRepo)
                            "Journal" -> JournalScreen(tradingRepo)
                            "Settings" -> SettingsScreen(tradingRepo)
                        }
                    }
                }
            }
        )
    }

    @Composable
    fun ScanScreen(tradingRepo: TradingRepository) {
        var results by remember { mutableStateOf<Map<String, TokenScanResult>>(emptyMap()) }

        LaunchedEffect(Unit) {
            tradingRepo.startScan(this) {
                results = tradingRepo.getResults()
            }
        }

        if (results.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(0xFF6200EE))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Scan en cours sur Binance Testnet…",
                        style = TextStyle(color = Color.Gray)
                    )
                }
            }
        } else {
            LazyColumn {
                val symbols = results.keys.toList()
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
                                .fillMaxSize()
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
    }

    @Composable
    fun TradeScreen(tradingRepo: TradingRepository) {
        val positions = tradingRepo.positionsList()

        Column(modifier = Modifier.padding(16.dp)) {
            positions.forEach { position ->
                PositionItem(position)
            }
            if (positions.isEmpty()) {
                Text("Aucune position ouverte", color = Color.Gray)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { }) {
                Text("Open New Trade")
            }
        }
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
                    style = TextStyle(fontWeight = FontWeight.Bold, color = Color.White)
                )
                Text(text = "Entry: ${"%.4f".format(position.entryPrice)}", color = Color.LightGray)
                Text(text = "Qty: ${"%.4f".format(position.quantity)}", color = Color.LightGray)
                Text(text = "Opened: ${position.entryTime}", color = Color.Gray)
            }
        }
    }

    @Composable
    fun JournalScreen(tradingRepo: TradingRepository) {
        val journal = tradingRepo.journalList()
        if (journal.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Le journal est vide", color = Color.Gray)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                items(journal) { entry ->
                    JournalItem(entry)
                }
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
                    style = TextStyle(fontWeight = FontWeight.Bold, color = Color.White)
                )
                Text(text = "Price: ${"%.4f".format(entry.price)}", color = Color.LightGray)
                Text(text = "PnL: ${"%.2f".format(entry.pnlPercent)}%", color = if (entry.pnlPercent >= 0) Color.Green else Color.Red)
                Text(text = entry.message, color = Color.Gray)
            }
        }
    }

    @Composable
    fun SettingsScreen(tradingRepo: TradingRepository) {
        val settings = tradingRepo.settings()
        var newCalmGap by remember { mutableStateOf(settings.calmGapThresholdPercent.toString()) }
        var newBreakoutGap by remember { mutableStateOf(settings.breakoutGapThresholdPercent.toString()) }
        var newExitGap by remember { mutableStateOf(settings.exitGapThresholdPercent.toString()) }

        Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
            Text("Scan Settings", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))

            TextField(
                value = newCalmGap,
                onValueChange = { newCalmGap = it },
                label = { Text("Calm Gap Threshold (%)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            TextField(
                value = newBreakoutGap,
                onValueChange = { newBreakoutGap = it },
                label = { Text("Breakout Gap Threshold (%)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            TextField(
                value = newExitGap,
                onValueChange = { newExitGap = it },
                label = { Text("Exit Gap Threshold (%)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = {
                val updated = settings.copy(
                    calmGapThresholdPercent = newCalmGap.toDoubleOrNull() ?: settings.calmGapThresholdPercent,
                    breakoutGapThresholdPercent = newBreakoutGap.toDoubleOrNull() ?: settings.breakoutGapThresholdPercent,
                    exitGapThresholdPercent = newExitGap.toDoubleOrNull() ?: settings.exitGapThresholdPercent
                )
                tradingRepo.saveSettings(updated)
            }, modifier = Modifier.fillMaxWidth()) {
                Text("Sauvegarder les réglages")
            }
        }
    }
}
