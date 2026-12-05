package com.fyporbit.app.ui.chart;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.fyporbit.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Horizontal bars (0–100) for comparing groups side by side, e.g. "% approved tasks" per group.
 * Each bar has a shadow "depth" slab under it for a 3D look and its exact value written at the end.
 */
public class BarChartView extends ChartView {

    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint depthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final List<ChartSegment> rows = new ArrayList<>();
    private final List<Shader> shaders = new ArrayList<>();
    private String emptyText = "No data yet";
    private final int endColor;

    public BarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        labelPaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        labelPaint.setTextSize(dp(13));
        labelPaint.setFakeBoldText(true);
        valuePaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        valuePaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        valuePaint.setTextSize(dp(12));
        trackPaint.setColor(ContextCompat.getColor(context, R.color.track));
        depthPaint.setColor(0x33000000);
        endColor = ContextCompat.getColor(context, R.color.particle_accent);
    }

    /** Each segment value must be 0..100. */
    public void setData(List<ChartSegment> data, String empty) {
        rows.clear();
        rows.addAll(data);
        emptyText = empty;
        buildShaders(getWidth());
        requestLayout();
        onDataChanged();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        buildShaders(w);
    }

    /** Gradients are created once per size/data change, never inside onDraw. */
    private void buildShaders(int width) {
        shaders.clear();
        for (ChartSegment r : rows) {
            shaders.add(new LinearGradient(0, 0, Math.max(1, width), 0, r.color, endColor, Shader.TileMode.CLAMP));
        }
    }

    private float rowHeight() {
        return dp(52);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = (int) (Math.max(1, rows.size()) * rowHeight() + dp(8));
        setMeasuredDimension(w, resolveSize(h, heightMeasureSpec));
    }

    @Override
    protected void drawChart(Canvas canvas, float progress) {
        if (rows.isEmpty()) {
            canvas.drawText(emptyText, 0, dp(28), valuePaint);
            return;
        }
        float width = getWidth();
        float barHeight = dp(14);
        float radius = barHeight / 2f;
        for (int i = 0; i < rows.size(); i++) {
            ChartSegment r = rows.get(i);
            float top = i * rowHeight();
            canvas.drawText(r.label, 0, top + dp(16), labelPaint);
            float valueWidth = valuePaint.measureText(r.valueText);
            canvas.drawText(r.valueText, width - valueWidth, top + dp(16), valuePaint);

            float barTop = top + dp(24);
            rect.set(0, barTop, width, barTop + barHeight);
            canvas.drawRoundRect(rect, radius, radius, trackPaint);

            float fraction = Math.max(0f, Math.min(1f, r.value / 100f)) * progress;
            if (fraction > 0f) {
                float right = Math.max(barHeight, width * fraction);
                rect.set(0, barTop + dp(3), right, barTop + barHeight + dp(3));
                canvas.drawRoundRect(rect, radius, radius, depthPaint);
                rect.set(0, barTop, right, barTop + barHeight);
                barPaint.setShader(i < shaders.size() ? shaders.get(i) : null);
                if (i >= shaders.size()) barPaint.setColor(r.color);
                canvas.drawRoundRect(rect, radius, radius, barPaint);
            }
        }
    }

    @Override
    protected String describe() {
        if (rows.isEmpty()) return emptyText;
        StringBuilder sb = new StringBuilder();
        for (ChartSegment r : rows) sb.append(r.label).append(": ").append(r.valueText).append(". ");
        return sb.toString().trim();
    }
}
