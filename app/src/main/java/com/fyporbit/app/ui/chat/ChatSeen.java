package com.fyporbit.app.ui.chat;

import android.content.Context;

/** When this person last looked at a group's chat (on this phone), for the unread badge. */
public final class ChatSeen {

    private ChatSeen() {
    }

    public static long get(Context c, String uid, String groupId) {
        return c.getSharedPreferences("chat_seen", Context.MODE_PRIVATE).getLong(uid + "_" + groupId, 0L);
    }

    public static void markNow(Context c, String uid, String groupId) {
        c.getSharedPreferences("chat_seen", Context.MODE_PRIVATE).edit()
                .putLong(uid + "_" + groupId, System.currentTimeMillis()).apply();
    }
}
