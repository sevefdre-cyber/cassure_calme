package com.binance.spot.testnet.trader.service

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.binance.spot.testnet.trader.ui.MainActivity
import com.binance.spot.testnet.trader.TraderApplication
import com.binance.spot.testnet.trader.data.repository.ScanRepository
import com.binance.spot.testnet.trader.domain.model.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/** Foreground Service : maintient le scan WebSocket éveillé en arrière-plan. */
class TradingForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repo = ScanRepository()
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // WakeLock partiel : garde le CPU éveillé pour traiter les ticks WebSocket
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "BinanceScanner::WakeLock"
        ).apply { acquire(6 * 60 * 60 * 1000L) } // 6 heures max (renouvelable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pending = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, TraderApplication.CHANNEL_ID)
            .setContentTitle("Binance Spot Scanner — Actif")
            .setContentText("Surveillance des phases de calme EMA7/EMA25…")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pending)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, notif)
        }
        repo.startScan(scope) { /* la mise à jour de l'UI est faite via le repository partagé */ }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        repo.stop()
        wakeLock?.release()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Redémarre automatiquement si l'utilisateur ferme l'app depuis le multitâche
        val restartIntent = Intent(applicationContext, TradingForegroundService::class.java)
        startService(restartIntent)
        super.onTaskRemoved(rootIntent)
    }
}
