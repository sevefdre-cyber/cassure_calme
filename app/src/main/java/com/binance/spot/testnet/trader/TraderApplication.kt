package com.binance.spot.testnet.trader

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class TraderApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Binance Spot Scanner Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Surveillance en temps réel des cassures de phase de calme EMA"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "binance_scanner_channel"
    }
}
