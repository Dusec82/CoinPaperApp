# Chart Fill and Month Range Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Strengthen the fading chart fill and add a working 30-day timeframe without changing rendering or refresh architecture.

**Architecture:** Extend the existing `TimeRange` table with a month entry and adjust only the existing vertical fill shader. Reuse current provider parsing, per-range caching, settings storage, and static canvas drawing.

**Tech Stack:** Java 11, Android Canvas, Gradle Wrapper, CoinGecko and Coinbase public APIs, Markdown/Fastlane metadata.

**Spec:** `docs/superpowers/specs/2026-12-17-chart-fill-month-design.md`

## Global Constraints

- Fill opacity is 40% → 22% → 0%; no sharp bottom edge.
- Month key is `30d`, duration is 30 days, and Coinbase granularity is 21600 seconds.
- Default range remains `7d`; existing selections and cache keys remain compatible.
- No animations, new permissions, dependencies, version bump, tag, or release.
- Update English and Russian README and Fastlane descriptions.

## Review Focus

- Month responses must contain enough points and cover approximately 30 days at both providers.
- Existing hour/day/week selections and default week behavior must remain unchanged.
- The fill must remain transparent at the bottom and must not affect line or glow styles.

---

### Task 1: Enhance the chart and add the month range

**Files:**
- Modify: `app/src/main/java/app/coinpaper/CoinPaperSettings.java`
- Modify: `app/src/main/java/app/coinpaper/MainActivity.java`
- Modify: `app/src/main/java/app/coinpaper/CoinPaperWallpaperService.java`
- Modify: `README.md`, `README.ru.md`
- Modify: `fastlane/metadata/android/en-US/full_description.txt`, `fastlane/metadata/android/ru-RU/full_description.txt`
- Create: `docs/superpowers/specs/2026-12-17-chart-fill-month-design.md`
- Create: `docs/superpowers/plans/2026-12-17-chart-fill-month.md`

**Interfaces:**
- Consumes: existing `TimeRange` constructor and chart style renderer.
- Produces: fourth range `new TimeRange("30d", "МЕСЯЦ", 30, 30 * 24 * 60 * 60 * 1000L, 21600)` and fill colors `{0x66FFFFFF, 0x38FFFFFF, 0x00FFFFFF}`.

- [ ] **Step 1: Run source-level RED checks**

Run a Python assertion script requiring the exact month entry, `Месяц` spinner label, fill colors, unchanged `RANGES[2]` default, and English/Russian month documentation.
Expected: FAIL because `30d`, `21600`, and the stronger gradient are absent.

- [ ] **Step 2: Add the month to settings and the spinner**

Append the exact month `TimeRange` after the week and append `Месяц` to `rangeNames`; do not change existing defaults or array order.

- [ ] **Step 3: Strengthen only the fading fill**

Replace the fill gradient colors with `{0x66FFFFFF, 0x38FFFFFF, 0x00FFFFFF}`. Keep existing geometry, positions, line, glow, and static drawing unchanged.

- [ ] **Step 4: Update reader-facing descriptions**

Document hour/day/week/month ranges in both README files and both Fastlane full descriptions.

- [ ] **Step 5: Run GREEN checks and the project build**

Repeat Step 1, run `git diff --check`, then `./gradlew test assembleRelease`.
Expected: assertions pass, diff check is clean, and Gradle reports `BUILD SUCCESSFUL`.

- [ ] **Step 6: Exercise real provider responses**

Download BTC/USD month data from CoinGecko using `days=30` and Coinbase using `granularity=21600` with UTC `start`/`end` boundaries; validate JSON parsing, at least two points, finite prices, and approximately 30 days of coverage.
Expected: both providers return usable month data and Coinbase returns no more than 300 candles.

- [ ] **Step 7: Verify on Android when a device is reachable**

Locate the existing platform-tools, install a compatibly signed build without deleting app data, select `Месяц` and `Растворение`, and inspect the wallpaper preview. Confirm the month label, visible gradient, and intact line. If no device or signing access is available, report this as unverified rather than changing app data.

- [ ] **Step 8: Commit and push the approved change**

```bash
git add app/src/main/java/app/coinpaper/CoinPaperSettings.java app/src/main/java/app/coinpaper/MainActivity.java app/src/main/java/app/coinpaper/CoinPaperWallpaperService.java README.md README.ru.md fastlane/metadata/android/en-US/full_description.txt fastlane/metadata/android/ru-RU/full_description.txt docs/superpowers/specs/2026-12-17-chart-fill-month-design.md docs/superpowers/plans/2026-12-17-chart-fill-month.md
git commit -m "Add month chart range and strengthen fading fill"
git push origin main
```

Expected: GitHub main receives the change; version 3.7, tag v3.7, and existing releases remain untouched.
