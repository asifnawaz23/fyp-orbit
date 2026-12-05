package com.fyporbit.app.ui.widget;

import android.animation.ObjectAnimator;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

/** Reusable entrance / feedback animations shared by every screen. */
public final class Motion {

    private Motion() {
    }

    /** 3D "fly in": the view rises and flips down from a tilted position. */
    public static void flyIn(View view, long delayMs) {
        if (!MotionPrefs.animationsEnabled(view.getContext())) return;
        float density = view.getResources().getDisplayMetrics().density;
        view.setCameraDistance(9000 * density);
        view.setAlpha(0f);
        view.setTranslationY(48 * density);
        view.setRotationX(24f);
        view.animate().alpha(1f).translationY(0f).rotationX(0f)
                .setStartDelay(delayMs).setDuration(700)
                .setInterpolator(new DecelerateInterpolator(2.2f)).start();
    }

    /** Horizontal shake that tells the user the form has a problem. */
    public static void shake(View view) {
        if (!MotionPrefs.animationsEnabled(view.getContext())) return;
        float d = view.getResources().getDisplayMetrics().density;
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0, 14 * d, -12 * d, 9 * d, -6 * d, 3 * d, 0)
                .setDuration(450).start();
    }

    /** Paints a TextView's letters with the brand gradient. */
    public static void gradientText(TextView text, int startColor, int endColor) {
        text.post(() -> {
            float width = text.getPaint().measureText(text.getText().toString());
            text.getPaint().setShader(new LinearGradient(0, 0, width, text.getTextSize(),
                    new int[]{startColor, endColor}, null, Shader.TileMode.CLAMP));
            text.invalidate();
        });
    }
}
