# Chart Fill and Month Range Design

## Intent

Make the fading chart fill clearly visible while preserving its smooth disappearance, and add a 30-day chart timeframe.

## Goals and constraints

- Increase the fading fill gradient from 17% → 8% → 0% opacity to 40% → 22% → 0% opacity.
- Preserve the existing chart geometry, white line, glow style, static rendering, and default week timeframe.
- Add a `30d` range labeled `МЕСЯЦ` / `Месяц` with a 30-day duration.
- Use six-hour Coinbase candles for the month, with UTC `start` and `end` parameters limiting the response to 30 days and about 120 points.
- Keep per-asset and per-range caching and existing refresh behavior unchanged.
- Update English and Russian README files and existing Fastlane timeframe descriptions.
- Do not add animations, permissions, dependencies, or a new release unless separately requested.

## Approaches

- Strengthen the existing vertical gradient, chosen: minimal rendering change with no sharp lower edge.
- Use an opaque or extended fill: rejected because it recreates the abrupt slab appearance already rejected.
- Add the month as a fourth `TimeRange`, chosen: reuses existing providers, parsing, caching, and selection logic.
- Reuse weekly Coinbase candles for the month: rejected because a six-hour interval provides an appropriate month resolution without excessive data.

## Verification

Run source-level checks before and after implementation, build with `./gradlew test assembleRelease`, exercise real 30-day CoinGecko and Coinbase responses, and inspect the fill and month selection on the connected Android device if available.
