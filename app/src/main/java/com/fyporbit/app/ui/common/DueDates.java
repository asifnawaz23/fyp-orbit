package com.fyporbit.app.ui.common;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

/** Converts the date picker's choice into a local end-of-day deadline and formats deadlines. */
public final class DueDates {

    private DueDates() {
    }

    /**
     * MaterialDatePicker returns midnight UTC of the chosen day. A deadline means "by the end of that
     * day" for the user, so we build 23:59:59 local time of the same calendar date.
     */
    public static long endOfLocalDay(long pickerUtcMidnight) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.setTimeInMillis(pickerUtcMidnight);
        Calendar local = Calendar.getInstance();
        local.clear();
        local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 23, 59, 59);
        return local.getTimeInMillis();
    }

    public static String format(long millis) {
        if (millis <= 0) return "no deadline";
        return DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(millis));
    }
}
