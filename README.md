# KUMAL AI X — Android starter build

This is a **working-source starter**, not a finished institutional AI trading system and not a prebuilt APK.

## Included
- Native Android app using Kotlin + Jetpack Compose.
- CoinGecko market-cap snapshot for a dynamically selected top-20 eligible watchlist.
- Stablecoin filtering and basic market-cap / 24h-volume eligibility gates.
- 60-second refresh loop and manual refresh.
- Preliminary momentum score and BUY / SELL / HOLD labels.
- Paper-mode dashboard and maximum-three-position counter.
- Risk-center disclosure and no live order capability.
- GitHub Actions workflow to compile a debug APK.

## Important limitations
- The current score is a simple prototype heuristic based on 24-hour change and volume/market-cap ratio. It is **not AI**, not a validated strategy, and must not be treated as a profitable signal.
- The paper entry button only increments a demo position counter; it does not calculate fills, fees, P&L, stop-losses, or portfolio accounting.
- No exchange WebSocket, order-book, news, multi-timeframe candles, trained model, server backend, or live execution is included yet.
- Public CoinGecko API availability and rate limits may vary.
- Never add exchange API secrets to the Android app.

## Build APK with GitHub
1. Create a GitHub repository named `KUMAL-AI-X`.
2. Upload the contents of this ZIP to the repository root.
3. Open the **Actions** tab and allow workflows.
4. Run **Build Android APK** or push to the main branch.
5. Download `KUMAL-AI-X-debug-apk` from the completed workflow's Artifacts section.
6. Install the APK on your Samsung S23. Android may ask you to allow installation from that browser/file manager.

## Build locally
Requirements: JDK 17 and Android SDK platform 35.
Run:
```bash
gradle assembleDebug
```
APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Safety
Paper mode only. No private keys, no exchange trading permissions, no real orders.
