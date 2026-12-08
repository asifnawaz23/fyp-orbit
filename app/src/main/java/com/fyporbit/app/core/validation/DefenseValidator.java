package com.fyporbit.app.core.validation;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.schedule.DefenseScheduler;

import java.util.List;

/**
 * Defense form rules: a future start on a 30-minute boundary, an allowed length, a room, and 2–4 panel
 * members who must not include the group's own supervisor (conflict of interest: a departmental decision
 * recorded in the P6 handoff).
 */
public final class DefenseValidator {

    public static final String WHEN = "when";
    public static final String ROOM = "room";
    public static final String PANEL = "panel";
    public static final String DURATION = "duration";

    private DefenseValidator() {
    }

    public static ValidationResult validate(long startsAtMillis, int durationMinutes, @Nullable String room,
                                            List<String> panelUids, @Nullable String supervisorUid, long nowMillis) {
        ValidationResult r = new ValidationResult();
        long slot = DefenseScheduler.SLOT_MINUTES * 60_000L;
        if (startsAtMillis <= 0) r.addError(WHEN, "Pick a date and time");
        else if (startsAtMillis <= nowMillis) r.addError(WHEN, "The defense time is in the past");
        else if (startsAtMillis % slot != 0) r.addError(WHEN, "Start on the hour or half hour");
        boolean okLength = false;
        for (int d : DefenseScheduler.DURATIONS) if (d == durationMinutes) okLength = true;
        if (!okLength) r.addError(DURATION, "Choose 30, 60 or 90 minutes");
        String clean = room == null ? "" : room.trim();
        if (clean.length() < 2 || clean.length() > 30) r.addError(ROOM, "Room is required (2 to 30 characters)");
        if (panelUids.size() < DefenseScheduler.MIN_PANEL || panelUids.size() > DefenseScheduler.MAX_PANEL) {
            r.addError(PANEL, "Choose " + DefenseScheduler.MIN_PANEL + " to " + DefenseScheduler.MAX_PANEL + " panel members");
        } else if (supervisorUid != null && panelUids.contains(supervisorUid)) {
            r.addError(PANEL, "The group's own supervisor cannot sit on its panel");
        }
        return r;
    }
}
