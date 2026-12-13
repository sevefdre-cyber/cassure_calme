package com.binance.spot.testnet.trader.domain.strategy

import com.binance.spot.testnet.trader.domain.indicator.EmaCalculator
import com.binance.spot.testnet.trader.domain.model.Candle
import com.binance.spot.testnet.trader.domain.model.EmaResult
import com.binance.spot.testnet.trader.domain.model.ScanState
import com.binance.spot.testnet.trader.domain.model.TokenScanResult
import com.binance.spot.testnet.trader.domain.model.UserSettings
import kotlin.math.abs

/**
 * Moteur de détection "Phase de calme → Cassure de calme → Clôture" basé sur EMA7/EMA25.
 *
 * Règles :
 *   CALM_PHASE  : |EMA7 - EMA25| <= calmGapThreshold  ET stable pendant X bougies consécutives
 *   BREAKOUT    : écart dépasse breakoutGapThreshold  ET (optionnel) volume en spike
 *   EXIT        : écart décroissant <= exitGapThreshold alors clôture immédiate
 *
 * Calibré sur vos captures STRK / ALGO : les EMA 7 et 25 fusionnent visuellement,
 * puis une bougie d'impulsion écarte brutalement les deux moyennes avec un volume fort.
 */
class CalmBreakoutStrategy(private val settings: UserSettings) {

    private val EmaHistory = mutableMapOf<String, MutableList<Candle>>()

    fun evaluate(symbol: String, candles: List<Candle>): TokenScanResult {
        val history = EmaHistory.getOrPut(symbol) { mutableListOf() }
        history.addAll(candles.takeLast(50))
        while (history.size > 100) history.removeAt(0)

        val latest = history.lastOrNull()
            ?: return TokenScanResult(
                symbol = symbol,
                baseAsset = "",
                quoteAsset = "",
                currentPrice = 0.0,
                priceChangePercent24h = 0.0,
                volume24h = 0.0,
                ema7 = 0.0,
                ema25 = 0.0,
                gapPercent = 0.0,
                state = ScanState.NORMAL
            )

        val result = EmaCalculator.emaResult(history)
        val consecutiveCalm = EmaCalculator.consecutiveCalmCandles(history, settings.calmGapThresholdPercent)
        val volRatio = EmaCalculator.volumeRatio(history)

        val state = when {
            result.gapPercent <= settings.exitGapThresholdPercent -> ScanState.CALM_PHASE
            result.gapPercent >= settings.breakoutGapThresholdPercent && consecutiveCalm >= 3 &&
                (!settings.volumeFilterEnabled || volRatio >= 1.5) -> ScanState.BREAKOUT_START
            else -> ScanState.NORMAL
        }

        return TokenScanResult(
            symbol = symbol,
            baseAsset = symbol.takeWhile { it.isLetter() },
            quoteAsset = symbol.dropWhile { it.isLetter() },
            currentPrice = latest.close,
            priceChangePercent24h = 0.0,
            volume24h = latest.volume,
            ema7 = result.ema7,
            ema25 = result.ema25,
            gapPercent = result.gapPercent,
            state = state,
            lastUpdated = System.currentTimeMillis()
        )
    }

    fun reset(symbol: String) = EmaHistory.remove(symbol)
}
