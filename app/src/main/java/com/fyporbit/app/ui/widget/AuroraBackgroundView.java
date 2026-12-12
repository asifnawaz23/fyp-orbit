package com.fyporbit.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.fyporbit.app.R;

/**
 * Animated "aurora" behind every screen: four large soft colour lights (violet, pink, cyan, indigo)
 * drifting slowly on Lissajous paths over the base colour. SecureActivity places it under each layout.
 * <p>
 * Optimisation: the four RadialGradient shaders are built once per size (never in onDraw); each frame
 * only moves the canvas origin. Frames are capped at ~30 fps, the loop stops when the view is hidden or
 * detached, and with system animations off the aurora is drawn once, still.
 */
public class AuroraBackgroundView extends View {

    private static final long FRAME_MS = 50L;            // ~20 fps is plenty for a 20-40 s drift
    private static final int BLOBS = 4;
    // per blob: x-speed, y-speed, phase, radius as a share of the larger screen side
    private static final float[] SPEED_X = {0.00028f, 0.00020f, 0.00032f, 0.00016f};   // ~20-40 s cycles
    private static final float[] SPEED_Y = {0.00022f, 0.00030f, 0.00018f, 0.00026f};
    private static final float[] PHASE = {0f, 2.1f, 4.2f, 5.3f};
    private static final float[] RADIUS = {0.62f, 0.55f, 0.50f, 0.58f};
    // resting centre (share of width / height) and how far each blob wanders
    private static final float[] HOME_X = {0.15f, 0.90f, 0.20f, 0.85f};
    private static final float[] HOME_Y = {0.10f, 0.30f, 0.80f, 0.95f};
    private static final float WANDER = 0.22f;

    private final int baseColor;
    private final int[] colors = new int[BLOBS];
    private final Paint[] paints = new Paint[BLOBS];
    private final float[] radius = new float[BLOBS];
    private final boolean animate;
    private final long start = SystemClock.uptimeMillis();
    private boolean running;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            invalidate();
            postDelayed(this, FRAME_MS);
        }
    };

    public AuroraBackgroundView(Context context) {
        this(context, null);
    }

    public AuroraBackgroundView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        baseColor = ContextCompat.getColor(context, R.color.space_900);
        colors[0] = ContextCompat.getColor(context, R.color.aurora_1);
        colors[1] = ContextCompat.getColor(context, R.color.aurora_2);
        colors[2] = ContextCompat.getColor(context, R.color.aurora_3);
        colors[3] = ContextCompat.getColor(context, R.color.aurora_4);
        for (int i = 0; i < BLOBS; i++) paints[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
        // still on modest phones: a full-screen moving gradient is the most expensive thing to draw
        animate = MotionPrefs.animationsEnabled(context) && !MotionPrefs.lite(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        // A still aurora is drawn once into a GPU layer and then reused as one texture every frame,
        // instead of re-filling four screen-sized gradients while the page scrolls.
        if (!animate) setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float big = Math.max(w, h);
        for (int i = 0; i < BLOBS; i++) {
            radius[i] = big * RADIUS[i];
            int c = colors[i];
            int clear = Color.argb(0, Color.red(c), Color.green(c), Color.blue(c));
            // centred on (0,0): onDraw moves the canvas instead of rebuilding the shader
            paints[i].setShader(new RadialGradient(0, 0, radius[i], new int[]{c, clear}, null, Shader.TileMode.CLAMP));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(baseColor);
        float w = getWidth();
        float h = getHeight();
        long t = animate ? SystemClock.uptimeMillis() - start : 0L;
        for (int i = 0; i < BLOBS; i++) {
            float x = w * (HOME_X[i] + WANDER * (float) Math.sin(t * SPEED_X[i] + PHASE[i]));
            float y = h * (HOME_Y[i] + WANDER * (float) Math.cos(t * SPEED_Y[i] + PHASE[i]));
            canvas.save();
            canvas.translate(x, y);
            canvas.drawCircle(0, 0, radius[i], paints[i]);
            canvas.restore();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateLoop();
    }

    /** Runs the frame loop only while the screen is on top and animations are allowed. */
    private void updateLoop() {
        boolean shouldRun = animate && isAttachedToWindow() && getWindowVisibility() == VISIBLE;
        if (shouldRun == running) return;
        running = shouldRun;
        removeCallbacks(tick);
        if (running) post(tick);
    }
}
