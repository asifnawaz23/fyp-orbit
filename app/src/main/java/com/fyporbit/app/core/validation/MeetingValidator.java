package com.fyporbit.app.core.validation;

import androidx.annotation.Nullable;

/** Meeting and announcement form rules (mirrored in firestore.rules). */
public final class MeetingValidator {

    public static final String TITLE = "meetingTitle";
    public static final String WHEN = "when";
    public static final String DURATION = "duration";
    public static final String BODY = "body";

    private MeetingValidator() {
    }

    public static ValidationResult validateMeeting(@Nullable String title, long startsAtMillis, int durationMinutes,
                                                   long nowMillis) {
        ValidationResult r = new ValidationResult();
        String t = title == null ? "" : title.trim();
        if (t.length() < 3 || t.length() > 80) r.addError(TITLE, "Title must be 3 to 80 characters");
        if (startsAtMillis <= 0) r.addError(WHEN, "Pick a date and time");
        else if (startsAtMillis < nowMillis - 60_000L) r.addError(WHEN, "The meeting time is in the past");
        if (durationMinutes < 15 || durationMinutes > 180) r.addError(DURATION, "Duration must be 15 to 180 minutes");
        return r;
    }

    public static ValidationResult validateAnnouncement(@Nullable String title, @Nullable String body) {
        ValidationResult r = new ValidationResult();
        String t = title == null ? "" : title.trim();
        String b = body == null ? "" : body.trim();
        if (t.length() < 3 || t.length() > 80) r.addError(TITLE, "Title must be 3 to 80 characters");
        if (b.isEmpty() || b.length() > 1000) r.addError(BODY, "Write the notice (up to 1000 characters)");
        return r;
    }
}
