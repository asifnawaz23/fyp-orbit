package com.fyporbit.app.ui.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.google.android.material.card.MaterialCardView;

/**
 * A Material card that tilts in 3D toward the finger (rotationX / rotationY with perspective)
 * and springs back on release. Inheritance: it is a MaterialCardView with one extra behaviour.
 * Touches still reach the children, so buttons and text fields inside work normally.
 */
public class TiltCardView extends MaterialCardView {

    private final float maxTiltDeg;
    private final boolean enabledMotion;

    public TiltCardView(Context context) {
        this(context, null);
    }

    public TiltCardView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
    }

    public TiltCardView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.TiltCardView);
        maxTiltDeg = a.getFloat(R.styleable.TiltCardView_maxTilt, 6f);
        a.recycle();
        enabledMotion = MotionPrefs.animationsEnabled(context);
        setCameraDistance(9000 * getResources().getDisplayMetrics().density);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (enabledMotion && maxTiltDeg > 0 && getWidth() > 0 && getHeight() > 0) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_MOVE:
                    float nx = (ev.getX() / getWidth()) * 2f - 1f;   // -1 (left) .. 1 (right)
                    float ny = (ev.getY() / getHeight()) * 2f - 1f;  // -1 (top)  .. 1 (bottom)
                    animate().cancel();
                    setRotationY(clamp(nx) * maxTiltDeg);
                    setRotationX(-clamp(ny) * maxTiltDeg);
                    float press = ev.getActionMasked() == MotionEvent.ACTION_DOWN ? 0.985f : getScaleX();
                    setScaleX(press);
                    setScaleY(press);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    animate().rotationX(0f).rotationY(0f).scaleX(1f).scaleY(1f)
                            .setInterpolator(new OvershootInterpolator(2.2f))
                            .setDuration(420).start();
                    break;
                default:
                    break;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private static float clamp(float v) {
        return Math.max(-1f, Math.min(1f, v));
    }
}
