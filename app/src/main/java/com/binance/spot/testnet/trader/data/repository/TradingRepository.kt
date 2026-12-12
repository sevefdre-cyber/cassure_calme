package com.binance.spot.testnet.trader.data.repository

import android.content.Context
import com.binance.spot.testnet.trader.data.local.SettingsStore
import com.binance.spot.testnet.trader.domain.model.JournalEntry
import com.binance.spot.testnet.trader.domain.model.OpenPosition
import com.binance.spot.testnet.trader.domain.model.ScanState
import com.binance.spot.testnet.trader.domain.model.TokenScanResult
import com.binance.spot.testnet.trader.domain.model.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Référentiel unique : orchestre ScanRepository, réglages et positions ouvertes. */
class TradingRepository(context: Context) {
    private val store = SettingsStore(context)
    private val scan = ScanRepository()

    private val positions = mutableListOf<OpenPosition>()
    private val journal = mutableListOf<JournalEntry>()

    var onResultsChanged: (() -> Unit)? = null

    fun settings(): UserSettings = store.load()
    fun saveSettings(s: UserSettings) { store.save(s); scan.stop(); applySettings(s) }

    private fun applySettings(s: UserSettings) {
        // Les seuils sont lus dynamiquement dans CalmBreakoutStrategy via les UserSettings actuels
        // (à l'avenir : recréer la stratégie si nécessaire)
    }

    fun startScan(scope: CoroutineScope, onResult: (TokenScanResult) -> Unit) {
        scope.launch {
            scan.startScan(scope) { r ->
                withContext(Dispatchers.Main) { onResult(r) }
            }
        }
    }

    fun stopScan() = scan.stop()

    fun getResults() = scan.observeResults()

    fun positionFor(symbol: String): OpenPosition? = positions.find { it.symbol == symbol }

    fun addPosition(symbol: String, entryPrice: Double, quantity: Double) {
        positions.add(OpenPosition(symbol, entryPrice, quantity))
        journal.add(JournalEntry(symbol, "BUY", entryPrice, quantity, message = "Ouverture position"))
        onResultsChanged?.invoke()
    }

    fun closePosition(symbol: String, price: Double, reason: String) {
        val p = positions.find { it.symbol == symbol } ?: return
        val pnl = ((price - p.entryPrice) / p.entryPrice) * 100.0
        positions.remove(p)
        journal.add(JournalEntry(symbol, "SELL", price, p.quantity, pnl, message = reason))
        onResultsChanged?.invoke()
    }

    fun positionsList() = positions.toList()
    fun journalList() = journal.toList().reversed()

    fun stateColor(state: ScanState): Int = when (state) {
        ScanState.CALM_PHASE -> 0xFF4CAF50   // vert calme
        ScanState.BREAKOUT_START -> 0xFFFF5722 // orange cassure
        ScanState.POSITION_OPEN -> 0xFF2196F3  // bleu position
        ScanState.EXIT_SIGNAL -> 0xFFFF5722
        ScanState.NORMAL -> 0xFF757575      // gris neutre
    }
}
