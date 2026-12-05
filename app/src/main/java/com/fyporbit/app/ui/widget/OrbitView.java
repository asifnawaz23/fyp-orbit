package com.fyporbit.app.ui.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;

import java.util.Random;

/**
 * Animated 3D "orbit" background drawn with Canvas: a twinkling starfield, a glowing core and
 * planets travelling on tilted elliptical orbits. Each planet's 3D position is projected with
 * perspective, so planets grow, brighten and pass in front of / behind the core.
 *
 * No images or libraries are used; everything is plain Java maths. Animation stops while the view
 * is detached and is replaced by a still frame when the phone has animations turned off.
 */
public class OrbitView extends View {

    /** One orbit and its planet. Small inner class = data + behaviour kept together. */
    private static final class Orbit {
        final float radiusFraction;     // orbit radius as a fraction of the system size
        final float inclinationDeg;     // tilt away from the viewer (3D depth)
        final float screenAngleDeg;     // rotation of the ellipse on screen
        final float speed;              // radians per second
        final float phase;
        final float planetSize;         // dp
        final int color;

        Orbit(float radiusFraction, float inclinationDeg, float screenAngleDeg, float speed,
              float phase, float planetSize, int color) {
            this.radiusFraction = radiusFraction;
            this.inclinationDeg = inclinationDeg;
            this.screenAngleDeg = screenAngleDeg;
            this.speed = speed;
            this.phase = phase;
            this.planetSize = planetSize;
            this.color = color;
        }
    }

    private static final int STAR_COUNT = 90;
    private static final float FOCAL = 3.2f;

    private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint planetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ringRect = new RectF();

    private final float[] starX = new float[STAR_COUNT];
    private final float[] starY = new float[STAR_COUNT];
    private final float[] starR = new float[STAR_COUNT];
    private final float[] starPhase = new float[STAR_COUNT];

    // Per-frame planet scratch arrays (no allocation inside onDraw).
    private final Orbit[] orbits;
    private final float[] px;
    private final float[] py;
    private final float[] pz;

    private final float density;
    private float centerYFraction;
    private float systemScale;
    private boolean animate;
    private final long startTime = SystemClock.uptimeMillis();

    private float cx;
    private float cy;
    private float systemRadius;

    public OrbitView(Context context) {
        this(context, null);
    }

    public OrbitView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;

        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.OrbitView);
        centerYFraction = a.getFloat(R.styleable.OrbitView_orbitCenterY, 0.22f);
        systemScale = a.getFloat(R.styleable.OrbitView_orbitScale, 1f);
        a.recycle();

        int cyan = context.getColor(R.color.orbit_cyan);
        int violet = context.getColor(R.color.orbit_violet);
        int amber = context.getColor(R.color.orbit_amber);
        int pink = context.getColor(R.color.orbit_pink);
        orbits = new Orbit[]{
                new Orbit(0.42f, 68f, -18f, 0.90f, 0.0f, 5f, cyan),
                new Orbit(0.66f, 72f, 12f, 0.55f, 2.1f, 7f, violet),
                new Orbit(0.90f, 76f, -6f, 0.34f, 4.0f, 6f, amber),
                new Orbit(1.12f, 80f, 24f, 0.22f, 1.2f, 4f, pink),
        };
        px = new float[orbits.length];
        py = new float[orbits.length];
        pz = new float[orbits.length];

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(1.2f * density);
        starPaint.setColor(Color.WHITE);

        Random random = new Random(42); // fixed seed: stars stay in place when the keyboard resizes the view
        for (int i = 0; i < STAR_COUNT; i++) {
            starX[i] = random.nextFloat();
            starY[i] = random.nextFloat();
            starR[i] = (0.4f + random.nextFloat() * 1.3f);
            starPhase[i] = random.nextFloat() * 6.28f;
        }
        animate = MotionPrefs.animationsEnabled(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // decorative only
    }

    public void setCenterYFraction(float fraction) {
        centerYFraction = fraction;
        recomputeGeometry(getWidth(), getHeight());
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        recomputeGeometry(w, h);
    }

    private void recomputeGeometry(int w, int h) {
        if (w == 0 || h == 0) return;
        cx = w / 2f;
        // Keep the system position fixed in dp from the top, so the keyboard does not squash it.
        cy = Math.max(110 * density, h * centerYFraction);
        systemRadius = Math.min(w * 0.40f, 150 * density) * systemScale;
        float coreR = systemRadius * 0.20f;
        corePaint.setShader(new RadialGradient(cx - coreR * 0.3f, cy - coreR * 0.3f, coreR * 1.3f,
                new int[]{Color.WHITE, getContext().getColor(R.color.orbit_cyan),
                        getContext().getColor(R.color.orbit_indigo)},
                new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        haloPaint.setShader(new RadialGradient(cx, cy, coreR * 3.2f,
                new int[]{0x556C63FF, 0x226C63FF, 0x00000000},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animate) postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float t = animate ? (SystemClock.uptimeMillis() - startTime) / 1000f : 2.5f;
        int w = getWidth();
        int h = getHeight();

        drawStars(canvas, t, w, h);

        float coreR = systemRadius * 0.20f;
        float pulse = 1f + 0.05f * (float) Math.sin(t * 1.6f);
        // Gentle camera sway makes the whole system feel three-dimensional.
        float sway = 6f * (float) Math.sin(t * 0.35f);

        // Rings first (always behind), then planets that are behind the core.
        for (int i = 0; i < orbits.length; i++) {
            Orbit o = orbits[i];
            float r = systemRadius * o.radiusFraction;
            double inc = Math.toRadians(o.inclinationDeg + sway);
            float minor = (float) (r * Math.cos(inc));
            canvas.save();
            canvas.rotate(o.screenAngleDeg, cx, cy);
            ringRect.set(cx - r, cy - minor, cx + r, cy + minor);
            ringPaint.setColor(o.color);
            ringPaint.setAlpha(70);
            canvas.drawOval(ringRect, ringPaint);
            canvas.restore();

            // 3D point on the orbit -> rotate by inclination -> rotate on screen -> perspective.
            double theta = o.phase + o.speed * t;
            double x3 = r * Math.cos(theta);
            double y3 = r * Math.sin(theta) * Math.cos(inc);
            double z3 = r * Math.sin(theta) * Math.sin(inc);
            double a = Math.toRadians(o.screenAngleDeg);
            px[i] = (float) (cx + x3 * Math.cos(a) - y3 * Math.sin(a));
            py[i] = (float) (cy + x3 * Math.sin(a) + y3 * Math.cos(a));
            pz[i] = (float) (z3 / systemRadius);
        }

        for (int i = 0; i < orbits.length; i++) {
            if (pz[i] < 0) drawPlanet(canvas, i);
        }

        canvas.drawCircle(cx, cy, coreR * 3.2f * pulse, haloPaint);
        canvas.drawCircle(cx, cy, coreR * pulse, corePaint);

        for (int i = 0; i < orbits.length; i++) {
            if (pz[i] >= 0) drawPlanet(canvas, i);
        }

        if (animate && isShown()) postInvalidateOnAnimation();
    }

    private void drawStars(Canvas canvas, float t, int w, int h) {
        for (int i = 0; i < STAR_COUNT; i++) {
            float twinkle = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * 1.3f + starPhase[i]));
            starPaint.setAlpha((int) (200 * twinkle));
            // Slow drift gives a parallax feel; wrap around the screen.
            float y = (starY[i] * h + t * 4f * starR[i]) % h;
            canvas.drawCircle(starX[i] * w, y, starR[i] * density * 0.8f, starPaint);
        }
    }

    private void drawPlanet(Canvas canvas, int i) {
        Orbit o = orbits[i];
        // Perspective: nearer planets (z > 0) look bigger and brighter.
        float scale = FOCAL / (FOCAL - pz[i]);
        float size = o.planetSize * density * scale;
        int alpha = (int) Math.max(90, Math.min(255, 190 * scale));
        planetPaint.setColor(o.color);
        planetPaint.setAlpha(alpha / 4);
        canvas.drawCircle(px[i], py[i], size * 2.4f, planetPaint);
        planetPaint.setAlpha(alpha);
        canvas.drawCircle(px[i], py[i], size, planetPaint);
        planetPaint.setColor(Color.WHITE);
        planetPaint.setAlpha(alpha / 2);
        canvas.drawCircle(px[i] - size * 0.3f, py[i] - size * 0.3f, size * 0.35f, planetPaint);
    }
}
