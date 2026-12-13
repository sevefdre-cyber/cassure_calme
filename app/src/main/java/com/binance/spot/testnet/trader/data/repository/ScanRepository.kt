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
import com.google.gson.JsonParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class ScanRepository(
    private val apiKey: String = "",
    private val secretKey: String = ""
) {

    private val api = BinanceClient.create(apiKey, secretKey)
    private val strategy = CalmBreakoutStrategy(UserSettings(
        apiKey = apiKey,
        secretKey = secretKey
    ))

    private val liveResults = mutableMapOf<String, TokenScanResult>()

    /** Récupère tous les symboles spot du testnet et filtre UNIQUEMENT les paires stables/stables */
    suspend fun getTradeableSymbols(): List<String> {
        return try {
            val info = api.getExchangeInfo()
            val symbols = mutableListOf<String>()
            val symbolsArray = info["symbols"].asJsonArray

            for (el in symbolsArray) {
                val obj = el.asJsonObject
                val symbol = obj["symbol"].asString
                val status = obj["status"].asString
                val baseAsset = obj["baseAsset"].asString
                val quoteAsset = obj["quoteAsset"].asString

                // 1. Uniquement ce qui est en cours de trading
                if (status != "TRADING") continue

                // 2. Uniquement les paires contre USDT (pour le Testnet)
                if (quoteAsset != "USDT") continue

                // 3. EXCLURE les paires stables/stables (ex: BUSD/USDT, USDC/USDT)
                if (com.binance.spot.testnet.trader.domain.model.STABLECOIN_LIST.contains(baseAsset)) continue

                symbols.add(symbol)
            }
            symbols
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getInitialCandles(symbol: String, interval: String = "1h", limit: Int = 100): List<Candle> {
        return try {
            val arr = api.getKlines(symbol, interval, limit)
            arr.map {
                val row = it.asJsonArray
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
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun observeResults(): Map<String, TokenScanResult> = liveResults.toMap()

    fun startScan(scope: CoroutineScope, onResult: (TokenScanResult) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val symbols = getTradeableSymbols()
            // On limite à 20 jetons pour ne pas saturer le WebSocket et charger vite
            for (symbol in symbols.take(20)) {
                try {
                    val candles = getInitialCandles(symbol)
                    if (candles.isNotEmpty()) {
                        val eval = strategy.evaluate(symbol, candles)
                        liveResults[symbol] = eval
                        onResult(eval)
                    }
                    // Démarrage du WebSocket immédiat pour ce jeton
                    openWs(symbol, onResult)
                } catch (e: Exception) { }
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
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val obj = JsonParser().parse(text).asJsonObject
                    if (obj.has("e") && obj["e"].asString == "24hrTicker") {
                        val close = obj["c"].asDouble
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
                        liveResults[symbol] = updated
                        onResult(updated)
                    }
                } catch (e: Exception) { }
            }
        }
        client.newWebSocket(Request.Builder().url(url).build(), listener)
    }

    suspend fun placeOrder(symbol: String, side: String, quantity: Double): com.google.gson.JsonObject {
        val ts = System.currentTimeMillis()
        val query = "symbol=$symbol&side=$side&type=MARKET&quantity=$quantity&timestamp=$ts"
        val sig = com.binance.spot.testnet.trader.data.api.Signer.sign(secretKey, query)
        return api.placeOrder(symbol, side, "MARKET", quantity, ts, sig)
    }

    fun stop() { }
}
