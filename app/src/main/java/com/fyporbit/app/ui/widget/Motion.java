package com.fyporbit.app.ui.widget;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Shader;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.ColorInt;

import com.fyporbit.app.R;

/**
 * Reusable motion for every screen. Each effect checks {@link MotionPrefs} first, so a user who turned
 * animations off in Android settings gets a calm, static app (accessibility).
 */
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

    /** Soft rise + fade + scale for cards appearing one after another (index sets the delay). */
    public static void riseIn(View view, int index) {
        if (!MotionPrefs.animationsEnabled(view.getContext())) return;
        float d = view.getResources().getDisplayMetrics().density;
        view.setAlpha(0f);
        view.setTranslationY(28 * d);
        view.setScaleX(0.96f);
        view.setScaleY(0.96f);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(Math.min(index, 8) * 70L).setDuration(520)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    /** Bouncy "pop" for a success badge or a number that just changed. */
    public static void pop(View view) {
        if (!MotionPrefs.animationsEnabled(view.getContext())) return;
        view.setScaleX(0.7f);
        view.setScaleY(0.7f);
        view.animate().scaleX(1f).scaleY(1f).setDuration(480)
                .setInterpolator(new OvershootInterpolator(3f)).start();
    }

    /** Horizontal shake that tells the user the form has a problem. */
    public static void shake(View view) {
        if (!MotionPrefs.animationsEnabled(view.getContext())) return;
        float d = view.getResources().getDisplayMetrics().density;
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0, 14 * d, -12 * d, 9 * d, -6 * d, 3 * d, 0)
                .setDuration(450).start();
    }

    /** Paints a TextView's letters with a two-colour brand gradient (static). */
    public static void gradientText(TextView text, int startColor, int endColor) {
        text.post(() -> {
            float width = text.getPaint().measureText(text.getText().toString());
            text.getPaint().setShader(new LinearGradient(0, 0, width, text.getTextSize(),
                    new int[]{startColor, endColor}, null, Shader.TileMode.CLAMP));
            text.invalidate();
        });
    }

    /**
     * Living gradient text: the brand colours flow slowly through the letters. The shader is built once;
     * each frame only shifts its matrix. The animator stops when the view leaves the screen.
     */
    public static void flowingGradientText(TextView text, @ColorInt int... colors) {
        text.post(() -> {
            float width = Math.max(1f, text.getWidth());
            LinearGradient shader = new LinearGradient(0, 0, width, 0, colors, null, Shader.TileMode.MIRROR);
            text.getPaint().setShader(shader);
            text.invalidate();
            // modest phones keep the gradient but not the endless redraw
            if (!MotionPrefs.animationsEnabled(text.getContext()) || MotionPrefs.lite(text.getContext())) return;
            Matrix matrix = new Matrix();
            ValueAnimator flow = ValueAnimator.ofFloat(0f, 2f * width);
            flow.setDuration(5200);
            flow.setRepeatCount(ValueAnimator.INFINITE);
            flow.setInterpolator(new LinearInterpolator());
            flow.addUpdateListener(a -> {
                matrix.setTranslate((float) a.getAnimatedValue(), 0);
                shader.setLocalMatrix(matrix);
                text.invalidate();
            });
            View.OnAttachStateChangeListener lifecycle = new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                    if (!flow.isStarted()) flow.start();
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    flow.cancel();
                }
            };
            Object previous = text.getTag(R.id.tag_flow);              // called again (new text): replace
            if (previous instanceof Object[]) {
                ((ValueAnimator) ((Object[]) previous)[0]).cancel();
                text.removeOnAttachStateChangeListener((View.OnAttachStateChangeListener) ((Object[]) previous)[1]);
            }
            text.setTag(R.id.tag_flow, new Object[]{flow, lifecycle});
            text.addOnAttachStateChangeListener(lifecycle);
            if (text.isAttachedToWindow()) flow.start();
        });
    }

    /** Gives every Button inside {@code root} a springy press (shrink on touch, overshoot on release). */
    public static void makePressable(View root) {
        if (root instanceof Button) {
            pressable(root);
        } else if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) makePressable(g.getChildAt(i));
        }
    }

    /**
     * Springy press feedback with a light haptic tick. Returns false from the listener, so the normal
     * click (and accessibility click) still happens; only the visual scale is added.
     */
    @SuppressLint("ClickableViewAccessibility")
    public static void pressable(View view) {
        if (view.getTag(R.id.tag_pressable) != null || !MotionPrefs.animationsEnabled(view.getContext())) return;
        view.setTag(R.id.tag_pressable, Boolean.TRUE);
        view.setOnTouchListener((v, ev) -> {
            if (!v.isEnabled()) return false;
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(110)
                            .setInterpolator(new DecelerateInterpolator()).start();
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(380)
                            .setInterpolator(new OvershootInterpolator(4f)).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }
}
