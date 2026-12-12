# ProGuard rules for Binance Spot Testnet Trader
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.binance.spot.testnet.trader.data.api.model.** { *; }
