package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.Map;

/** Supervisor-defined checkpoint: groups/{gid}/milestones/{mid}. Progress is shown separately from tasks. */
public final class Milestone {

    private final String id;
    private final String title;
    private final long dueAtMillis;
    private final boolean done;
    private final long completedAtMillis;
    @Nullable private final Integer score;      // P6: supervisor's mark out of 10, null = not graded

    public Milestone(String id, String title, long dueAtMillis, boolean done, long completedAtMillis) {
        this(id, title, dueAtMillis, done, completedAtMillis, null);
    }

    public Milestone(String id, String title, long dueAtMillis, boolean done, long completedAtMillis,
                     @Nullable Integer score) {
        this.score = score;
        this.id = id;
        this.title = title;
        this.dueAtMillis = dueAtMillis;
        this.done = done;
        this.completedAtMillis = completedAtMillis;
    }

    public static Milestone fromMap(String id, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new Milestone(id, r.string("title", ""), r.millis("dueAt"),
                "done".equals(r.stringOrNull("status")), r.millis("completedAt"),
                data != null && data.get("score") instanceof Number ? ((Number) data.get("score")).intValue() : null);
    }

    public boolean isLate(long nowMillis) {
        return !done && dueAtMillis > 0 && nowMillis > dueAtMillis;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public long getDueAtMillis() {
        return dueAtMillis;
    }

    public boolean isDone() {
        return done;
    }

    public long getCompletedAtMillis() {
        return completedAtMillis;
    }

    @Nullable
    public Integer getScore() {
        return score;
    }
}
