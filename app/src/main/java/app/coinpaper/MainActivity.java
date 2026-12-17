package app.coinpaper;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private SharedPreferences preferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = getSharedPreferences(CoinPaperSettings.PREFERENCES, MODE_PRIVATE);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(28), dp(36), dp(28), dp(36));
        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        TextView title = text("CoinPaper", 36, Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setGravity(Gravity.CENTER);
        content.addView(title);

        TextView subtitle = text("Криптовалютные живые обои", 17, 0xFFAAB4CC);
        subtitle.setGravity(Gravity.CENTER);
        addWithTopMargin(content, subtitle, 8);

        TextView assetLabel = text("АКТИВ", 12, 0xFF8994AC);
        addWithTopMargin(content, assetLabel, 30);

        String[] assetNames = new String[CoinPaperSettings.ASSETS.length];
        int selectedAsset = 0;
        String savedAsset = preferences.getString(CoinPaperSettings.KEY_ASSET, "bitcoin");
        for (int index = 0; index < CoinPaperSettings.ASSETS.length; index++) {
            CoinPaperSettings.Asset asset = CoinPaperSettings.ASSETS[index];
            assetNames[index] = asset.name + " (" + asset.symbol + ")";
            if (asset.id.equals(savedAsset)) {
                selectedAsset = index;
            }
        }
        Spinner assetSpinner = spinner(assetNames);
        assetSpinner.setSelection(selectedAsset);
        addWithTopMargin(content, assetSpinner, 4);
        assetSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                savePreference(CoinPaperSettings.KEY_ASSET, CoinPaperSettings.ASSETS[position].id);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        TextView rangeLabel = text("МАСШТАБ ГРАФИКА", 12, 0xFF8994AC);
        addWithTopMargin(content, rangeLabel, 20);

        String[] rangeNames = {"Час", "Сутки", "Неделя", "Месяц"};
        int selectedRange = 2;
        String savedRange = preferences.getString(CoinPaperSettings.KEY_RANGE, "7d");
        for (int index = 0; index < CoinPaperSettings.RANGES.length; index++) {
            if (CoinPaperSettings.RANGES[index].key.equals(savedRange)) {
                selectedRange = index;
            }
        }
        Spinner rangeSpinner = spinner(rangeNames);
        rangeSpinner.setSelection(selectedRange);
        addWithTopMargin(content, rangeSpinner, 4);
        rangeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                savePreference(CoinPaperSettings.KEY_RANGE, CoinPaperSettings.RANGES[position].key);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        TextView chartStyleLabel = text("СТИЛЬ ГРАФИКА", 12, 0xFF8994AC);
        addWithTopMargin(content, chartStyleLabel, 20);

        String[] chartStyleNames = {"Линия", "Растворение", "Свечение"};
        String[] chartStyles = {
                CoinPaperSettings.CHART_STYLE_LINE,
                CoinPaperSettings.CHART_STYLE_FILLED,
                CoinPaperSettings.CHART_STYLE_GLOW
        };
        String savedChartStyle = CoinPaperSettings.chartStyleByKey(
                preferences.getString(
                        CoinPaperSettings.KEY_CHART_STYLE,
                        CoinPaperSettings.CHART_STYLE_LINE
                )
        );
        int selectedChartStyle = 0;
        for (int index = 0; index < chartStyles.length; index++) {
            if (chartStyles[index].equals(savedChartStyle)) {
                selectedChartStyle = index;
            }
        }
        Spinner chartStyleSpinner = spinner(chartStyleNames);
        chartStyleSpinner.setSelection(selectedChartStyle);
        addWithTopMargin(content, chartStyleSpinner, 4);
        chartStyleSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                savePreference(CoinPaperSettings.KEY_CHART_STYLE, chartStyles[position]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        TextView backgroundLabel = text("СТИЛЬ ФОНА", 12, 0xFF8994AC);
        addWithTopMargin(content, backgroundLabel, 20);

        String[] backgroundNames = {"Обычный", "Стекло", "Смола"};
        String[] backgrounds = {
                CoinPaperSettings.BACKGROUND_FLAT,
                CoinPaperSettings.BACKGROUND_GLASS,
                CoinPaperSettings.BACKGROUND_RESIN
        };
        String savedBackground = CoinPaperSettings.backgroundByKey(
                preferences.getString(
                        CoinPaperSettings.KEY_BACKGROUND,
                        CoinPaperSettings.BACKGROUND_RESIN
                )
        );
        int selectedBackground = 2;
        for (int index = 0; index < backgrounds.length; index++) {
            if (backgrounds[index].equals(savedBackground)) {
                selectedBackground = index;
            }
        }
        Spinner backgroundSpinner = spinner(backgroundNames);
        backgroundSpinner.setSelection(selectedBackground);
        addWithTopMargin(content, backgroundSpinner, 4);
        backgroundSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                savePreference(CoinPaperSettings.KEY_BACKGROUND, backgrounds[position]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        TextView refreshLabel = text("ОБНОВЛЕНИЕ ИНФОРМАЦИИ", 12, 0xFF8994AC);
        addWithTopMargin(content, refreshLabel, 20);

        String[] refreshNames = {
                "Каждую минуту",
                "Каждые 5 минут",
                "Каждые 15 минут",
                "При активации экрана"
        };
        int selectedRefresh = 2;
        String savedRefresh = preferences.getString(CoinPaperSettings.KEY_REFRESH, "15m");
        for (int index = 0; index < CoinPaperSettings.REFRESH_MODES.length; index++) {
            if (CoinPaperSettings.REFRESH_MODES[index].key.equals(savedRefresh)) {
                selectedRefresh = index;
            }
        }
        Spinner refreshSpinner = spinner(refreshNames);
        refreshSpinner.setSelection(selectedRefresh);
        addWithTopMargin(content, refreshSpinner, 4);
        refreshSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                savePreference(CoinPaperSettings.KEY_REFRESH, CoinPaperSettings.REFRESH_MODES[position].key);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        TextView appearance = text(
                "Зелёный фон при росте, красный при падении.\nБелый график во всю ширину экрана.\nСтатичные эффекты без анимации.",
                14,
                0xFFD9E0EF
        );
        appearance.setGravity(Gravity.CENTER);
        appearance.setLineSpacing(0, 1.2f);
        addWithTopMargin(content, appearance, 24);

        Button install = new Button(this);
        install.setText("Установить живые обои");
        install.setTextSize(16);
        install.setAllCaps(false);
        install.setOnClickListener(view -> openWallpaperPicker());
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        buttonParams.topMargin = dp(24);
        content.addView(install, buttonParams);

        TextView efficiency = text(
                "Обновление только при видимых обоях.\nПоследние котировки доступны без сети.\nИсточники данных: CoinGecko и Coinbase.",
                12,
                0xFF8994AC
        );
        efficiency.setGravity(Gravity.CENTER);
        efficiency.setLineSpacing(0, 1.2f);
        addWithTopMargin(content, efficiency, 18);

        TextView version = text("Версия " + BuildConfig.VERSION_NAME, 12, 0xFF8994AC);
        version.setGravity(Gravity.CENTER);
        addWithTopMargin(content, version, 16);

        setContentView(scrollView);
    }

    private Spinner spinner(String[] items) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                items
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        return spinner;
    }

    private void savePreference(String key, String value) {
        if (!value.equals(preferences.getString(key, null))) {
            preferences.edit().putString(key, value).apply();
        }
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private void addWithTopMargin(LinearLayout parent, View view, int marginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = dp(marginDp);
        parent.addView(view, params);
    }

    private void openWallpaperPicker() {
        Intent intent = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
        intent.putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                new ComponentName(this, CoinPaperWallpaperService.class)
        );
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException unavailable) {
            startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
