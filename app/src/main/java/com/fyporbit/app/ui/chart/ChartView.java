package com.fyporbit.app.ui.chart;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;

import com.fyporbit.app.ui.widget.MotionPrefs;

/**
 * Base class for FYP Orbit charts (Template Method pattern).
 * It owns the shared behaviour — grow-in animation when data changes, respecting "remove animations",
 * and a spoken summary for TalkBack — while each subclass only draws its own shape in {@link #drawChart}.
 * Charts always show their numbers as text as well, so colour is never the only signal.
 */
public abstract class ChartView extends View {

    protected final float density;
    private float progress = 1f;
    private ValueAnimator animator;

    protected ChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /** Subclasses draw the chart; {@code progress} goes 0 → 1 during the entry animation. */
    protected abstract void drawChart(Canvas canvas, float progress);

    /** One sentence describing the data, read out by TalkBack. */
    protected abstract String describe();

    /** Call after changing data: re-animates and refreshes the accessibility text. */
    protected final void onDataChanged() {
        setContentDescription(describe());
        if (animator != null) animator.cancel();
        if (!MotionPrefs.animationsEnabled(getContext()) || !isAttachedToWindow()) {
            progress = 1f;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(900);
        animator.setInterpolator(new DecelerateInterpolator(1.8f));
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected final void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawChart(canvas, progress);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }

    protected float dp(float value) {
        return value * density;
    }
}
