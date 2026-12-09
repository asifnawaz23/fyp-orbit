package com.fyporbit.app.ui.viva;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Practice scores stay on this phone only (SharedPreferences, per user): viva practice is personal,
 * nobody else needs to see a weak first attempt.
 */
final class VivaHistory {

    private static final int KEEP = 8;
    private final SharedPreferences prefs;
    private final String key;

    VivaHistory(Context c, String uid) {
        prefs = c.getSharedPreferences("viva_history", Context.MODE_PRIVATE);
        key = "scores_" + uid;
    }

    List<Integer> scores() {
        List<Integer> out = new ArrayList<>();
        String raw = prefs.getString(key, "");
        if (raw == null || raw.isEmpty()) return out;
        for (String s : raw.split(",")) {
            try {
                out.add(Integer.parseInt(s.trim()));
            } catch (NumberFormatException ignored) {
                // a damaged entry is skipped, never crashes the screen
            }
        }
        return out;
    }

    int sessions() {
        return prefs.getInt(key + "_count", 0);
    }

    void add(int score) {
        List<Integer> s = scores();
        s.add(score);
        while (s.size() > KEEP) s.remove(0);
        StringBuilder b = new StringBuilder();
        for (int v : s) b.append(b.length() == 0 ? "" : ",").append(v);
        prefs.edit().putString(key, b.toString()).putInt(key + "_count", sessions() + 1).apply();
    }
}
