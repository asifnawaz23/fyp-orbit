package com.fyporbit.app.ui.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.fyporbit.app.R;

import java.util.Random;

/**
 * The FYP Orbit hero: a 3D ring of particles circling a student, with the eight FYP stages written
 * around it like a dial (Group → Proposal → … → Archive). Meaning: the student is at the centre and
 * the whole project journey orbits around them. Inspired by particle-ring edtech designs.
 *
 * 3D: every particle has an angle, radius and height; the ring slowly spins and is tilted toward the
 * viewer, then projected with perspective (nearer = bigger and brighter).
 *
 * Code optimisation (Java lab topic): nothing is allocated inside onDraw. Particles are pre-computed
 * once into primitive arrays, and drawn in a handful of size/alpha "buckets" with one drawPoints()
 * call per bucket instead of ~1400 separate drawCircle() calls.
 */
public class OrbitView extends View {

    public static final String[] STAGES = {
            "GROUP", "PROPOSAL", "REVIEW", "SUPERVISOR", "TASKS", "MEETINGS", "DEFENSE", "ARCHIVE"};

    /** Pre-built "1 GROUP"… strings: no string concatenation in onDraw (code optimisation). */
    private static final String[] LABELS = new String[STAGES.length];

    static {
        for (int i = 0; i < STAGES.length; i++) LABELS[i] = (i + 1) + " " + STAGES[i];
    }

    private static final int BUCKETS = 6;
    private static final float FOCAL = 3.0f;

    // particle model (pre-computed, never reallocated)
    private final float[] angle;
    private final float[] radius;
    private final float[] height;
    private final float[] speed;
    private final byte[] tone;            // 0 = base colour, 1 = accent, 2 = second accent
    // per-frame projected points, split into buckets for batched drawPoints()
    private static final int TONES = 3;
    private final float[][] bucketPoints = new float[BUCKETS * TONES][];
    private final int[] bucketCount = new int[BUCKETS * TONES];

    private final Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int particleColor;
    private final int[] toneColor = new int[TONES];
    private final float density;
    private final float centerYFraction;
    private final float centerXFraction;
    private final float scale;
    private final boolean showStages;
    @Nullable private final Drawable student;
    private final long startTime = SystemClock.uptimeMillis();
    private final boolean animate;
    private int activeStage = -1;

    private float cx;
    private float cy;
    private float ringRadius;

    public OrbitView(Context context) {
        this(context, null);
    }

    public OrbitView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.OrbitView);
        centerYFraction = a.getFloat(R.styleable.OrbitView_orbitCenterY, 0.5f);
        centerXFraction = a.getFloat(R.styleable.OrbitView_orbitCenterX, 0.5f);
        scale = a.getFloat(R.styleable.OrbitView_orbitScale, 1f);
        boolean showStudent = a.getBoolean(R.styleable.OrbitView_showStudent, true);
        showStages = a.getBoolean(R.styleable.OrbitView_showStages, true);
        int count = a.getInt(R.styleable.OrbitView_particleCount, 1400);
        if (MotionPrefs.lite(context)) count = Math.max(300, count / 3);   // modest phones: fewer particles
        frameDelay = MotionPrefs.lite(context) ? 50L : 0L;
        // cache the ring as a GPU texture: while it holds still (scrolling) frames reuse it instead of
        // re-rendering hundreds of round points
        if (MotionPrefs.lite(context)) setLayerType(LAYER_TYPE_HARDWARE, null);
        a.recycle();

        particleColor = ContextCompat.getColor(context, R.color.particle);
        toneColor[1] = ContextCompat.getColor(context, R.color.particle_accent);
        toneColor[2] = ContextCompat.getColor(context, R.color.particle_accent2);
        student = showStudent ? ContextCompat.getDrawable(context, R.drawable.ic_student) : null;

        angle = new float[count];
        radius = new float[count];
        height = new float[count];
        speed = new float[count];
        tone = new byte[count];
        Random r = new Random(7); // fixed seed: same "galaxy" every time, no jumps on resize
        for (int i = 0; i < count; i++) {
            angle[i] = (float) (r.nextFloat() * Math.PI * 2);
            // a soft-edged annulus: most particles near the middle of the ring band
            float g = (float) (r.nextGaussian() * 0.13);
            radius[i] = Math.max(0.55f, Math.min(1.15f, 0.84f + g));
            height[i] = (float) (r.nextGaussian() * 0.05);
            speed[i] = 0.08f + r.nextFloat() * 0.06f;
            float pick = r.nextFloat();
            tone[i] = (byte) (pick < 0.22f ? 1 : pick < 0.38f ? 2 : 0);   // ~22% pink, ~16% cyan
        }
        for (int b = 0; b < BUCKETS * TONES; b++) bucketPoints[b] = new float[count * 2];

        pointPaint.setStrokeCap(Paint.Cap.ROUND);
        labelPaint.setTypeface(Typeface.MONOSPACE);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(9.5f * density);
        labelPaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        activePaint.set(labelPaint);
        activePaint.setColor(ContextCompat.getColor(context, R.color.orbit_cyan));
        activePaint.setFakeBoldText(true);

        animate = MotionPrefs.animationsEnabled(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // decorative
    }

    /** Highlights the stage the student is in (0..7), or -1 for none. */
    public void setActiveStage(int stage) {
        activeStage = stage;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cx = w * centerXFraction;
        cy = h * centerYFraction;
        ringRadius = Math.min(w * 0.36f, h * 0.40f) * scale;
    }

    private long frameDelay;
    private final android.graphics.Rect visible = new android.graphics.Rect();
    private boolean parked;
    /** Scrolled back into view: start drawing again. */
    private long lastScroll;
    private final android.view.ViewTreeObserver.OnScrollChangedListener onScroll = () -> {
        lastScroll = android.os.SystemClock.uptimeMillis();
        if (parked && getLocalVisibleRect(visible)) {
            parked = false;
            invalidate();
        }
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnScrollChangedListener(onScroll);
        if (animate) postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnScrollChangedListener(onScroll);
        super.onDetachedFromWindow();
    }

    /** Next frame only while some of the ring is on screen (no work when scrolled away). */
    private void scheduleNextFrame() {
        if (!animate || !isShown()) return;
        if (!getLocalVisibleRect(visible)) {
            parked = true;
            return;
        }
        // while the page is being scrolled the orbit holds still, so scrolling gets the GPU
        long sinceScroll = android.os.SystemClock.uptimeMillis() - lastScroll;
        if (sinceScroll < 350) postInvalidateDelayed(350 - sinceScroll);
        else if (frameDelay > 0) postInvalidateDelayed(frameDelay);
        else postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (ringRadius <= 0) return;
        float t = animate ? (SystemClock.uptimeMillis() - startTime) / 1000f : 4f;
        double tilt = Math.toRadians(42 + 6 * Math.sin(t * 0.25));
        float cosT = (float) Math.cos(tilt);
        float sinT = (float) Math.sin(tilt);

        for (int b = 0; b < BUCKETS * TONES; b++) bucketCount[b] = 0;
        int n = angle.length;
        for (int i = 0; i < n; i++) {
            float th = angle[i] + speed[i] * t;
            float x = (float) Math.cos(th) * radius[i];
            float y = (float) Math.sin(th) * radius[i];
            float z = height[i];
            // tilt the ring around the X axis → (y', z')
            float y2 = y * cosT - z * sinT;
            float z2 = y * sinT + z * cosT;
            float p = FOCAL / (FOCAL - z2);              // perspective factor
            int bucket = Math.max(0, Math.min(BUCKETS - 1, (int) ((p - 0.78f) / 0.09f)));
            int slot = tone[i] * BUCKETS + bucket;
            int k = bucketCount[slot];
            bucketPoints[slot][k] = cx + x * ringRadius * p;
            bucketPoints[slot][k + 1] = cy + y2 * ringRadius * p;
            bucketCount[slot] = k + 2;
        }

        // student in the middle (drawn between far and near halves would need sorting; the student
        // sits inside the ring's hole, so drawing it first keeps the near particles in front)
        if (student != null) {
            int s = (int) (ringRadius * 0.62f);
            student.setBounds((int) (cx - s / 2f), (int) (cy - s * 0.62f), (int) (cx + s / 2f), (int) (cy + s * 0.38f));
            student.draw(canvas);
        }

        for (int slot = 0; slot < BUCKETS * TONES; slot++) {
            if (bucketCount[slot] == 0) continue;
            int bucket = slot % BUCKETS;
            int toneIndex = slot / BUCKETS;
            pointPaint.setColor(toneIndex == 0 ? particleColor : toneColor[toneIndex]);
            pointPaint.setAlpha(110 + bucket * 25);
            pointPaint.setStrokeWidth((0.7f + bucket * 0.2f) * density);
            canvas.drawPoints(bucketPoints[slot], 0, bucketCount[slot], pointPaint);
        }

        if (showStages) drawStages(canvas, cosT);
        scheduleNextFrame();
    }

    /** Stage names around the ring like the numbers on a dial. */
    private void drawStages(Canvas canvas, float cosT) {
        float r = ringRadius * 1.28f;
        for (int i = 0; i < STAGES.length; i++) {
            double a = -Math.PI / 2 + i * (Math.PI * 2 / STAGES.length);
            float x = cx + (float) Math.cos(a) * r;
            float y = cy + (float) Math.sin(a) * r * Math.max(0.55f, cosT + 0.25f) + 3 * density;
            Paint p = i == activeStage ? activePaint : labelPaint;
            String label = LABELS[i];
            float half = p.measureText(label) / 2f + 4 * density;
            x = Math.max(half, Math.min(getWidth() - half, x)); // never cut a label at the edge
            canvas.drawText(label, x, y, p);
        }
    }
}
