package com.fyporbit.app.ui.widget;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.content.ContextCompat;

import com.fyporbit.app.R;

import java.util.Random;

/**
 * A one-shot confetti burst laid over the whole screen for success moments (group created, proposal
 * approved, task approved, QR check-in…). It removes itself after ~2 s.
 * <p>
 * Optimisation: all particle state lives in pre-allocated float arrays; onDraw only reads them, so a
 * frame allocates nothing. Touches pass through (the view is not clickable). With animations off,
 * {@link #celebrate} does nothing.
 */
public class ConfettiView extends View {

    private static final int COUNT = 140;
    private static final long LIFE_MS = 2200L;
    private static final float GRAVITY = 1400f;          // px / s² (scaled by density)

    private final float[] x = new float[COUNT];
    private final float[] y = new float[COUNT];
    private final float[] vx = new float[COUNT];
    private final float[] vy = new float[COUNT];
    private final float[] rot = new float[COUNT];
    private final float[] spin = new float[COUNT];
    private final float[] size = new float[COUNT];
    private final int[] color = new int[COUNT];
    private final boolean[] round = new boolean[COUNT];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private long startedAt;
    private long lastFrame;

    /** Shows a burst on top of the current screen (no-op when animations are disabled). */
    public static void celebrate(Activity activity) {
        if (activity == null || activity.isFinishing() || !MotionPrefs.animationsEnabled(activity)) return;
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        ConfettiView v = new ConfettiView(activity);
        decor.addView(v, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    ConfettiView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        int[] palette = {
                ContextCompat.getColor(context, R.color.tile_a1), ContextCompat.getColor(context, R.color.tile_a2),
                ContextCompat.getColor(context, R.color.tile_b1), ContextCompat.getColor(context, R.color.tile_c1),
                ContextCompat.getColor(context, R.color.tile_d1), ContextCompat.getColor(context, R.color.tile_e2)};
        Random r = new Random();
        for (int i = 0; i < COUNT; i++) {
            color[i] = palette[i % palette.length];
            round[i] = r.nextInt(3) == 0;
            size[i] = (5 + r.nextFloat() * 6) * density;
            double angle = Math.toRadians(-90 + (r.nextFloat() - 0.5f) * 110);   // a fan pointing up
            float speed = (900 + r.nextFloat() * 900) * density / 2.6f;
            vx[i] = (float) (Math.cos(angle) * speed);
            vy[i] = (float) (Math.sin(angle) * speed);
            rot[i] = r.nextFloat() * 360f;
            spin[i] = (r.nextFloat() - 0.5f) * 720f;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        for (int i = 0; i < COUNT; i++) {          // burst from just below the middle of the screen
            x[i] = w / 2f;
            y[i] = h * 0.62f;
        }
        startedAt = SystemClock.uptimeMillis();
        lastFrame = startedAt;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        float age = (now - startedAt) / (float) LIFE_MS;
        if (age >= 1f) {
            post(() -> {
                if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
            });
            return;
        }
        int alpha = (int) (255 * Math.min(1f, (1f - age) * 2.5f));   // fade during the last 40%
        float g = GRAVITY * density / 2.6f;
        for (int i = 0; i < COUNT; i++) {
            vy[i] += g * dt;
            vx[i] *= 0.992f;                                           // a little air drag
            x[i] += vx[i] * dt;
            y[i] += vy[i] * dt;
            rot[i] += spin[i] * dt;
            paint.setColor(color[i]);
            paint.setAlpha(alpha);
            if (round[i]) {
                canvas.drawCircle(x[i], y[i], size[i] / 2f, paint);
            } else {
                canvas.save();
                canvas.rotate(rot[i], x[i], y[i]);
                canvas.drawRect(x[i] - size[i] / 2f, y[i] - size[i] / 4f, x[i] + size[i] / 2f, y[i] + size[i] / 4f, paint);
                canvas.restore();
            }
        }
        postInvalidateOnAnimation();
    }
}
