package com.binance.spot.testnet.trader.data.local

import android.content.Context
import com.binance.spot.testnet.trader.domain.model.UserSettings

/** Persistance simple des réglages (clés API + seuils) via SharedPreferences. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("trader_settings", Context.MODE_PRIVATE)

    fun load(): UserSettings = UserSettings(
        apiKey = prefs.getString("apiKey", "") ?: "",
        secretKey = prefs.getString("secretKey", "") ?: "",
        calmGapThresholdPercent = prefs.getFloat("calmGap", 0.35f).toDouble(),
        breakoutGapThresholdPercent = prefs.getFloat("breakoutGap", 1.20f).toDouble(),
        exitGapThresholdPercent = prefs.getFloat("exitGap", 0.50f).toDouble(),
        timeframe = prefs.getString("timeframe", "1h") ?: "1h",
        tradeAmountUsdt = prefs.getFloat("tradeAmount", 50f).toDouble(),
        autoTradeEnabled = prefs.getBoolean("autoTrade", false),
        notificationsEnabled = prefs.getBoolean("notif", true),
        volumeFilterEnabled = prefs.getBoolean("volumeFilter", true)
    )

    fun save(s: UserSettings) {
        prefs.edit().apply {
            putString("apiKey", s.apiKey)
            putString("secretKey", s.secretKey)
            putFloat("calmGap", s.calmGapThresholdPercent.toFloat())
            putFloat("breakoutGap", s.breakoutGapThresholdPercent.toFloat())
            putFloat("exitGap", s.exitGapThresholdPercent.toFloat())
            putString("timeframe", s.timeframe)
            putFloat("tradeAmount", s.tradeAmountUsdt.toFloat())
            putBoolean("autoTrade", s.autoTradeEnabled)
            putBoolean("notif", s.notificationsEnabled)
            putBoolean("volumeFilter", s.volumeFilterEnabled)
        }.apply()
    }
}
