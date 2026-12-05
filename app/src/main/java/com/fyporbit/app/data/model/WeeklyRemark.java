package com.fyporbit.app.data.model;

import java.util.Calendar;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Supervisor's weekly note to the group: groups/{gid}/remarks/{rid}. Immutable once saved. */
public final class WeeklyRemark {

    private final String id;
    private final String week;
    private final String text;
    private final String authorName;
    private final long createdAtMillis;

    public WeeklyRemark(String id, String week, String text, String authorName, long createdAtMillis) {
        this.id = id;
        this.week = week;
        this.text = text;
        this.authorName = authorName;
        this.createdAtMillis = createdAtMillis;
    }

    public static WeeklyRemark fromMap(String id, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new WeeklyRemark(id, r.string("week", ""), r.string("text", ""), r.string("authorName", "Supervisor"),
                r.millis("createdAt"));
    }

    /** ISO week label, e.g. "2026-W49". Week starts Monday; week 1 contains the first Thursday. */
    public static String weekLabel(long millis) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        c.setFirstDayOfWeek(Calendar.MONDAY);
        c.setMinimalDaysInFirstWeek(4);
        c.setTimeInMillis(millis);
        int week = c.get(Calendar.WEEK_OF_YEAR);
        int year = c.getWeekYear();
        return String.format(Locale.ROOT, "%d-W%02d", year, week);
    }

    public String getId() {
        return id;
    }

    public String getWeek() {
        return week;
    }

    public String getText() {
        return text;
    }

    public String getAuthorName() {
        return authorName;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }
}
