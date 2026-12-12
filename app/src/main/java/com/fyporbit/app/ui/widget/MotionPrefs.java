package com.fyporbit.app.ui.widget;

import android.content.Context;
import android.provider.Settings;

/** Respects the phone's "Remove animations" accessibility setting. */
public final class MotionPrefs {

    private MotionPrefs() {
    }

    private static Boolean lite;

    /**
     * "Lite motion" for modest phones (Android 9 or older, or ≤ 4 GB RAM): the aurora stays still and
     * the orbit uses fewer particles at 30 fps, so scrolling stays smooth. Decided once per process.
     */
    public static boolean lite(Context context) {
        if (lite == null) {
            android.app.ActivityManager am = context.getSystemService(android.app.ActivityManager.class);
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            if (am != null) am.getMemoryInfo(mi);
            boolean lowRam = am != null && (am.isLowRamDevice() || mi.totalMem <= 4_500_000_000L);
            lite = lowRam || android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P;
        }
        return lite;
    }

    public static boolean animationsEnabled(Context context) {
        float scale = Settings.Global.getFloat(context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        return scale > 0f;
    }
}
