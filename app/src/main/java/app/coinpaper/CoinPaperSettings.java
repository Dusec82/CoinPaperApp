package app.coinpaper;

final class CoinPaperSettings {
    static final String PREFERENCES = "quotes";
    static final String KEY_ASSET = "asset";
    static final String KEY_RANGE = "range";
    static final String KEY_REFRESH = "refresh";
    static final String KEY_CHART_STYLE = "chart_style";
    static final String KEY_BACKGROUND = "background_style";
    static final String KEY_LANGUAGE = "language";
    static final String CHART_STYLE_LINE = "line";
    static final String CHART_STYLE_FILLED = "filled";
    static final String CHART_STYLE_GLOW = "glow";
    static final String BACKGROUND_FLAT = "flat";
    static final String BACKGROUND_GLASS = "glass";
    static final String BACKGROUND_RESIN = "resin";

    static final Asset[] ASSETS = {
            new Asset("bitcoin", "BTC", "Bitcoin"),
            new Asset("ethereum", "ETH", "Ethereum"),
            new Asset("litecoin", "LTC", "Litecoin"),
            new Asset("solana", "SOL", "Solana")
    };

    static final TimeRange[] RANGES = {
            new TimeRange("1h", R.string.range_hour_label, 1, 60 * 60 * 1000L, 60),
            new TimeRange("24h", R.string.range_day_label, 1, 24 * 60 * 60 * 1000L, 900),
            new TimeRange("7d", R.string.range_week_label, 7, 7 * 24 * 60 * 60 * 1000L, 3600),
            new TimeRange("30d", R.string.range_month_label, 30, 30 * 24 * 60 * 60 * 1000L, 21600)
    };

    static final RefreshMode[] REFRESH_MODES = {
            new RefreshMode("1m", 60 * 1000L),
            new RefreshMode("5m", 5 * 60 * 1000L),
            new RefreshMode("15m", 15 * 60 * 1000L),
            new RefreshMode("screen", 0L)
    };

    private CoinPaperSettings() {
    }

    static Asset assetById(String id) {
        for (Asset asset : ASSETS) {
            if (asset.id.equals(id)) {
                return asset;
            }
        }
        return ASSETS[0];
    }

    static TimeRange rangeByKey(String key) {
        for (TimeRange range : RANGES) {
            if (range.key.equals(key)) {
                return range;
            }
        }
        return RANGES[2];
    }

    static RefreshMode refreshByKey(String key) {
        for (RefreshMode mode : REFRESH_MODES) {
            if (mode.key.equals(key)) {
                return mode;
            }
        }
        return REFRESH_MODES[2];
    }

    static String backgroundByKey(String key) {
        if (BACKGROUND_FLAT.equals(key) || BACKGROUND_GLASS.equals(key)) {
            return key;
        }
        return BACKGROUND_RESIN;
    }

    static String chartStyleByKey(String key) {
        if (CHART_STYLE_FILLED.equals(key) || CHART_STYLE_GLOW.equals(key)) {
            return key;
        }
        return CHART_STYLE_LINE;
    }

    static final class Asset {
        final String id;
        final String symbol;
        final String name;

        Asset(String id, String symbol, String name) {
            this.id = id;
            this.symbol = symbol;
            this.name = name;
        }
    }

    static final class TimeRange {
        final String key;
        final int labelRes;
        final int days;
        final long durationMs;
        final int coinbaseGranularity;

        TimeRange(String key, int labelRes, int days, long durationMs, int coinbaseGranularity) {
            this.key = key;
            this.labelRes = labelRes;
            this.days = days;
            this.durationMs = durationMs;
            this.coinbaseGranularity = coinbaseGranularity;
        }
    }

    static final class RefreshMode {
        final String key;
        final long intervalMs;

        RefreshMode(String key, long intervalMs) {
            this.key = key;
            this.intervalMs = intervalMs;
        }
    }
}
