package app.coinpaper;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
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
import android.widget.Toast;

public final class MainActivity extends Activity {
    private SharedPreferences preferences;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLocale.wrap(newBase));
    }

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

        TextView title = text(getString(R.string.app_name), 36, Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setGravity(Gravity.CENTER);
        content.addView(title);

        TextView subtitle = text(getString(R.string.settings_subtitle), 17, 0xFFAAB4CC);
        subtitle.setGravity(Gravity.CENTER);
        addWithTopMargin(content, subtitle, 8);

        TextView languageLabel = text(getString(R.string.language_label), 12, 0xFF8994AC);
        addWithTopMargin(content, languageLabel, 20);

        String[] languageNames = getResources().getStringArray(R.array.language_names);
        String[] languages = {AppLocale.SYSTEM, AppLocale.RUSSIAN, AppLocale.ENGLISH};
        String currentLanguage = AppLocale.current(this);
        int selectedLanguage = 0;
        for (int index = 0; index < languages.length; index++) {
            if (languages[index].equals(currentLanguage)) {
                selectedLanguage = index;
            }
        }
        Spinner languageSpinner = spinner(languageNames);
        languageSpinner.setSelection(selectedLanguage);
        addWithTopMargin(content, languageSpinner, 4);
        languageSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!languages[position].equals(AppLocale.current(MainActivity.this))) {
                    AppLocale.set(MainActivity.this, languages[position]);
                    recreate();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        TextView assetLabel = text(getString(R.string.asset_label), 12, 0xFF8994AC);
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

        TextView rangeLabel = text(getString(R.string.range_label), 12, 0xFF8994AC);
        addWithTopMargin(content, rangeLabel, 20);

        String[] rangeNames = getResources().getStringArray(R.array.range_names);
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

        TextView chartStyleLabel = text(getString(R.string.chart_style_label), 12, 0xFF8994AC);
        addWithTopMargin(content, chartStyleLabel, 20);

        String[] chartStyleNames = getResources().getStringArray(R.array.chart_style_names);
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

        TextView backgroundLabel = text(getString(R.string.background_label), 12, 0xFF8994AC);
        addWithTopMargin(content, backgroundLabel, 20);

        String[] backgroundNames = getResources().getStringArray(R.array.background_names);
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

        TextView refreshLabel = text(getString(R.string.refresh_label), 12, 0xFF8994AC);
        addWithTopMargin(content, refreshLabel, 20);

        String[] refreshNames = getResources().getStringArray(R.array.refresh_names);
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
                getString(R.string.appearance_description),
                14,
                0xFFD9E0EF
        );
        appearance.setGravity(Gravity.CENTER);
        appearance.setLineSpacing(0, 1.2f);
        addWithTopMargin(content, appearance, 24);

        Button install = new Button(this);
        install.setText(getString(R.string.install_wallpaper));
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
                getString(R.string.efficiency_description),
                12,
                0xFF8994AC
        );
        efficiency.setGravity(Gravity.CENTER);
        efficiency.setLineSpacing(0, 1.2f);
        addWithTopMargin(content, efficiency, 18);

        TextView version = text(
                getString(R.string.version_format, BuildConfig.VERSION_NAME),
                12,
                0xFF8994AC
        );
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
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
            } catch (ActivityNotFoundException alsoUnavailable) {
                Toast.makeText(
                        this,
                        R.string.wallpaper_unavailable,
                        Toast.LENGTH_LONG
                ).show();
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
