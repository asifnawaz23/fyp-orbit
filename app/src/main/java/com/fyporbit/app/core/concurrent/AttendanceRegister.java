package com.fyporbit.app.core.concurrent;

import java.util.HashSet;
import java.util.Set;

/**
 * LAB TOPIC — Synchronization.
 *
 * The QR scanner decodes camera frames on a background thread and can report the SAME code several
 * times in one second. Without a lock, two threads could both see "not checked in yet" and both send a
 * check-in (a race condition). {@code synchronized} makes check-and-add one atomic step: only one thread
 * at a time runs it, so exactly one caller wins.
 *
 * (The server also refuses a second attendance record, so this is defence in depth and saves network.)
 */
public class AttendanceRegister {

    private final Set<String> marked = new HashSet<>();   // guarded by "this"
    private int duplicateScans;                            // guarded by "this"

    /** @return true for the first scan of this meeting by this user, false for every repeat. */
    public synchronized boolean tryMark(String meetingId, String uid) {
        boolean first = marked.add(meetingId + "/" + uid);
        if (!first) duplicateScans++;
        return first;
    }

    /** Allows a retry after the server rejected or failed the check-in. */
    public synchronized void forget(String meetingId, String uid) {
        marked.remove(meetingId + "/" + uid);
    }

    public synchronized int getDuplicateScans() {
        return duplicateScans;
    }
}
