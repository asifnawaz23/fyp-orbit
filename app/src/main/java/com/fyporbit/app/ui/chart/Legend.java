package com.fyporbit.app.ui.chart;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import java.util.List;

/** Text legend under a chart: a bullet in each segment's colour, then its label and count. */
public final class Legend {

    private Legend() {
    }

    public static CharSequence of(List<ChartSegment> segments) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (ChartSegment s : segments) {
            if (sb.length() > 0) sb.append("   ");
            int start = sb.length();
            sb.append("●");
            sb.setSpan(new ForegroundColorSpan(s.color), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.append(' ').append(s.label).append(' ').append(s.valueText);
        }
        return sb;
    }
}
