[English](README.md) | [Русский](README.ru.md)

# CoinPaper

Minimalist, energy-efficient live wallpaper for Android that displays cryptocurrency prices. The app is not a wallet or an exchange and does not store funds or keys.

## Features

- Choose one asset: Bitcoin (BTC), Ethereum (ETH), Litecoin (LTC), or Solana (SOL).
- Chart timeframes: one hour, one day, one week, or one month.
- Green background when the price rises and red when it falls over the selected period.
- White full-width chart with highest and lowest price markers.
- Three static chart styles: line, fading fill, or soft line glow.
- Three static background styles: flat, glass with reflections, or resin with flowing highlights.
- English and Russian interface, following the device language or selectable in settings.
- Adaptive spacing and automatic text scaling for different screen sizes.
- Refresh every minute, every 5 or 15 minutes, or only when the screen turns on.
- An additional refresh every time the screen turns on in all modes.
- Requests run only while the wallpaper is visible, with no animations or wake locks.
- Cached latest prices for offline viewing.
- Primary data source: [CoinGecko](https://www.coingecko.com/), with [Coinbase](https://www.coinbase.com/) as a fallback when CoinGecko is unavailable.
- The source of the displayed prices is shown next to the update time.
- Internet access is the only permission requested by the app.

## Installation

Android 6.0 or newer is required.

1. Download [CoinPaper.apk](https://github.com/Dusec82/CoinPaperApp/releases/latest/download/CoinPaper.apk) from the latest release.
2. Open the APK on your phone and allow installation from this source if prompted.
3. Launch CoinPaper and choose an asset, timeframe, chart style, background style, and refresh mode.
4. Tap “Set live wallpaper” and confirm your choice in the system preview.

Settings are also available through the gear icon in the live wallpaper preview.

## Building

```bash
./gradlew assembleRelease
```

The unsigned APK will be created in `app/build/outputs/apk/release/`. Ready-to-install signed APKs are published on the [Releases](https://github.com/Dusec82/CoinPaperApp/releases) page.

The release preparation and publishing process is described in [RELEASING.md](RELEASING.md).

## License

The source code and resources are distributed under the [MIT License](LICENSE).
