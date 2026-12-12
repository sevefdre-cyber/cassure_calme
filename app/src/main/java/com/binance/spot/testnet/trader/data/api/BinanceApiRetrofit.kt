package com.binance.spot.testnet.trader.data.api

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

// Binance Spot Testnet endpoints
// WITHOUT API KEY: https://testnet.binance.vision/api
// WebSocket: wss://testnet.binance.vision/ws

interface BinanceApiService {
    @GET("v3/exchangeInfo")
    suspend fun getExchangeInfo(): JsonObject

    @GET("v3/klines")
    suspend fun getKlines(
        @Query("symbol") symbol: String,
        @Query("interval") interval: String = "1h",
        @Query("limit") limit: Int = 100
    ): JsonArray

    @GET("v3/ticker/24hr")
    suspend fun getAll24hTickers(): JsonArray

    @POST("v3/order")
    @FormUrlEncoded
    suspend fun placeOrder(
        @Field("symbol") symbol: String,
        @Field("side") side: String,
        @Field("type") type: String = "MARKET",
        @Field("quantity") quantity: Double,
        @Field("timestamp") timestamp: Long,
        @Field("signature") signature: String
    ): JsonObject

    @DELETE("v3/order")
    suspend fun cancelOrder(
        @Query("symbol") symbol: String,
        @Query("orderId") orderId: Long,
        @Query("timestamp") timestamp: Long,
        @Query("signature") signature: String
    ): JsonObject

    @GET("v3/account")
    suspend fun getAccount(
        @Query("timestamp") timestamp: Long,
        @Query("signature") signature: String
    ): JsonObject
}

object Signer {
    fun sign(secretKey: String, queryString: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secretKey.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(queryString.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}

class AuthInterceptor(private val apiKey: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val request: Request = chain.request().newBuilder()
            .addHeader("X-MBX-APIKEY", apiKey)
            .build()
        return chain.proceed(request)
    }
}

object BinanceClient {
    private const val BASE_URL = "https://testnet.binance.vision/api/"

    fun create(apiKey: String = "", secretKey: String = ""): BinanceApiService {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .apply {
                if (apiKey.isNotBlank()) addInterceptor(AuthInterceptor(apiKey))
            }
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BinanceApiService::class.java)
    }
}
