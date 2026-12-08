package com.fyporbit.app.core.schedule;

import com.fyporbit.app.data.model.Defense;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Defense scheduling rules and clash detection.
 * <p>
 * Time is cut into 30-minute slots. Every defense "books" one key per slot for its room and for each
 * panel member (e.g. {@code staff_u7_986212}). The server keeps one document per key and refuses a
 * second write to the same key, so two coordinators cannot double-book a teacher or a room even at the
 * same moment. {@link #conflicts} finds the same clashes on the phone first, with a readable reason.
 */
public final class DefenseScheduler {

    public static final int SLOT_MINUTES = 30;
    public static final int[] DURATIONS = {30, 60, 90};
    public static final int MIN_PANEL = 2;
    public static final int MAX_PANEL = 4;


    /** One reason why a proposed defense cannot happen at that time. */
    public static final class Conflict {
        public enum Kind { ROOM, PANEL, GROUP }

        public final Kind kind;
        public final String who;
        public final Defense other;

        Conflict(Kind kind, String who, Defense other) {
            this.kind = kind;
            this.who = who;
            this.other = other;
        }

        public String describe() {
            String when = clock(other.getStartsAtMillis()) + "–" + clock(other.endsAtMillis());
            switch (kind) {
                case ROOM:
                    return "Room " + who + " is already booked for " + other.getGroupName() + " (" + when + ")";
                case PANEL:
                    return who + " is already on the panel of " + other.getGroupName() + " (" + when + ")";
                default:
                    return other.getGroupName() + " already has a defense at " + when;
            }
        }
    }

    private DefenseScheduler() {
    }

    public static long slotIndex(long millis) {
        return millis / (SLOT_MINUTES * 60_000L);
    }

    /** Room names compare without case or spaces ("Lab 2" == "lab2"). */
    public static String roomKey(String room) {
        return room == null ? "" : room.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    /** All booking keys of a defense: one per 30-minute slot for the room and for every panel member. */
    public static List<String> slotKeys(long startsAtMillis, int durationMinutes, String room, List<String> panelUids) {
        List<String> keys = new ArrayList<>();
        long first = slotIndex(startsAtMillis);
        int slots = Math.max(1, durationMinutes / SLOT_MINUTES);
        for (int s = 0; s < slots; s++) {
            long idx = first + s;
            keys.add("room_" + roomKey(room) + "_" + idx);
            for (String uid : panelUids) keys.add("staff_" + uid + "_" + idx);
        }
        return keys;
    }

    /** Every clash of {@code candidate} with already scheduled defenses (other groups only). */
    public static List<Conflict> conflicts(Defense candidate, List<Defense> existing) {
        List<Conflict> out = new ArrayList<>();
        for (Defense d : existing) {
            if (d.getGroupId().equals(candidate.getGroupId())) continue;   // rescheduling the same group
            if (!d.overlaps(candidate)) continue;
            if (roomKey(d.getRoom()).equals(roomKey(candidate.getRoom()))) {
                out.add(new Conflict(Conflict.Kind.ROOM, candidate.getRoom(), d));
            }
            for (String uid : candidate.getPanelUids()) {
                if (d.isOnPanel(uid)) out.add(new Conflict(Conflict.Kind.PANEL, candidate.panelName(uid), d));
            }
        }
        return out;
    }

    public static String clock(long millis) {
        return new SimpleDateFormat("EEE d MMM, HH:mm", Locale.ENGLISH).format(new Date(millis));
    }
}
