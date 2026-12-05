package com.fyporbit.app.ui.common;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/** Light / Dark / System theme choice, remembered on this phone and applied app-wide. */
public final class ThemePrefs {

    public enum Mode {
        SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, "◐ System"),
        LIGHT(AppCompatDelegate.MODE_NIGHT_NO, "☀ Light"),
        DARK(AppCompatDelegate.MODE_NIGHT_YES, "☾ Dark");

        final int nightMode;
        public final String label;

        Mode(int nightMode, String label) {
            this.nightMode = nightMode;
            this.label = label;
        }

        public Mode next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private static final String FILE = "fyp_orbit_ui";
    private static final String KEY = "theme_mode";

    private ThemePrefs() {
    }

    public static Mode get(Context c) {
        SharedPreferences p = c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
        try {
            return Mode.valueOf(p.getString(KEY, Mode.SYSTEM.name()));
        } catch (IllegalArgumentException e) {
            return Mode.SYSTEM;
        }
    }

    /** Called once from Application.onCreate. */
    public static void apply(Context c) {
        AppCompatDelegate.setDefaultNightMode(get(c).nightMode);
    }

    /** Switches to the next mode; open screens are recreated by AppCompat. */
    public static Mode cycle(Context c) {
        Mode next = get(c).next();
        c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit().putString(KEY, next.name()).apply();
        AppCompatDelegate.setDefaultNightMode(next.nightMode);
        return next;
    }
}
