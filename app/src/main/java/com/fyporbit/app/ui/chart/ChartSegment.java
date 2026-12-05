package com.fyporbit.app.ui.chart;

import androidx.annotation.ColorInt;

/** One slice (donut) or one bar: a label, a number and its colour. */
public final class ChartSegment {

    public final String label;
    public final float value;
    @ColorInt public final int color;
    /** Text drawn next to a bar, e.g. "40%  ·  1 late". */
    public final String valueText;

    public ChartSegment(String label, float value, @ColorInt int color, String valueText) {
        this.label = label;
        this.value = value;
        this.color = color;
        this.valueText = valueText;
    }
}
