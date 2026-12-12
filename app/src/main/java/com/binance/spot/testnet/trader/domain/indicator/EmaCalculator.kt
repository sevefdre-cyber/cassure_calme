package com.binance.spot.testnet.trader.domain.indicator

import com.binance.spot.testnet.trader.domain.model.Candle
import com.binance.spot.testnet.trader.domain.model.EmaResult
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Calculateur EMA pur (aucune dépendance Android) - testable unitairement.
 *
 * Formule EMA : EMA_today = Prix * k + EMA_yesterday * (1 - k),  k = 2 / (N + 1)
 * Initialisation par SMA des N premiers prix (standard Binance).
 */
object EmaCalculator {

    fun calculate(prices: List<Double>, period: Int): List<Double> {
        if (prices.isEmpty()) return emptyList()
        if (prices.size < period) return listOf(prices.last())
        val k = 2.0 / (period + 1)
        var ema = prices.take(period).average()
        val result = mutableListOf<Double>()
        // On renvoie une valeur par prix à partir du period-1
        result.add(ema)
        for (i in period until prices.size) {
            ema = prices[i] * k + ema * (1 - k)
            result.add(ema)
        }
        return result
    }

    fun lastEma(prices: List<Double>, period: Int): Double =
        calculate(prices, period).lastOrNull() ?: prices.lastOrNull() ?: 0.0

    fun emaResult(candles: List<Candle>): EmaResult {
        val closes = candles.map { it.close }
        val ema7 = lastEma(closes, 7)
        val ema25 = lastEma(closes, 25)
        val gap = abs(ema7 - ema25)
        val gapPercent = if (ema25 != 0.0) gap / ema25 * 100.0 else 0.0
        return EmaResult(ema7, ema25, gap, gapPercent, ema7 > ema25)
    }

    /** Série d'écarts % sur les dernières bougies : sert à mesurer la vitesse d'expansion/contraction. */
    fun gapSeries(candles: List<Candle>, periodsBack: Int = 10): List<Double> {
        val closes = candles.map { it.close }
        val e7 = calculate(closes, 7)
        val e25 = calculate(closes, 25)
        val minSize = minOf(e7.size, e25.size)
        val gaps = (0 until minSize).map { i ->
            val a = e7[e7.size - minSize + i]; val b = e25[e25.size - minSize + i]
            if (b == 0.0) 0.0 else abs(a - b) / b * 100.0
        }
        return gaps.takeLast(periodsBack)
    }

    /** Largeur des Bandes de Bollinger (contexte visuel de vos captures) : contraction = calme. */
    fun bollingerWidthPercent(candles: List<Candle>, period: Int = 20, mult: Double = 2.0): Double {
        val closes = candles.takeLast(period).map { it.close }
        if (closes.size < period) return 0.0
        val mean = closes.average()
        val std = sqrt(closes.sumOf { (it - mean) * (it - mean) } / closes.size)
        if (mean == 0.0) return 0.0
        return ((mean + mult * std) - (mean - mult * std)) / mean * 100.0
    }

    /** Ratio volume actuel / moyenne des N volumes précédents. Filtre anti faux-signal. */
    fun volumeRatio(candles: List<Candle>, lookback: Int = 20): Double {
        if (candles.size < 2) return 1.0
        val prev = candles.dropLast(1).takeLast(lookback)
        val avg = prev.map { it.volume }.average()
        return if (avg > 0) candles.last().volume / avg else 1.0
    }

    /**
     * Nombre de bougies consécutives où l'écart EMA7/EMA25 est resté sous le seuil de calme.
     * Une vraie phase de calme (ex. ALGO sur vos captures) dure souvent 10 à 30+ bougies.
     */
    fun consecutiveCalmCandles(candles: List<Candle>, calmThresholdPercent: Double): Int {
        // IMPORTANT : on exclut la DERNIÈRE bougie. Lors d'une cassure, la dernière
        // bougie a déjà un grand écart : le calme doit être mesuré sur les bougies
        // qui précèdent la cassure (comme sur vos captures STRK / ALGO).
        val gaps = gapSeries(candles, periodsBack = candles.size.coerceAtMost(100)).dropLast(1)
        var count = 0
        for (g in gaps.reversed()) { if (g <= calmThresholdPercent) count++ else break }
        return count
    }
}
