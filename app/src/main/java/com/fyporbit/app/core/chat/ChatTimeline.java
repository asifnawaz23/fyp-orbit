package com.fyporbit.app.core.chat;

import com.fyporbit.app.data.model.ChatMessage;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Turns a flat message list into chat rows the way modern messengers show them: a "Today / Yesterday /
 * Mon, 7 Dec" separator when the day changes, and consecutive messages from the same person within
 * 5 minutes grouped (name and avatar only on the first). Pure Java: unit tested.
 */
public final class ChatTimeline {

    public static final long GROUP_GAP_MS = 5 * 60_000L;

    /** Either a day separator or a message with its display hints. */
    public static final class Row {
        public static final int DAY = 0;
        public static final int MESSAGE = 1;

        public final int type;
        public final String dayLabel;
        public final ChatMessage message;
        public final boolean mine;
        public final boolean firstInRun;
        public final boolean lastInRun;

        Row(int type, String dayLabel, ChatMessage message, boolean mine, boolean firstInRun, boolean lastInRun) {
            this.type = type;
            this.dayLabel = dayLabel;
            this.message = message;
            this.mine = mine;
            this.firstInRun = firstInRun;
            this.lastInRun = lastInRun;
        }

        /** Stable id for the adapter's diffing. */
        public String key() {
            return type == DAY ? "day:" + dayLabel : "msg:" + message.getId();
        }
    }

    private ChatTimeline() {
    }

    public static List<Row> build(List<ChatMessage> messages, String myUid, long now, TimeZone tz) {
        List<Row> out = new ArrayList<>();
        String lastDay = null;
        for (int i = 0; i < messages.size(); i++) {
            ChatMessage m = messages.get(i);
            long at = time(m, now);
            String day = dayLabel(at, now, tz);
            if (!day.equals(lastDay)) {
                out.add(new Row(Row.DAY, day, null, false, false, false));
                lastDay = day;
            }
            ChatMessage prev = i > 0 ? messages.get(i - 1) : null;
            ChatMessage next = i + 1 < messages.size() ? messages.get(i + 1) : null;
            boolean first = prev == null || !sameRun(prev, m, now, tz);
            boolean last = next == null || !sameRun(m, next, now, tz);
            out.add(new Row(Row.MESSAGE, day, m, m.isFrom(myUid), first, last));
        }
        return out;
    }

    private static boolean sameRun(ChatMessage a, ChatMessage b, long now, TimeZone tz) {
        long ta = time(a, now);
        long tb = time(b, now);
        return a.getSenderUid().equals(b.getSenderUid()) && Math.abs(tb - ta) <= GROUP_GAP_MS
                && dayLabel(ta, now, tz).equals(dayLabel(tb, now, tz));
    }

    /** A message still waiting for the server timestamp counts as "now". */
    static long time(ChatMessage m, long now) {
        return m.getCreatedAtMillis() == 0 ? now : m.getCreatedAtMillis();
    }

    public static String dayLabel(long millis, long now, TimeZone tz) {
        Calendar a = Calendar.getInstance(tz);
        a.setTimeInMillis(millis);
        Calendar b = Calendar.getInstance(tz);
        b.setTimeInMillis(now);
        if (sameDay(a, b)) return "Today";
        b.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(a, b)) return "Yesterday";
        SimpleDateFormat f = new SimpleDateFormat("EEE, d MMM", Locale.ENGLISH);
        f.setTimeZone(tz);
        return f.format(new Date(millis));
    }

    /** "14:05" in the given zone. */
    public static String clock(long millis, TimeZone tz) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.ENGLISH);
        f.setTimeZone(tz);
        return f.format(new Date(millis));
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}
