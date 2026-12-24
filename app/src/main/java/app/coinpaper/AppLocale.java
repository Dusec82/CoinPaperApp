package app.coinpaper;

import android.app.LocaleManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

final class AppLocale {
    static final String SYSTEM = "system";
    static final String RUSSIAN = "ru";
    static final String ENGLISH = "en";

    private AppLocale() {
    }

    static String current(Context context) {
        if (Build.VERSION.SDK_INT >= 33) {
            LocaleManager manager = context.getSystemService(LocaleManager.class);
            LocaleList locales = manager != null
                    ? manager.getApplicationLocales()
                    : LocaleList.getEmptyLocaleList();
            if (locales.isEmpty()) {
                return SYSTEM;
            }
            return normalize(locales.get(0).getLanguage());
        }
        String saved = context.getSharedPreferences(
                CoinPaperSettings.PREFERENCES,
                Context.MODE_PRIVATE
        ).getString(CoinPaperSettings.KEY_LANGUAGE, SYSTEM);
        return normalize(saved);
    }

    static void set(Context context, String language) {
        String normalized = normalize(language);
        context.getSharedPreferences(CoinPaperSettings.PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putString(CoinPaperSettings.KEY_LANGUAGE, normalized)
                .apply();
        if (Build.VERSION.SDK_INT >= 33) {
            LocaleManager manager = context.getSystemService(LocaleManager.class);
            if (manager != null) {
                manager.setApplicationLocales(SYSTEM.equals(normalized)
                        ? LocaleList.getEmptyLocaleList()
                        : LocaleList.forLanguageTags(normalized));
            }
        }
    }

    static Context wrap(Context base) {
        String language = current(base);
        if (SYSTEM.equals(language)) {
            return base;
        }
        Locale locale = new Locale(language);
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(locale);
        configuration.setLayoutDirection(locale);
        return base.createConfigurationContext(configuration);
    }

    private static String normalize(String language) {
        if (RUSSIAN.equals(language) || ENGLISH.equals(language)) {
            return language;
        }
        return SYSTEM;
    }
}
