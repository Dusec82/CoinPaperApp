package app.coinpaper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CoinPaperWallpaperService extends WallpaperService {

    @Override
    public Engine onCreateEngine() {
        return new CoinPaperEngine();
    }

    private final class CoinPaperEngine extends Engine
            implements SharedPreferences.OnSharedPreferenceChangeListener {
        private static final int BACKGROUND = 0xFF0B1020;
        private static final int POSITIVE = 0xFF087F5B;
        private static final int NEGATIVE = 0xFFA61B35;

        private final Handler handler = new Handler(Looper.getMainLooper());
        private final ExecutorService networkExecutor = Executors.newSingleThreadExecutor();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path chartPath = new Path();
        private final SharedPreferences preferences = getSharedPreferences(
                CoinPaperSettings.PREFERENCES,
                MODE_PRIVATE
        );

        private CoinPaperSettings.Asset asset = CoinPaperSettings.ASSETS[0];
        private CoinPaperSettings.TimeRange timeRange = CoinPaperSettings.RANGES[2];
        private CoinPaperSettings.RefreshMode refreshMode = CoinPaperSettings.REFRESH_MODES[2];
        private Coin coin;
        private int width;
        private int height;
        private int configurationVersion;
        private long updatedAt;
        private boolean visible;
        private boolean loading;
        private boolean destroyed;
        private boolean screenRefreshPending;
        private String message = "Загрузка котировок…";

        private final Runnable periodicRefresh = new Runnable() {
            @Override
            public void run() {
                if (!visible || destroyed) {
                    return;
                }
                requestRefresh(false);
                schedulePeriodicRefresh();
            }
        };

        private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                    requestScreenRefresh();
                }
            }
        };

        @Override
        public void onCreate(SurfaceHolder surfaceHolder) {
            super.onCreate(surfaceHolder);
            loadConfiguration();
            preferences.registerOnSharedPreferenceChangeListener(this);
            registerReceiver(screenReceiver, new IntentFilter(Intent.ACTION_SCREEN_ON));
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int newWidth, int newHeight) {
            super.onSurfaceChanged(holder, format, newWidth, newHeight);
            width = newWidth;
            height = newHeight;
            drawWallpaper();
        }

        @Override
        public void onVisibilityChanged(boolean isVisible) {
            super.onVisibilityChanged(isVisible);
            visible = isVisible;
            handler.removeCallbacks(periodicRefresh);
            if (visible) {
                drawWallpaper();
                if (screenRefreshPending) {
                    requestScreenRefresh();
                } else {
                    requestRefresh(false);
                }
                schedulePeriodicRefresh();
            }
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            visible = false;
            handler.removeCallbacks(periodicRefresh);
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onDestroy() {
            destroyed = true;
            visible = false;
            preferences.unregisterOnSharedPreferenceChangeListener(this);
            unregisterReceiver(screenReceiver);
            handler.removeCallbacksAndMessages(null);
            networkExecutor.shutdownNow();
            super.onDestroy();
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
            if (CoinPaperSettings.KEY_REFRESH.equals(key)) {
                refreshMode = CoinPaperSettings.refreshByKey(
                        preferences.getString(CoinPaperSettings.KEY_REFRESH, "15m")
                );
                screenRefreshPending = false;
                schedulePeriodicRefresh();
                requestRefresh(false);
                return;
            }
            if (!CoinPaperSettings.KEY_ASSET.equals(key)
                    && !CoinPaperSettings.KEY_RANGE.equals(key)) {
                return;
            }
            configurationVersion++;
            loadConfiguration();
            drawWallpaper();
            requestRefresh(false);
        }

        private void loadConfiguration() {
            refreshMode = CoinPaperSettings.refreshByKey(
                    preferences.getString(CoinPaperSettings.KEY_REFRESH, "15m")
            );
            asset = CoinPaperSettings.assetById(
                    preferences.getString(CoinPaperSettings.KEY_ASSET, "bitcoin")
            );
            timeRange = CoinPaperSettings.rangeByKey(
                    preferences.getString(CoinPaperSettings.KEY_RANGE, "7d")
            );
            coin = null;
            message = "Загрузка котировок…";
            updatedAt = preferences.getLong(updatedKey(asset, timeRange), 0L);
            String cached = preferences.getString(dataKey(asset, timeRange), null);
            if (cached != null) {
                String source = preferences.getString(sourceKey(asset, timeRange), "CoinGecko");
                try {
                    coin = parseCachedCoin(cached, asset, timeRange, source);
                    message = null;
                } catch (JSONException invalidCache) {
                    preferences.edit()
                            .remove(dataKey(asset, timeRange))
                            .remove(updatedKey(asset, timeRange))
                            .remove(sourceKey(asset, timeRange))
                            .apply();
                    updatedAt = 0L;
                }
            }
        }

        private void requestScreenRefresh() {
            screenRefreshPending = true;
            if (visible && !loading && !destroyed) {
                screenRefreshPending = false;
                requestRefresh(true);
            }
        }

        private void schedulePeriodicRefresh() {
            handler.removeCallbacks(periodicRefresh);
            if (visible && !destroyed && refreshMode.intervalMs > 0) {
                handler.postDelayed(periodicRefresh, refreshMode.intervalMs);
            }
        }

        private void requestRefresh(boolean force) {
            if (!visible || destroyed || loading) {
                return;
            }
            long now = System.currentTimeMillis();
            if (!force && coin != null) {
                if ("screen".equals(refreshMode.key)
                        || now - updatedAt < refreshMode.intervalMs) {
                    return;
                }
            }

            loading = true;
            if (coin == null) {
                message = "Загрузка котировок…";
                drawWallpaper();
            }

            CoinPaperSettings.Asset requestedAsset = asset;
            CoinPaperSettings.TimeRange requestedRange = timeRange;
            int requestedVersion = configurationVersion;
            networkExecutor.execute(() -> {
                try {
                    Coin freshCoin = fetchCoin(requestedAsset, requestedRange);
                    long fetchedAt = System.currentTimeMillis();
                    preferences.edit()
                            .putString(dataKey(requestedAsset, requestedRange), freshCoin.response)
                            .putString(sourceKey(requestedAsset, requestedRange), freshCoin.source)
                            .putLong(updatedKey(requestedAsset, requestedRange), fetchedAt)
                            .apply();
                    handler.post(() -> {
                        if (destroyed) {
                            return;
                        }
                        loading = false;
                        if (screenRefreshPending) {
                            requestScreenRefresh();
                        }
                        if (requestedVersion == configurationVersion) {
                            coin = freshCoin;
                            updatedAt = fetchedAt;
                            message = null;
                            drawWallpaper();
                        } else {
                            requestRefresh(false);
                        }
                    });
                } catch (IOException | JSONException failure) {
                    handler.post(() -> {
                        if (destroyed) {
                            return;
                        }
                        loading = false;
                        if (screenRefreshPending) {
                            requestScreenRefresh();
                        }
                        if (requestedVersion == configurationVersion) {
                            if (coin == null) {
                                message = "Нет данных. Проверьте подключение к сети.";
                            }
                            drawWallpaper();
                        } else {
                            requestRefresh(false);
                        }
                    });
                }
            });
        }

        private void drawWallpaper() {
            if (width <= 0 || height <= 0 || destroyed) {
                return;
            }

            Canvas canvas = null;
            try {
                canvas = getSurfaceHolder().lockCanvas();
                if (canvas == null) {
                    return;
                }
                render(canvas);
            } catch (RuntimeException unavailableSurface) {
                return;
            } finally {
                if (canvas != null) {
                    try {
                        getSurfaceHolder().unlockCanvasAndPost(canvas);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        }

        private void render(Canvas canvas) {
            int background = coin == null ? BACKGROUND : coin.change >= 0 ? POSITIVE : NEGATIVE;
            int primary = coin == null ? 0xFFF4F7FF : 0xFFFFFFFF;
            int secondary = coin == null ? 0xFFAAB4CC : 0xCCFFFFFF;
            canvas.drawColor(background);
            float side = Math.max(dp(22), width * 0.055f);

            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            paint.setTextSize(dp(28));
            paint.setColor(primary);
            canvas.drawText(asset.symbol, side, dp(65), paint);

            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            paint.setTextSize(dp(12));
            paint.setColor(secondary);
            canvas.drawText("USD  •  " + timeRange.label, width - side, dp(62), paint);

            if (coin != null) {
                float nameY = Math.min(dp(145), height * 0.22f);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
                paint.setTextSize(Math.min(dp(44), height * 0.06f));
                paint.setColor(primary);
                canvas.drawText(asset.name, width / 2f, nameY, paint);

                paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                paint.setTextSize(dp(18));
                canvas.drawText(
                        String.format(Locale.US, "%+.2f%%", coin.change),
                        width / 2f,
                        nameY + dp(34),
                        paint
                );

                paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                paint.setTextSize(Math.min(dp(48), height * 0.055f));
                paint.setTextScaleX(1.2f);
                paint.setColor(0x99FFFFFF);
                canvas.drawText(formatPrice(coin.price), width / 2f, height * 0.30f, paint);
                paint.setTextScaleX(1f);

                float chartHeight = Math.min(height * 0.30f, dp(320));
                drawTrend(
                        canvas,
                        coin.trend,
                        0f,
                        (height - chartHeight) / 2f,
                        width,
                        chartHeight,
                        background
                );
            } else {
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                paint.setTextSize(dp(15));
                paint.setColor(secondary);
                canvas.drawText(message, width / 2f, height / 2f, paint);
            }

            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            paint.setTextSize(dp(11));
            paint.setColor(secondary);
            String footer = "CoinGecko / Coinbase";
            if (coin != null && updatedAt > 0) {
                String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(updatedAt));
                footer = "Обновлено " + time + "  •  " + coin.source;
            }
            canvas.drawText(footer, width / 2f, height * 0.30f + dp(24), paint);
        }

        private void drawTrend(
                Canvas canvas,
                double[] values,
                float left,
                float top,
                float availableWidth,
                float availableHeight,
                int background
        ) {
            if (values == null || values.length < 2) {
                return;
            }

            double minimum = Double.MAX_VALUE;
            double maximum = -Double.MAX_VALUE;
            int minimumIndex = 0;
            int maximumIndex = 0;
            for (int index = 0; index < values.length; index++) {
                if (values[index] < minimum) {
                    minimum = values[index];
                    minimumIndex = index;
                }
                if (values[index] > maximum) {
                    maximum = values[index];
                    maximumIndex = index;
                }
            }
            double range = maximum - minimum;
            boolean hasRange = range > 0;
            if (!hasRange) {
                range = Math.max(Math.abs(maximum), 1d);
            }

            chartPath.reset();
            for (int index = 0; index < values.length; index++) {
                float x = left + availableWidth * index / (values.length - 1f);
                float y = top + availableHeight
                        - (float) ((values[index] - minimum) / range) * availableHeight;
                if (index == 0) {
                    chartPath.moveTo(x, y);
                } else {
                    chartPath.lineTo(x, y);
                }
            }

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(0xFFFFFFFF);
            canvas.drawPath(chartPath, paint);
            paint.setStyle(Paint.Style.FILL);

            if (hasRange) {
                float maximumX = left + availableWidth * maximumIndex / (values.length - 1f);
                float minimumX = left + availableWidth * minimumIndex / (values.length - 1f);
                float minimumY = top + availableHeight;
                canvas.drawCircle(maximumX, top, dp(4), paint);
                canvas.drawCircle(minimumX, minimumY, dp(4), paint);

                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                paint.setTextSize(dp(12));
                paint.setColor(0xCCFFFFFF);
                drawChartLabel(
                        canvas,
                        "Макс. " + formatPrice(maximum),
                        maximumX,
                        top + dp(22),
                        left,
                        left + availableWidth,
                        background
                );
                drawChartLabel(
                        canvas,
                        "Мин. " + formatPrice(minimum),
                        minimumX,
                        minimumY - dp(12),
                        left,
                        left + availableWidth,
                        background
                );
            }
        }

        private void drawChartLabel(
                Canvas canvas,
                String label,
                float x,
                float y,
                float left,
                float right,
                int background
        ) {
            float halfWidth = paint.measureText(label) / 2f;
            float labelX = Math.max(
                    left + halfWidth + dp(8),
                    Math.min(x, right - halfWidth - dp(8))
            );
            Paint.FontMetrics metrics = paint.getFontMetrics();
            paint.setColor(background);
            canvas.drawRoundRect(
                    labelX - halfWidth - dp(5),
                    y + metrics.ascent - dp(3),
                    labelX + halfWidth + dp(5),
                    y + metrics.descent + dp(3),
                    dp(4),
                    dp(4),
                    paint
            );
            paint.setColor(0xCCFFFFFF);
            canvas.drawText(label, labelX, y, paint);
        }

        private float dp(float value) {
            return value * getResources().getDisplayMetrics().density;
        }
    }

    private static String dataKey(
            CoinPaperSettings.Asset asset,
            CoinPaperSettings.TimeRange range
    ) {
        return "data_" + asset.id + "_" + range.key;
    }

    private static String updatedKey(
            CoinPaperSettings.Asset asset,
            CoinPaperSettings.TimeRange range
    ) {
        return "updated_" + asset.id + "_" + range.key;
    }

    private static String sourceKey(
            CoinPaperSettings.Asset asset,
            CoinPaperSettings.TimeRange range
    ) {
        return "source_" + asset.id + "_" + range.key;
    }

    private static Coin fetchCoin(
            CoinPaperSettings.Asset asset,
            CoinPaperSettings.TimeRange range
    ) throws IOException, JSONException {
        try {
            String apiUrl = "https://api.coingecko.com/api/v3/coins/" + asset.id
                    + "/market_chart?vs_currency=usd&days=" + range.days;
            return parseCoinGecko(download(apiUrl), range, asset);
        } catch (IOException | JSONException primaryFailure) {
            try {
                String apiUrl = "https://api.exchange.coinbase.com/products/"
                        + asset.symbol + "-USD/candles?granularity=" + range.coinbaseGranularity;
                return parseCoinbase(download(apiUrl), range);
            } catch (IOException | JSONException backupFailure) {
                primaryFailure.addSuppressed(backupFailure);
                throw primaryFailure;
            }
        }
    }

    private static String download(String apiUrl) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(apiUrl).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("User-Agent", "CoinPaper/3.4 Android");

        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException(new URL(apiUrl).getHost() + " returned HTTP " + status);
            }
            InputStream stream = connection.getInputStream();
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            StringBuilder response = new StringBuilder();
            char[] buffer = new char[4096];
            int count;
            while ((count = reader.read(buffer)) != -1) {
                response.append(buffer, 0, count);
                if (response.length() > 1_000_000) {
                    throw new IOException("Response is too large");
                }
            }
            reader.close();
            stream.close();
            return response.toString();
        } finally {
            connection.disconnect();
        }
    }

    private static Coin parseCachedCoin(
            String response,
            CoinPaperSettings.Asset asset,
            CoinPaperSettings.TimeRange range,
            String source
    ) throws JSONException {
        if ("Coinbase".equals(source)) {
            return parseCoinbase(response, range);
        }
        return parseCoinGecko(response, range, asset);
    }

    private static Coin parseCoinGecko(
            String response,
            CoinPaperSettings.TimeRange range,
            CoinPaperSettings.Asset asset
    ) throws JSONException {
        JSONArray prices = new JSONObject(response).getJSONArray("prices");
        if (prices.length() < 2) {
            throw new JSONException("Not enough price points");
        }

        long latestTimestamp = prices.getJSONArray(prices.length() - 1).getLong(0);
        long cutoff = latestTimestamp - range.durationMs;
        double[] values = new double[prices.length()];
        int count = 0;
        for (int index = 0; index < prices.length(); index++) {
            JSONArray point = prices.getJSONArray(index);
            if (point.getLong(0) < cutoff) {
                continue;
            }
            double value = point.getDouble(1);
            if (!isFinite(value)) {
                throw new JSONException("Invalid price");
            }
            values[count++] = value;
        }
        return createCoin(values, count, "CoinGecko", response);
    }

    private static Coin parseCoinbase(
            String response,
            CoinPaperSettings.TimeRange range
    ) throws JSONException {
        JSONArray candles = new JSONArray(response);
        if (candles.length() < 2) {
            throw new JSONException("Not enough price points");
        }

        double[][] points = new double[candles.length()][2];
        for (int index = 0; index < candles.length(); index++) {
            JSONArray candle = candles.getJSONArray(index);
            points[index][0] = candle.getLong(0);
            points[index][1] = candle.getDouble(4);
        }
        Arrays.sort(points, Comparator.comparingDouble(point -> point[0]));

        long latestTimestamp = (long) points[points.length - 1][0] * 1000L;
        long cutoff = latestTimestamp - range.durationMs;
        double[] values = new double[points.length];
        int count = 0;
        for (double[] point : points) {
            long timestamp = (long) point[0] * 1000L;
            if (timestamp < cutoff) {
                continue;
            }
            if (!isFinite(point[1])) {
                throw new JSONException("Invalid price");
            }
            values[count++] = point[1];
        }
        return createCoin(values, count, "Coinbase", response);
    }

    private static Coin createCoin(
            double[] values,
            int count,
            String source,
            String response
    ) throws JSONException {
        if (count < 2 || values[0] == 0d) {
            throw new JSONException("Incomplete price history");
        }

        double[] trend = Arrays.copyOf(values, count);
        double price = trend[count - 1];
        double change = (price - trend[0]) / trend[0] * 100d;
        return new Coin(price, change, trend, source, response);
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static String formatPrice(double price) {
        if (price >= 1000) {
            return String.format(Locale.US, "$%,.0f", price);
        }
        return String.format(Locale.US, "$%,.2f", price);
    }

    private static final class Coin {
        final double price;
        final double change;
        final double[] trend;
        final String source;
        final String response;

        Coin(double price, double change, double[] trend, String source, String response) {
            this.price = price;
            this.change = change;
            this.trend = trend;
            this.source = source;
            this.response = response;
        }
    }
}
