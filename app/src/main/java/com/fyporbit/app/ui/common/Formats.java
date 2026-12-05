package com.fyporbit.app.ui.common;

import java.text.DateFormat;
import java.util.Date;

/** Date formatting for lists and timelines. */
public final class Formats {

    private Formats() {
    }

    public static String dateTime(long millis) {
        if (millis <= 0) return "just now";
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(millis));
    }
}
