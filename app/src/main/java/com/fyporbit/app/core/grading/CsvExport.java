package com.fyporbit.app.core.grading;

import com.fyporbit.app.data.model.PublishedResult;

import java.util.List;
import java.util.Locale;

/** Published results as CSV for Excel / Google Sheets (free). Quotes every field safely. */
public final class CsvExport {

    private CsvExport() {
    }

    public static String results(List<PublishedResult> results) {
        StringBuilder b = new StringBuilder("Group,Project,Points,Max,Percent,Grade\n");
        for (PublishedResult r : results) {
            b.append(q(r.getGroupName())).append(',').append(q(r.getProjectTitle())).append(',')
                    .append(num(r.getPoints())).append(',').append(r.getMax()).append(',')
                    .append(num(r.getPercent())).append(',').append(q(r.getLetter())).append('\n');
        }
        return b.toString();
    }

    static String q(String s) {
        String v = s == null ? "" : s;
        // a leading = + - @ would run as a formula in Excel: neutralise it
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) v = "'" + v;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    static String num(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.format(Locale.ENGLISH, "%.1f", d);
    }
}
