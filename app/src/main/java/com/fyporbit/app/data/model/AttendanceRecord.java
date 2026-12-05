package com.fyporbit.app.data.model;

import java.util.Map;

/** One student's check-in: groups/{gid}/meetings/{mid}/attendance/{uid}. Exactly one per student. */
public final class AttendanceRecord {

    private final String uid;
    private final String name;
    private final long checkedAtMillis;

    public AttendanceRecord(String uid, String name, long checkedAtMillis) {
        this.uid = uid;
        this.name = name;
        this.checkedAtMillis = checkedAtMillis;
    }

    public static AttendanceRecord fromMap(String uid, Map<String, Object> d) {
        MapReader r = new MapReader(d);
        return new AttendanceRecord(uid, r.string("name", "Student"), r.millis("checkedAt"));
    }

    public String getUid() {
        return uid;
    }

    public String getName() {
        return name;
    }

    public long getCheckedAtMillis() {
        return checkedAtMillis;
    }
}
