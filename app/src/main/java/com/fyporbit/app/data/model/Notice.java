package com.fyporbit.app.data.model;

import java.util.Map;

/** One update for one person: users/{uid}/notices/{nid}. Written by whoever caused it. */
public final class Notice {

    public final String id;
    public final String title;
    public final String body;
    public final String groupId;
    public final String senderName;
    public final long createdAtMillis;
    public final boolean read;

    public Notice(String id, String title, String body, String groupId, String senderName, long createdAtMillis,
                  boolean read) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.groupId = groupId;
        this.senderName = senderName;
        this.createdAtMillis = createdAtMillis;
        this.read = read;
    }

    public static Notice fromMap(String id, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        Object read = data.get("read");
        return new Notice(id, r.string("title", ""), r.string("body", ""), r.string("groupId", ""),
                r.string("senderName", ""), r.millis("createdAt"), read instanceof Boolean && (Boolean) read);
    }
}
