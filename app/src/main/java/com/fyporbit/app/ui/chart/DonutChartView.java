package com.fyporbit.app.ui.chart;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.fyporbit.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Animated donut: each status is an arc proportional to its count. A darker ring drawn slightly lower
 * gives a 3D "thickness" effect. The centre shows the headline number, e.g. "40%" / "approved tasks".
 */
public class DonutChartView extends ChartView {

    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint depthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final java.util.regex.Pattern COUNTABLE = java.util.regex.Pattern.compile("^(\\d{1,6})(%?)$");
    private boolean countUp;
    private int countTarget;
    private String countSuffix = "";
    private int lastShown = Integer.MIN_VALUE;
    private String shownCenter = "";
    private final RectF oval = new RectF();

    private final List<ChartSegment> segments = new ArrayList<>();
    private String centerText = "";
    private String subText = "";

    public DonutChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float stroke = dp(18);
        for (Paint p : new Paint[]{arcPaint, depthPaint, trackPaint}) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            p.setStrokeCap(Paint.Cap.BUTT);
        }
        trackPaint.setColor(ContextCompat.getColor(context, R.color.track));
        depthPaint.setColor(0x33000000);
        centerPaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        centerPaint.setTextAlign(Paint.Align.CENTER);
        centerPaint.setFakeBoldText(true);
        centerPaint.setTextSize(dp(30));
        subPaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        subPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTextSize(dp(12));
    }

    public void setData(List<ChartSegment> data, String center, String sub) {
        segments.clear();
        segments.addAll(data);
        centerText = center;
        subText = sub;
        // "40%" or "5": count up from 0 with the ring; any other text is shown as is
        java.util.regex.Matcher m = COUNTABLE.matcher(center == null ? "" : center);
        countUp = m.matches();
        countTarget = countUp ? Integer.parseInt(m.group(1)) : 0;
        countSuffix = countUp ? m.group(2) : "";
        lastShown = Integer.MIN_VALUE;
        onDataChanged();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int size = Math.min(w, (int) dp(180));
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec));
    }

    @Override
    protected void drawChart(Canvas canvas, float progress) {
        float size = Math.min(getWidth(), getHeight());
        float inset = arcPaint.getStrokeWidth() / 2f + dp(4);
        float cx = getWidth() / 2f;
        float top = (getHeight() - size) / 2f;
        oval.set(cx - size / 2f + inset, top + inset, cx + size / 2f - inset, top + size - inset - dp(4));

        float total = 0;
        for (ChartSegment s : segments) total += s.value;

        // 3D depth: the same ring drawn a few dp lower in shadow colour.
        canvas.save();
        canvas.translate(0, dp(4));
        canvas.drawArc(oval, 0, 360, false, depthPaint);
        canvas.restore();
        canvas.drawArc(oval, 0, 360, false, trackPaint);

        if (total > 0) {
            float start = -90f;
            float gap = segments.size() > 1 ? 2f : 0f;
            for (ChartSegment s : segments) {
                if (s.value <= 0) continue;
                float sweep = 360f * (s.value / total) * progress;
                arcPaint.setColor(s.color);
                canvas.drawArc(oval, start + gap / 2f, Math.max(0f, sweep - gap), false, arcPaint);
                start += sweep;
            }
        }

        float cy = oval.centerY();
        String shown = centerText;
        if (countUp) {
            int value = Math.round(countTarget * progress);
            if (value != lastShown) {                 // rebuild the label only when the digit changes
                lastShown = value;
                shownCenter = value + countSuffix;
            }
            shown = shownCenter;
        }
        canvas.drawText(shown, cx, cy + dp(6), centerPaint);
        // shrink the caption so it always fits inside the ring (no allocation: only the size changes)
        float maxWidth = (oval.width() - arcPaint.getStrokeWidth()) * 0.82f;
        subPaint.setTextSize(dp(12));
        float textWidth = subPaint.measureText(subText);
        if (textWidth > maxWidth) subPaint.setTextSize(dp(12) * maxWidth / textWidth);
        canvas.drawText(subText, cx, cy + dp(26), subPaint);
    }

    @Override
    protected String describe() {
        StringBuilder sb = new StringBuilder(centerText).append(' ').append(subText).append('.');
        for (ChartSegment s : segments) {
            sb.append(' ').append(s.label).append(": ").append((int) s.value).append('.');
        }
        return sb.toString();
    }
}
