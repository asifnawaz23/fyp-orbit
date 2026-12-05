package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.Map;

/** Department notice: announcements/{id}. Posted by the coordinator or committee to an audience. */
public final class Announcement {

    /** Who may read it. Stored as lower-case strings; enforced again by firestore.rules. */
    public enum Audience {
        ALL("all", "Everyone"), STUDENTS("students", "Students"), STAFF("staff", "Staff");

        public final String stored;
        public final String label;

        Audience(String stored, String label) {
            this.stored = stored;
            this.label = label;
        }

        public static Audience from(@Nullable String s) {
            for (Audience a : values()) if (a.stored.equals(s)) return a;
            return ALL;
        }

        /** The audience group a role belongs to (besides "all"). Null = sees everything. */
        @Nullable
        public static Audience of(Role role) {
            switch (role) {
                case STUDENT:
                    return STUDENTS;
                case COORDINATOR:
                case COMMITTEE:
                    return null;
                default:
                    return STAFF;
            }
        }
    }

    private final String id;
    private final String title;
    private final String body;
    private final Audience audience;
    private final String authorName;
    private final String authorRole;
    private final long createdAtMillis;

    public Announcement(String id, String title, String body, Audience audience, String authorName,
                        String authorRole, long createdAtMillis) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.audience = audience;
        this.authorName = authorName;
        this.authorRole = authorRole;
        this.createdAtMillis = createdAtMillis;
    }

    public static Announcement fromMap(String id, Map<String, Object> d) {
        MapReader r = new MapReader(d);
        return new Announcement(id, r.string("title", ""), r.string("body", ""), Audience.from(r.stringOrNull("audience")),
                r.string("authorName", ""), r.string("authorRole", ""), r.millis("createdAt"));
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public Audience getAudience() {
        return audience;
    }

    public String getAuthorName() {
        return authorName;
    }

    public String getAuthorRole() {
        return authorRole;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }
}
