package com.h.browser;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.h.browser.data.Prefs;
import com.h.browser.i18n.L;

public class HApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setCompatVectorFromResourcesEnabled(true);
        Prefs.init(this);
        applyLocale();
        L.init(this);
        registerActivityLifecycleCallbacks(new SimpleLifecycle() {
            @Override
            public void onActivityResumed(Activity activity) {
                L.localize(activity.getWindow().getDecorView());
            }
        });
        com.h.browser.privacy.PrivacyStats.init(this);
        com.h.browser.net.WebViewProxy.apply();
        com.h.browser.ui.Glass.migrate();
        com.h.browser.ui.MenuDefs.migrateLegacy();
        Prefs.migrateUi();
        com.h.browser.userscript.CustomTheme.init(this);
        com.h.browser.theme.ThemeStore.init(this);
        int mode = Prefs.get().getInt("theme_mode", 0);
        if (mode == 0 && Prefs.darkSchedule()) {
            // 定时深色：启动时按当前时刻决定，运行中不轮询，避免无谓重建
            mode = Prefs.inDarkWindow() ? 2 : 1;
        }
        AppCompatDelegate.setDefaultNightMode(mode == 1 ? AppCompatDelegate.MODE_NIGHT_NO
                : mode == 2 ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    /** 把设置里的语言偏好同步给 AppCompat（Android 13+ 走系统 per-app language）。 */
    public static void applyLocale() {
        String language = Prefs.get().getString("language", "system");
        LocaleListCompat locales;
        if ("zh".equals(language)) {
            locales = LocaleListCompat.forLanguageTags("zh-CN");
        } else if ("en".equals(language)) {
            locales = LocaleListCompat.forLanguageTags("en");
        } else {
            locales = LocaleListCompat.getEmptyLocaleList();
        }
        AppCompatDelegate.setApplicationLocales(locales);
    }

    private abstract static class SimpleLifecycle implements ActivityLifecycleCallbacks {
        @Override
        public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        }

        @Override
        public void onActivityStarted(Activity activity) {
        }

        @Override
        public void onActivityResumed(Activity activity) {
        }

        @Override
        public void onActivityPaused(Activity activity) {
        }

        @Override
        public void onActivityStopped(Activity activity) {
        }

        @Override
        public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
        }

        @Override
        public void onActivityDestroyed(Activity activity) {
        }
    }
}
