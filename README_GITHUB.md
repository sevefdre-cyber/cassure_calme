# Binance Spot Testnet Trading App

Application Android pour scanner le spot Binance Testnet, détecter les phases de calme (EMA7/EMA25 proches) et exécuter des ordres à la cassure de calme.

## Structure du dépôt

```
BinanceTestnetTrader/
├── .github/workflows/build.yml   # GitHub Actions pour générer l'APK
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   ├── src/main/AndroidManifest.xml
│   ├── src/main/res/...
│   └── src/main/java/com/binance/spot/testnet/trader/
│       ├── MainActivity.kt
│       ├── TraderApplication.kt
│       ├── TradingRepository.kt
│       ├── domain/model/Models.kt
│       ├── domain/indicator/EmaCalculator.kt
│       ├── domain/strategy/CalmBreakoutStrategy.kt
│       ├── data/api/BinanceApiRetrofit.kt
│       ├── data/repository/ScanRepository.kt
│       ├── data/repository/TradingRepository.kt
│       ├── data/local/SettingsStore.kt
│       ├── service/TradingForegroundService.kt
│       └── ui/MainActivity.kt (écrans Scan, Trade, Journal, Settings)
```

## Créer le ZIP pour GitHub

Sur Windows, faites un clic droit sur le dossier `BinanceTradeApp` > "Envoyer vers" > "Dossier compressé (zippé)".

Ou en PowerShell :
```powershell
Compress-Archive -Path BinanceTradeApp/* -DestinationPath BinanceTradeApp.zip
```

## Pousser vers GitHub

```powershell
git init
git add .
git commit -m "Initial commit: Binance Spot Testnet Trading App"
git remote add origin https://github.com/VOTRE_USER/VOTRE_REPO.git
git branch -M main
git push -u origin main
```

## Génération de l'APK via GitHub Actions

1. Allez sur votre dépôt GitHub
2. Onglet "Actions"
3. Sélectionnez le workflow "Build Android App"
4. Cliquez sur "Run workflow"
5. Téléchargez l'artefact `app-debug.apk`

## Configuration Binance Testnet

Dans l'écran **Réglages** de l'application, saisissez vos clés API du Binance Testnet :
- `https://testnet.binance.vision/`
- Clé API et Secret Key générées sur le compte testnet

## Stratégie implémentée

- **Phase de calme** : écart EMA7/EMA25 ≤ 0.35% (seuil réglable)
- **Cassure de calme** : écart ≥ 1.20% avec volume confirmé → Achat
- **Sortie** : écart décroissant ≤ 0.50% → Vente immédiate

Tous les stablecoins (USDT, BUSD, USDC, etc.) sont exclus du scan.