package app.coinpaper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.text.format.DateUtils;
import android.view.SurfaceHolder;

import org.json.JSONException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CoinPaperWallpaperService extends WallpaperService {
    private final Set<CoinPaperEngine> engines = new HashSet<>();

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLocale.wrap(newBase));
    }

    @Override
    public Engine onCreateEngine() {
        CoinPaperEngine engine = new CoinPaperEngine();
        engines.add(engine);
        return engine;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        for (CoinPaperEngine engine : new ArrayList<>(engines)) {
            engine.onAppLocaleChanged();
        }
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
        private final Path chartFillPath = new Path();
        private final Path backgroundPath = new Path();
        private final SharedPreferences preferences = getSharedPreferences(
                CoinPaperSettings.PREFERENCES,
                MODE_PRIVATE
        );

        private CoinPaperSettings.Asset asset = CoinPaperSettings.ASSETS[0];
        private CoinPaperSettings.TimeRange timeRange = CoinPaperSettings.RANGES[2];
        private CoinPaperSettings.RefreshMode refreshMode = CoinPaperSettings.REFRESH_MODES[2];
        private QuoteParser.Coin coin;
        private int width;
        private int height;
        private float contentScale = 1f;
        private String chartStyle = CoinPaperSettings.CHART_STYLE_LINE;
        private String backgroundStyle = CoinPaperSettings.BACKGROUND_RESIN;
        private int configurationVersion;
        private long updatedAt;
        private volatile boolean visible;
        private boolean loading;
        private volatile boolean destroyed;
        private volatile boolean networkCancelled;
        private volatile HttpURLConnection activeConnection;
        private boolean screenRefreshPending;
        private boolean lastRefreshFailed;
        private String message;
        private Context localizedContext = AppLocale.wrap(CoinPaperWallpaperService.this);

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
            localizedContext = AppLocale.wrap(CoinPaperWallpaperService.this);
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
            if (!isVisible) {
                cancelActiveConnection();
            }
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
            cancelActiveConnection();
            handler.removeCallbacks(periodicRefresh);
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onDestroy() {
            destroyed = true;
            visible = false;
            cancelActiveConnection();
            preferences.unregisterOnSharedPreferenceChangeListener(this);
            engines.remove(this);
            unregisterReceiver(screenReceiver);
            handler.removeCallbacksAndMessages(null);
            networkExecutor.shutdownNow();
            super.onDestroy();
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
            if (CoinPaperSettings.KEY_LANGUAGE.equals(key)) {
                onAppLocaleChanged();
                return;
            }
            if (CoinPaperSettings.KEY_REFRESH.equals(key)) {
                refreshMode = CoinPaperSettings.refreshByKey(
                        preferences.getString(CoinPaperSettings.KEY_REFRESH, "15m")
                );
                screenRefreshPending = false;
                schedulePeriodicRefresh();
                requestRefresh(false);
                return;
            }
            if (CoinPaperSettings.KEY_CHART_STYLE.equals(key)) {
                chartStyle = CoinPaperSettings.chartStyleByKey(
                        preferences.getString(
                                CoinPaperSettings.KEY_CHART_STYLE,
                                CoinPaperSettings.CHART_STYLE_LINE
                        )
                );
                drawWallpaper();
                return;
            }
            if (CoinPaperSettings.KEY_BACKGROUND.equals(key)) {
                backgroundStyle = CoinPaperSettings.backgroundByKey(
                        preferences.getString(
                                CoinPaperSettings.KEY_BACKGROUND,
                                CoinPaperSettings.BACKGROUND_RESIN
                        )
                );
                drawWallpaper();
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

        void onAppLocaleChanged() {
            if (destroyed) {
                return;
            }
            localizedContext = AppLocale.wrap(CoinPaperWallpaperService.this);
            loadConfiguration();
            drawWallpaper();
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
            chartStyle = CoinPaperSettings.chartStyleByKey(
                    preferences.getString(
                            CoinPaperSettings.KEY_CHART_STYLE,
                            CoinPaperSettings.CHART_STYLE_LINE
                    )
            );
            backgroundStyle = CoinPaperSettings.backgroundByKey(
                    preferences.getString(
                            CoinPaperSettings.KEY_BACKGROUND,
                            CoinPaperSettings.BACKGROUND_RESIN
                    )
            );
            coin = null;
            lastRefreshFailed = false;
            message = appText(R.string.loading_quotes);
            updatedAt = preferences.getLong(updatedKey(asset, timeRange), 0L);
            String cached = preferences.getString(dataKey(asset, timeRange), null);
            if (cached != null) {
                String source = preferences.getString(sourceKey(asset, timeRange), "CoinGecko");
                try {
                    coin = QuoteParser.parseCachedCoin(cached, timeRange, source);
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
            networkCancelled = false;
            if (coin == null) {
                message = appText(R.string.loading_quotes);
                drawWallpaper();
            }

            CoinPaperSettings.Asset requestedAsset = asset;
            CoinPaperSettings.TimeRange requestedRange = timeRange;
            int requestedVersion = configurationVersion;
            networkExecutor.execute(() -> {
                try {
                    QuoteParser.Coin freshCoin = fetchCoin(requestedAsset, requestedRange);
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
                            lastRefreshFailed = false;
                            message = null;
                            drawWallpaper();
                        } else {
                            requestRefresh(false);
                        }
                    });
                } catch (CancellationException cancelled) {
                    handler.post(() -> {
                        if (destroyed) {
                            return;
                        }
                        loading = false;
                        if (!visible) {
                            return;
                        }
                        if (screenRefreshPending) {
                            requestScreenRefresh();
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
                            lastRefreshFailed = true;
                            if (coin == null) {
                                message = appText(R.string.no_data);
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
            contentScale = Math.min(1f, height / dp(600));
            drawBackground(canvas, background);
            float side = Math.max(dp(22), width * 0.055f);
            float contentWidth = width - side * 2f;
            float topY = Math.max(dp(65), height * 0.14f);
            float topTextWidth = (contentWidth - dp(16)) / 2f;
            paint.setTextScaleX(1f);

            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            paint.setTextSize(fitTextSize(asset.symbol, scaledDp(28), topTextWidth));
            paint.setColor(primary);
            canvas.drawText(asset.symbol, side, topY, paint);

            String rangeLabel = appText(
                    R.string.range_label_format,
                    appText(timeRange.labelRes)
            );
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            paint.setTextSize(fitTextSize(rangeLabel, scaledDp(12), topTextWidth));
            paint.setColor(secondary);
            canvas.drawText(rangeLabel, width - side, topY - scaledDp(3), paint);

            float priceY = height * 0.30f;
            float footerY = priceY + scaledDp(24);
            if (coin != null) {
                float nameY = Math.max(height * 0.20f, topY + scaledDp(48));
                priceY = Math.max(priceY, nameY + scaledDp(82));
                footerY = priceY + scaledDp(24);

                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
                paint.setTextSize(fitTextSize(
                        asset.name,
                        Math.min(scaledDp(44), height * 0.06f),
                        contentWidth
                ));
                paint.setColor(primary);
                canvas.drawText(asset.name, width / 2f, nameY, paint);

                String change = appText(R.string.change_format, coin.change);
                paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                paint.setTextSize(fitTextSize(change, scaledDp(18), contentWidth));
                canvas.drawText(change, width / 2f, nameY + scaledDp(34), paint);

                String price = formatPrice(coin.price);
                paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                paint.setTextScaleX(1.2f);
                paint.setTextSize(fitTextSize(
                        price,
                        Math.min(scaledDp(48), height * 0.055f),
                        contentWidth
                ));
                paint.setColor(0x99FFFFFF);
                canvas.drawText(price, width / 2f, priceY, paint);
                paint.setTextScaleX(1f);

                float desiredChartHeight = Math.min(height * 0.30f, scaledDp(320));
                float chartTop = Math.max(
                        (height - desiredChartHeight) / 2f,
                        footerY + scaledDp(28)
                );
                float bottomInset = Math.max(scaledDp(64), height * 0.10f);
                float availableHeight = Math.max(0f, height - bottomInset - chartTop);
                float chartHeight = Math.min(desiredChartHeight, availableHeight);
                drawTrend(
                        canvas,
                        coin.trend,
                        0f,
                        chartTop,
                        width,
                        chartHeight,
                        background
                );
            } else {
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                paint.setTextSize(fitTextSize(message, scaledDp(15), contentWidth));
                paint.setColor(secondary);
                canvas.drawText(message, width / 2f, height / 2f, paint);
            }

            String footer = appText(R.string.data_sources_footer);
            if (coin != null && updatedAt > 0) {
                int timeFormat = DateUtils.isToday(updatedAt)
                        ? R.string.time_format
                        : R.string.date_time_format;
                Locale locale = localizedContext.getResources().getConfiguration().locale;
                String time = new SimpleDateFormat(
                        appText(timeFormat),
                        locale != null ? locale : Locale.getDefault()
                ).format(new Date(updatedAt));
                footer = appText(
                        lastRefreshFailed
                                ? R.string.footer_cached_format
                                : R.string.footer_format,
                        time,
                        coin.source
                );
            }
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            paint.setTextSize(fitTextSize(footer, scaledDp(11), contentWidth));
            paint.setColor(secondary);
            canvas.drawText(footer, width / 2f, footerY, paint);
        }

        private void drawBackground(Canvas canvas, int background) {
            paint.setShader(null);
            paint.setColor(0xFFFFFFFF);
            paint.setStyle(Paint.Style.FILL);
            if (CoinPaperSettings.BACKGROUND_FLAT.equals(backgroundStyle)) {
                canvas.drawColor(background);
                return;
            }

            int light = mix(background, 0xFFFFFFFF, 0.20f);
            int dark = mix(background, 0xFF000000, 0.34f);
            paint.setShader(new LinearGradient(
                    0f,
                    0f,
                    width,
                    height,
                    new int[]{light, background, dark},
                    new float[]{0f, 0.48f, 1f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRect(0f, 0f, width, height, paint);
            paint.setShader(null);

            if (CoinPaperSettings.BACKGROUND_RESIN.equals(backgroundStyle)) {
                drawResinFlows(canvas, background);
            }
            drawDiagonalReflection(canvas);
            drawGlint(
                    canvas,
                    width * 0.12f,
                    height * 0.05f,
                    Math.max(width, height) * 0.62f,
                    CoinPaperSettings.BACKGROUND_GLASS.equals(backgroundStyle)
                            ? 0x42FFFFFF
                            : 0x30FFFFFF,
                    1.35f,
                    0.72f
            );
            drawGlint(
                    canvas,
                    width * 0.90f,
                    height * 0.82f,
                    Math.max(width, height) * 0.46f,
                    0x10FFFFFF,
                    1.1f,
                    0.65f
            );
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawResinFlows(Canvas canvas, int background) {
            backgroundPath.reset();
            backgroundPath.moveTo(-width * 0.15f, height * 0.16f);
            backgroundPath.cubicTo(
                    width * 0.22f,
                    height * 0.01f,
                    width * 0.57f,
                    height * 0.48f,
                    width * 1.15f,
                    height * 0.22f
            );
            backgroundPath.lineTo(width * 1.15f, height * 0.39f);
            backgroundPath.cubicTo(
                    width * 0.60f,
                    height * 0.64f,
                    width * 0.25f,
                    height * 0.19f,
                    -width * 0.15f,
                    height * 0.36f
            );
            backgroundPath.close();
            paint.setColor(0x13FFFFFF);
            canvas.drawPath(backgroundPath, paint);

            backgroundPath.reset();
            backgroundPath.moveTo(-width * 0.12f, height * 0.64f);
            backgroundPath.cubicTo(
                    width * 0.26f,
                    height * 0.43f,
                    width * 0.62f,
                    height * 0.96f,
                    width * 1.12f,
                    height * 0.65f
            );
            backgroundPath.lineTo(width * 1.12f, height * 0.85f);
            backgroundPath.cubicTo(
                    width * 0.63f,
                    height * 1.12f,
                    width * 0.25f,
                    height * 0.64f,
                    -width * 0.12f,
                    height * 0.84f
            );
            backgroundPath.close();
            paint.setColor(withAlpha(mix(background, 0xFF000000, 0.65f), 0x24));
            canvas.drawPath(backgroundPath, paint);

            backgroundPath.reset();
            backgroundPath.moveTo(-width * 0.08f, height * 0.20f);
            backgroundPath.cubicTo(
                    width * 0.25f,
                    height * 0.07f,
                    width * 0.56f,
                    height * 0.51f,
                    width * 1.08f,
                    height * 0.27f
            );
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(scaledDp(2));
            paint.setColor(0x1AFFFFFF);
            canvas.drawPath(backgroundPath, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawDiagonalReflection(Canvas canvas) {
            backgroundPath.reset();
            backgroundPath.moveTo(-width * 0.12f, 0f);
            backgroundPath.lineTo(width * 0.43f, 0f);
            backgroundPath.lineTo(width * 0.04f, height);
            backgroundPath.lineTo(-width * 0.38f, height);
            backgroundPath.close();
            paint.setColor(0xFFFFFFFF);
            paint.setShader(new LinearGradient(
                    0f,
                    0f,
                    width * 0.55f,
                    height,
                    new int[]{0x24FFFFFF, 0x0AFFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawPath(backgroundPath, paint);
            paint.setShader(null);
        }

        private void drawGlint(
                Canvas canvas,
                float centerX,
                float centerY,
                float radius,
                int color,
                float scaleX,
                float scaleY
        ) {
            canvas.save();
            canvas.scale(scaleX, scaleY, centerX, centerY);
            paint.setColor(0xFFFFFFFF);
            paint.setShader(new RadialGradient(
                    centerX,
                    centerY,
                    radius,
                    new int[]{color, withAlpha(color, 0)},
                    new float[]{0f, 1f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawCircle(centerX, centerY, radius, paint);
            canvas.restore();
            paint.setShader(null);
        }

        private int mix(int from, int to, float amount) {
            int red = Math.round(android.graphics.Color.red(from)
                    + (android.graphics.Color.red(to) - android.graphics.Color.red(from)) * amount);
            int green = Math.round(android.graphics.Color.green(from)
                    + (android.graphics.Color.green(to) - android.graphics.Color.green(from)) * amount);
            int blue = Math.round(android.graphics.Color.blue(from)
                    + (android.graphics.Color.blue(to) - android.graphics.Color.blue(from)) * amount);
            return android.graphics.Color.rgb(red, green, blue);
        }

        private int withAlpha(int color, int alpha) {
            return (color & 0x00FFFFFF) | (alpha << 24);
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
            if (values == null || values.length < 2 || availableWidth <= 0f || availableHeight <= 0f) {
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

            if (CoinPaperSettings.CHART_STYLE_FILLED.equals(chartStyle)) {
                chartFillPath.set(chartPath);
                chartFillPath.lineTo(left + availableWidth, top + availableHeight);
                chartFillPath.lineTo(left, top + availableHeight);
                chartFillPath.close();
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFFFFFF);
                paint.setShader(new LinearGradient(
                        left,
                        top,
                        left,
                        top + availableHeight,
                        new int[]{0x66FFFFFF, 0x38FFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawPath(chartFillPath, paint);
                paint.setShader(null);
            }

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            if (CoinPaperSettings.CHART_STYLE_GLOW.equals(chartStyle)) {
                paint.setStrokeWidth(scaledDp(22));
                paint.setColor(0x0AFFFFFF);
                canvas.drawPath(chartPath, paint);
                paint.setStrokeWidth(scaledDp(12));
                paint.setColor(0x12FFFFFF);
                canvas.drawPath(chartPath, paint);
                paint.setStrokeWidth(scaledDp(6));
                paint.setColor(0x1FFFFFFF);
                canvas.drawPath(chartPath, paint);
            }
            paint.setStrokeWidth(scaledDp(3));
            paint.setColor(0xFFFFFFFF);
            canvas.drawPath(chartPath, paint);
            paint.setStyle(Paint.Style.FILL);

            if (hasRange) {
                float maximumX = left + availableWidth * maximumIndex / (values.length - 1f);
                float minimumX = left + availableWidth * minimumIndex / (values.length - 1f);
                float minimumY = top + availableHeight;
                canvas.drawCircle(maximumX, top, scaledDp(4), paint);
                canvas.drawCircle(minimumX, minimumY, scaledDp(4), paint);

                String maximumLabel = appText(R.string.maximum_label, formatPrice(maximum));
                String minimumLabel = appText(R.string.minimum_label, formatPrice(minimum));
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                float labelWidth = availableWidth - scaledDp(16);
                float labelSize = Math.min(
                        fitTextSize(maximumLabel, scaledDp(12), labelWidth),
                        fitTextSize(minimumLabel, scaledDp(12), labelWidth)
                );
                paint.setTextSize(labelSize);
                float maximumLabelY = top + scaledDp(22);
                float minimumLabelY = minimumY - scaledDp(12);
                float maximumLabelX = chartLabelX(maximumLabel, maximumX, left, left + availableWidth);
                float minimumLabelX = chartLabelX(minimumLabel, minimumX, left, left + availableWidth);
                if (!labelsOverlap(
                        maximumLabel,
                        maximumLabelX,
                        maximumLabelY,
                        minimumLabel,
                        minimumLabelX,
                        minimumLabelY
                )) {
                    drawChartLabel(
                            canvas,
                            maximumLabel,
                            maximumLabelX,
                            maximumLabelY,
                            left,
                            left + availableWidth,
                            background
                    );
                    drawChartLabel(
                            canvas,
                            minimumLabel,
                            minimumLabelX,
                            minimumLabelY,
                            left,
                            left + availableWidth,
                            background
                    );
                }
            }
        }

        private boolean labelsOverlap(
                String maximumLabel,
                float maximumX,
                float maximumY,
                String minimumLabel,
                float minimumX,
                float minimumY
        ) {
            float maximumHalfWidth = paint.measureText(maximumLabel) / 2f + scaledDp(5);
            float minimumHalfWidth = paint.measureText(minimumLabel) / 2f + scaledDp(5);
            Paint.FontMetrics metrics = paint.getFontMetrics();
            boolean horizontalOverlap = Math.abs(maximumX - minimumX)
                    < maximumHalfWidth + minimumHalfWidth;
            boolean verticalOverlap = maximumY + metrics.descent + scaledDp(3)
                    > minimumY + metrics.ascent - scaledDp(3);
            return horizontalOverlap && verticalOverlap;
        }

        private float chartLabelX(String label, float x, float left, float right) {
            float halfWidth = paint.measureText(label) / 2f;
            return Math.max(
                    left + halfWidth + scaledDp(8),
                    Math.min(x, right - halfWidth - scaledDp(8))
            );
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
            float labelX = chartLabelX(label, x, left, right);
            Paint.FontMetrics metrics = paint.getFontMetrics();
            paint.setColor(background);
            canvas.drawRoundRect(
                    labelX - halfWidth - scaledDp(5),
                    y + metrics.ascent - scaledDp(3),
                    labelX + halfWidth + scaledDp(5),
                    y + metrics.descent + scaledDp(3),
                    scaledDp(4),
                    scaledDp(4),
                    paint
            );
            paint.setColor(0xCCFFFFFF);
            canvas.drawText(label, labelX, y, paint);
        }

        private void cancelActiveConnection() {
            networkCancelled = true;
            HttpURLConnection connection = activeConnection;
            if (connection != null) {
                connection.disconnect();
            }
        }

        private QuoteParser.Coin fetchCoin(
                CoinPaperSettings.Asset asset,
                CoinPaperSettings.TimeRange range
        ) throws IOException, JSONException {
            try {
                String apiUrl = "https://api.coingecko.com/api/v3/coins/" + asset.id
                        + "/market_chart?vs_currency=usd&days=" + range.days;
                return QuoteParser.parseCoinGecko(download(apiUrl), range);
            } catch (IOException | JSONException primaryFailure) {
                if (networkCancelled || Thread.currentThread().isInterrupted()) {
                    throw new CancellationException();
                }
                try {
                    String apiUrl = "https://api.exchange.coinbase.com/products/"
                            + asset.symbol + "-USD/candles?granularity=" + range.coinbaseGranularity;
                    if ("30d".equals(range.key)) {
                        long endMillis = System.currentTimeMillis();
                        SimpleDateFormat timestamp = new SimpleDateFormat(
                                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                                Locale.US
                        );
                        timestamp.setTimeZone(TimeZone.getTimeZone("UTC"));
                        apiUrl += "&start=" + timestamp.format(new Date(endMillis - range.durationMs))
                                + "&end=" + timestamp.format(new Date(endMillis));
                    }
                    return QuoteParser.parseCoinbase(download(apiUrl), range);
                } catch (IOException | JSONException backupFailure) {
                    if (networkCancelled || Thread.currentThread().isInterrupted()) {
                        throw new CancellationException();
                    }
                    primaryFailure.addSuppressed(backupFailure);
                    throw primaryFailure;
                }
            }
        }

        private String download(String apiUrl) throws IOException {
            if (networkCancelled || Thread.currentThread().isInterrupted()) {
                throw new CancellationException();
            }
            HttpURLConnection connection = (HttpURLConnection) new URL(apiUrl).openConnection();
            activeConnection = connection;
            try {
                if (networkCancelled) {
                    throw new CancellationException();
                }
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty(
                        "User-Agent",
                        "CoinPaper/" + BuildConfig.VERSION_NAME + " Android"
                );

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
                if (activeConnection == connection) {
                    activeConnection = null;
                }
            }
        }

        private String appText(int resourceId) {
            return localizedContext.getString(resourceId);
        }

        private String appText(int resourceId, Object... args) {
            return localizedContext.getString(resourceId, args);
        }

        private float fitTextSize(String text, float desiredSize, float availableWidth) {
            paint.setTextSize(desiredSize);
            float textWidth = paint.measureText(text);
            if (textWidth > availableWidth && textWidth > 0f) {
                return desiredSize * availableWidth / textWidth;
            }
            return desiredSize;
        }

        private float scaledDp(float value) {
            return dp(value) * contentScale;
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

    private static String formatPrice(double price) {
        if (price >= 1000) {
            return String.format(Locale.US, "$%,.0f", price);
        }
        return String.format(Locale.US, "$%,.2f", price);
    }
}
