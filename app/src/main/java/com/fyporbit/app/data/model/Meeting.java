package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.Map;

/**
 * Supervisor-hosted group meeting: groups/{gid}/meetings/{mid}.
 * scheduled → live (QR attendance open) → ended (summary saved).
 */
public final class Meeting {

    public enum Status {
        SCHEDULED("scheduled", "Scheduled"), LIVE("live", "Live"), ENDED("ended", "Ended");

        public final String stored;
        public final String label;

        Status(String stored, String label) {
            this.stored = stored;
            this.label = label;
        }

        public static Status from(@Nullable String s) {
            for (Status x : values()) if (x.stored.equals(s)) return x;
            return SCHEDULED;
        }
    }

    private final String id;
    private final String groupId;
    private final String title;
    private final String agenda;
    private final long startsAtMillis;
    private final int durationMinutes;
    private final String hostUid;
    private final String hostName;
    private final String roomId;
    private final Status status;
    private final String summary;
    @Nullable private final String qrToken;
    private final long qrExpiresAtMillis;

    public Meeting(String id, String groupId, String title, String agenda, long startsAtMillis, int durationMinutes,
                   String hostUid, String hostName, String roomId, Status status, String summary,
                   @Nullable String qrToken, long qrExpiresAtMillis) {
        this.id = id;
        this.groupId = groupId;
        this.title = title;
        this.agenda = agenda;
        this.startsAtMillis = startsAtMillis;
        this.durationMinutes = durationMinutes;
        this.hostUid = hostUid;
        this.hostName = hostName;
        this.roomId = roomId;
        this.status = status;
        this.summary = summary;
        this.qrToken = qrToken;
        this.qrExpiresAtMillis = qrExpiresAtMillis;
    }

    public static Meeting fromMap(String id, String groupId, Map<String, Object> d) {
        MapReader r = new MapReader(d);
        return new Meeting(id, groupId, r.string("title", ""), r.string("agenda", ""), r.millis("startsAt"),
                r.integer("durationMin", 30), r.string("hostUid", ""), r.string("hostName", ""),
                r.string("roomId", ""), Status.from(r.stringOrNull("status")), r.string("summary", ""),
                r.stringOrNull("qrToken"), r.millis("qrExpiresAt"));
    }

    /** Jitsi room link. The room id is random (unguessable), so only invited people know it. */
    public String callUrl() {
        return "https://meet.jit.si/FypOrbit-" + roomId;
    }

    public long endsAtMillis() {
        return startsAtMillis + durationMinutes * 60_000L;
    }

    public boolean isUpcoming(long now) {
        return status != Status.ENDED && now < endsAtMillis();
    }

    public String getId() {
        return id;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getTitle() {
        return title;
    }

    public String getAgenda() {
        return agenda;
    }

    public long getStartsAtMillis() {
        return startsAtMillis;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public String getHostUid() {
        return hostUid;
    }

    public String getHostName() {
        return hostName;
    }

    public String getRoomId() {
        return roomId;
    }

    public Status getStatus() {
        return status;
    }

    public String getSummary() {
        return summary;
    }

    @Nullable
    public String getQrToken() {
        return qrToken;
    }

    public long getQrExpiresAtMillis() {
        return qrExpiresAtMillis;
    }
}
