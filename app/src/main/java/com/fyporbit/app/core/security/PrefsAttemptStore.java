package com.fyporbit.app.core.security;

import android.content.Context;
import android.content.SharedPreferences;

/** Keeps limiter counters in private app storage so closing the app does not reset the lock. */
public class PrefsAttemptStore implements AttemptStore {

    private static final String FILE = "fyp_orbit_login_guard";
    private static final String KEY_FAILURES = "failures";
    private static final String KEY_LOCK_COUNT = "lock_count";
    private static final String KEY_LOCKED_UNTIL = "locked_until";

    private final SharedPreferences prefs;

    public PrefsAttemptStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    @Override
    public int getFailures() {
        return prefs.getInt(KEY_FAILURES, 0);
    }

    @Override
    public int getLockCount() {
        return prefs.getInt(KEY_LOCK_COUNT, 0);
    }

    @Override
    public long getLockedUntil() {
        return prefs.getLong(KEY_LOCKED_UNTIL, 0L);
    }

    @Override
    public void save(int failures, int lockCount, long lockedUntil) {
        prefs.edit()
                .putInt(KEY_FAILURES, failures)
                .putInt(KEY_LOCK_COUNT, lockCount)
                .putLong(KEY_LOCKED_UNTIL, lockedUntil)
                .apply();
    }
}
