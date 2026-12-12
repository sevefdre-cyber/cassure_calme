package com.binance.spot.testnet.trader.data.repository

import com.binance.spot.testnet.trader.data.api.BinanceClient
import com.binance.spot.testnet.trader.domain.indicator.EmaCalculator
import com.binance.spot.testnet.trader.domain.model.Candle
import com.binance.spot.testnet.trader.domain.model.ScanState
import com.binance.spot.testnet.trader.domain.model.TokenScanResult
import com.binance.spot.testnet.trader.domain.model.UserSettings
import com.binance.spot.testnet.trader.domain.strategy.CalmBreakoutStrategy
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class ScanRepository(
    private val apiKey: String = "",
    private val secretKey: String = ""
) {

    private val api = BinanceClient.create(apiKey, secretKey)
    private val strategy = CalmBreakoutStrategy(UserSettings(
        apiKey = apiKey,
        secretKey = secretKey
    ))

    // Résultats en cours, indexés par symbole
    private val liveResults = mutableMapOf<String, TokenScanResult>()

    /** Récupère tous les symboles spot du testnet et filtre les stablecoins */
    suspend fun getTradeableSymbols(): List<String> {
        val info = api.getExchangeInfo()
        val symbols = mutableListOf<String>()
        info["symbols"] as JsonArray
        for (el in info["symbols"] as JsonArray) {
            val obj = el as JsonObject
            val symbol = obj["symbol"].asString
            val status = obj["status"].asString
            if (status != "TRADING") continue
            val quote = obj["quoteAsset"].asString
            if (quote != "USDT") continue
            if (com.binance.spot.testnet.trader.domain.model.STABLECOIN_LIST.any { symbol.endsWith(it) }) continue
            symbols.add(symbol)
        }
        return symbols
    }

    /** Bougies historiques pour initialiser les EMA avant le passage au WebSocket */
    suspend fun getInitialCandles(symbol: String, interval: String = "1h", limit: Int = 100): List<Candle> {
        val arr = api.getKlines(symbol, interval, limit)
        return arr.map {
            val row = it as JsonArray
            Candle(
                openTime = row[0].asLong,
                open = row[1].asDouble,
                high = row[2].asDouble,
                low = row[3].asDouble,
                close = row[4].asDouble,
                volume = row[5].asDouble,
                closeTime = row[6].asLong
            )
        }
    }

    /** Flux de résultats mis à jour en continu par le WebSocket */
    fun observeResults(): Map<String, TokenScanResult> = liveResults.toMap()

    /** Démarre le scanner background sur tous les symboles éligibles (WebSocket + historique) */
    fun startScan(scope: CoroutineScope, onResult: (TokenScanResult) -> Unit) {
        scope.launch {
            val symbols = getTradeableSymbols()
            for (symbol in symbols) {
                try {
                    val candles = getInitialCandles(symbol)
                    val eval = strategy.evaluate(symbol, candles)
                    liveResults[symbol] = eval
                    withContext(Dispatchers.Main) { onResult(eval) }
                } catch (e: Exception) {
                    // Ignorer les symboles indisponibles
                }
            }
            // Démarre les connexions WebSocket par symbole (aggregateTrade ou miniTicker selon besoin)
            for (symbol in symbols.take(30)) { // limiter à 30 WS simultanés
                openWs(symbol) { result ->
                    liveResults[symbol] = result
                    withContext(Dispatchers.Main) { onResult(result) }
                }
            }
        }
    }

    private fun openWs(symbol: String, onResult: (TokenScanResult) -> Unit) {
        val stream = symbol.lowercase() + "@ticker"
        val url = "wss://testnet.binance.vision/ws/$stream"
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
                super.onOpen(webSocket, response)
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val obj = com.google.gson.JsonParser.parseString(text).asJsonObject
                    if (obj.has("e") && obj["e"].asString == "24hrTicker") {
                        val close = obj["c"].asDouble
                        // On reconstruit une Candle synthétique pour mise à jour EMA (approximation close-only)
                        val candle = Candle(
                            openTime = obj["E"].asLong,
                            open = close,
                            high = close,
                            low = close,
                            close = close,
                            volume = obj["v"].asDouble,
                            closeTime = obj["E"].asLong
                        )
                        val updated = strategy.evaluate(symbol, listOf(candle))
                        onResult(updated)
                    }
                } catch (e: Exception) { /* ignore */ }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: okhttp3.Response?) {
                super.onFailure(webSocket, t, response)
            }
        }
        client.newWebSocket(Request.Builder().url(url).build(), listener)
    }

    /** Ordre MARKET sur Testnet (nécessite clé API + secret) */
    suspend fun placeOrder(symbol: String, side: String, quantity: Double): com.google.gson.JsonObject {
        val ts = System.currentTimeMillis()
        val query = "symbol=$symbol&side=$side&type=MARKET&quantity=$quantity&timestamp=$ts"
        val sig = com.binance.spot.testnet.trader.data.api.Signer.sign(secretKey, query)
        return api.placeOrder(symbol, side, "MARKET", quantity, ts, sig)
    }

    suspend fun cancelOrder(symbol: String, orderId: Long): com.google.gson.JsonObject {
        val ts = System.currentTimeMillis()
        val query = "symbol=$symbol&orderId=$orderId&timestamp=$ts"
        val sig = com.binance.spot.testnet.trader.data.api.Signer.sign(secretKey, query)
        return api.cancelOrder(symbol, orderId, ts, sig)
    }

    suspend fun getAccount(): com.google.gson.JsonObject {
        val ts = System.currentTimeMillis()
        val query = "timestamp=$ts"
        val sig = com.binance.spot.testnet.trader.data.api.Signer.sign(secretKey, query)
        return api.getAccount(ts, sig)
    }

    fun stop() {
        // Le WebSocket est géré par OkHttp, le scope coroutine l'arrête à l'annulation
    }
}
