package com.binance.spot.testnet.trader.domain.model

enum class ScanState {
    NORMAL,          // Volatilité classique ou pas de motif
    CALM_PHASE,      // Phase de calme : EMA7 et EMA25 très proches (écart < seuil de calme)
    BREAKOUT_START,  // Cassure de calme : L'écart EMA7/EMA25 s'élargit fortement (signal d'achat)
    POSITION_OPEN,   // Position active en cours
    EXIT_SIGNAL      // Signal de sortie : L'écart se réduit à nouveau (clôture)
}

data class Candle(
    val openTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closeTime: Long
)

data class EmaResult(
    val ema7: Double,
    val ema25: Double,
    val gap: Double,         // Absolute difference |EMA7 - EMA25|
    val gapPercent: Double,  // (|EMA7 - EMA25| / EMA25) * 100
    val isEma7Above: Boolean
)

data class TokenScanResult(
    val symbol: String,
    val baseAsset: String,
    val quoteAsset: String,
    val currentPrice: Double,
    val priceChangePercent24h: Double,
    val volume24h: Double,
    val ema7: Double,
    val ema25: Double,
    val gapPercent: Double,
    val state: ScanState,
    val lastUpdated: Long = System.currentTimeMillis()
)

data class UserSettings(
    val apiKey: String = "",
    val secretKey: String = "",
    val calmGapThresholdPercent: Double = 0.35,  // EMA7 & EMA25 gap <= 0.35% = Phase de calme
    val breakoutGapThresholdPercent: Double = 1.20, // Gap >= 1.2% = Cassure de calme (Entrée)
    val exitGapThresholdPercent: Double = 0.50,     // Gap décroissant <= 0.50% = Clôture immédiate
    val timeframe: String = "1h",                // 15m, 1h, 4h
    val tradeAmountUsdt: Double = 50.0,
    val autoTradeEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val volumeFilterEnabled: Boolean = true
)

data class OpenPosition(
    val symbol: String,
    val entryPrice: Double,
    val quantity: Double,
    val entryTime: Long = System.currentTimeMillis()
)

data class JournalEntry(
    val symbol: String,
    val action: String,           // BUY / SELL / BREAKOUT / CALM / EXIT
    val price: Double,
    val quantity: Double = 0.0,
    val pnlPercent: Double = 0.0,
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

// List of stablecoins to exclude from scan
val STABLECOIN_LIST = setOf(
    "USDT", "BUSD", "USDC", "TUSD", "DAI", "USDP", "EUR", "GBP", "FDUSD", "AEUR", "WBTC"
)
