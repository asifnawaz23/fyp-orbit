package com.fyporbit.app.data.model;

import java.util.Map;

/** Group chat message: groups/{gid}/messages/{clientId}. The document id is chosen by the sender's
 *  outbox, so a retried send writes the same document and can never duplicate a message. */
public final class ChatMessage {

    private final String id;
    private final String senderUid;
    private final String senderName;
    private final String text;
    private final long seq;
    private final long createdAtMillis;

    public ChatMessage(String id, String senderUid, String senderName, String text, long seq, long createdAtMillis) {
        this.id = id;
        this.senderUid = senderUid;
        this.senderName = senderName;
        this.text = text;
        this.seq = seq;
        this.createdAtMillis = createdAtMillis;
    }

    public static ChatMessage fromMap(String id, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new ChatMessage(id, r.string("senderUid", ""), r.string("senderName", "Member"),
                r.string("text", ""), r.longValue("clientSeq", 0), r.millis("createdAt"));
    }

    public boolean isFrom(String uid) {
        return senderUid.equals(uid);
    }

    public String getId() {
        return id;
    }

    public String getSenderUid() {
        return senderUid;
    }

    public String getSenderName() {
        return senderName;
    }

    public String getText() {
        return text;
    }

    public long getSeq() {
        return seq;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }
}
