package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

/**
 * Task state machine (groups/{gid}/tasks/{tid}.status):
 * OPEN → IN_PROGRESS → SUBMITTED → APPROVED, or SUBMITTED → NEEDS_CHANGES → IN_PROGRESS / SUBMITTED.
 * Students move work forward; only the assigned supervisor approves or asks for changes.
 * firestore.rules enforces exactly the same transitions on the server.
 */
public enum TaskStatus {
    OPEN("open", "Open"),
    IN_PROGRESS("in_progress", "In progress"),
    SUBMITTED("submitted", "Submitted"),
    APPROVED("approved", "Approved"),
    NEEDS_CHANGES("needs_changes", "Needs changes");

    private final String storedValue;
    private final String label;

    TaskStatus(String storedValue, String label) {
        this.storedValue = storedValue;
        this.label = label;
    }

    public String getStoredValue() {
        return storedValue;
    }

    public String getLabel() {
        return label;
    }

    /** Moves a group member may make. */
    public boolean studentCanMoveTo(TaskStatus next) {
        switch (this) {
            case OPEN:
                return next == IN_PROGRESS || next == SUBMITTED;
            case IN_PROGRESS:
                return next == SUBMITTED;
            case NEEDS_CHANGES:
                return next == IN_PROGRESS || next == SUBMITTED;
            default:
                return false; // SUBMITTED waits for review, APPROVED is final
        }
    }

    /** The supervisor reviews only submitted work. */
    public boolean supervisorCanReview() {
        return this == SUBMITTED;
    }

    public boolean isDone() {
        return this == APPROVED;
    }

    public static TaskStatus fromStoredValue(@Nullable String value) {
        if (value != null) {
            for (TaskStatus s : values()) if (s.storedValue.equals(value)) return s;
        }
        return OPEN;
    }
}
