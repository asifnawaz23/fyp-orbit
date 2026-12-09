package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.Map;

/**
 * One Help Desk item: groups/{gid}/support/{sid}. Three kinds share one inbox so the supervisor sees
 * everything that is waiting on them in one place:
 * STUCK (student is blocked), EXTENSION (student asks for more time on a task), TODO (a supervisor
 * remark that stays open until the group fixes it and the supervisor verifies it).
 */
public final class SupportItem {

    public enum Kind {
        STUCK("stuck", "🆘 Stuck"), EXTENSION("extension", "⏳ Extension"), TODO("todo", "✅ To-do");

        public final String stored;
        public final String label;

        Kind(String stored, String label) {
            this.stored = stored;
            this.label = label;
        }

        public static Kind from(@Nullable String v) {
            for (Kind k : values()) if (k.stored.equals(v)) return k;
            return STUCK;
        }
    }

    public enum Status {
        OPEN("open", "Open"), FIXED("fixed", "Fixed · check it"), RESOLVED("resolved", "Resolved"),
        APPROVED("approved", "Approved"), REJECTED("rejected", "Rejected");

        public final String stored;
        public final String label;

        Status(String stored, String label) {
            this.stored = stored;
            this.label = label;
        }

        public boolean isClosed() {
            return this == RESOLVED || this == APPROVED || this == REJECTED;
        }

        public static Status from(@Nullable String v) {
            for (Status s : values()) if (s.stored.equals(v)) return s;
            return OPEN;
        }
    }

    public final String id;
    public final Kind kind;
    public final Status status;
    public final String text;
    public final String createdBy;
    public final String createdByName;
    public final long createdAtMillis;
    public final long updatedAtMillis;
    @Nullable public final String reply;
    @Nullable public final String replyByName;
    @Nullable public final String fixNote;
    @Nullable public final String taskId;
    @Nullable public final String taskTitle;
    public final long currentDueMillis;
    public final long requestedDueMillis;

    public SupportItem(String id, Kind kind, Status status, String text, String createdBy, String createdByName,
                       long createdAtMillis, long updatedAtMillis, @Nullable String reply,
                       @Nullable String replyByName, @Nullable String fixNote, @Nullable String taskId,
                       @Nullable String taskTitle, long currentDueMillis, long requestedDueMillis) {
        this.id = id;
        this.kind = kind;
        this.status = status;
        this.text = text;
        this.createdBy = createdBy;
        this.createdByName = createdByName;
        this.createdAtMillis = createdAtMillis;
        this.updatedAtMillis = updatedAtMillis;
        this.reply = reply;
        this.replyByName = replyByName;
        this.fixNote = fixNote;
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.currentDueMillis = currentDueMillis;
        this.requestedDueMillis = requestedDueMillis;
    }

    public static SupportItem fromMap(String id, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new SupportItem(id, Kind.from(r.stringOrNull("kind")), Status.from(r.stringOrNull("status")),
                r.string("text", ""), r.string("createdBy", ""), r.string("createdByName", "Someone"),
                r.millis("createdAt"), r.millis("updatedAt"), r.stringOrNull("reply"), r.stringOrNull("replyByName"),
                r.stringOrNull("fixNote"), r.stringOrNull("taskId"), r.stringOrNull("taskTitle"),
                r.millis("currentDue"), r.millis("requestedDue"));
    }

    /** Whole days this item has been waiting (0 = today). */
    public int daysOpen(long now) {
        if (createdAtMillis <= 0 || now <= createdAtMillis) return 0;
        return (int) ((now - createdAtMillis) / 86_400_000L);
    }

    /** Extra days an extension asks for. */
    public int extraDays() {
        if (requestedDueMillis <= currentDueMillis) return 0;
        return (int) Math.ceil((requestedDueMillis - currentDueMillis) / 86_400_000.0);
    }
}
