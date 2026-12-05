package com.fyporbit.app.core.concurrent;

import androidx.annotation.Nullable;

/**
 * Text inside the attendance QR: "fyporbit:att:{groupId}:{meetingId}:{token}".
 * Parsing is strict so a random QR (a URL, another app's code) is ignored.
 */
public final class QrPayload {

    private static final String PREFIX = "fyporbit:att:";

    public final String groupId;
    public final String meetingId;
    public final String token;

    public QrPayload(String groupId, String meetingId, String token) {
        this.groupId = groupId;
        this.meetingId = meetingId;
        this.token = token;
    }

    public String encode() {
        return PREFIX + groupId + ":" + meetingId + ":" + token;
    }

    @Nullable
    public static QrPayload parse(@Nullable String text) {
        if (text == null || !text.startsWith(PREFIX)) return null;
        String[] parts = text.substring(PREFIX.length()).split(":", -1);
        if (parts.length != 3) return null;
        for (String p : parts) {
            if (p.isEmpty() || p.length() > 64 || !p.matches("[A-Za-z0-9_-]+")) return null;
        }
        return new QrPayload(parts[0], parts[1], parts[2]);
    }
}
