package com.fyporbit.app.ui.widget;

import android.content.Context;
import android.provider.Settings;

/** Respects the phone's "Remove animations" accessibility setting. */
public final class MotionPrefs {

    private MotionPrefs() {
    }

    public static boolean animationsEnabled(Context context) {
        float scale = Settings.Global.getFloat(context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        return scale > 0f;
    }
}
