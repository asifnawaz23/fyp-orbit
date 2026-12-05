package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

/** Committee decision on one revision. */
public enum ReviewOutcome {
    APPROVED("approved", "Approve"),
    CHANGES_REQUESTED("changes_requested", "Request changes"),
    REJECTED("rejected", "Reject");

    private final String storedValue;
    private final String actionLabel;

    ReviewOutcome(String storedValue, String actionLabel) {
        this.storedValue = storedValue;
        this.actionLabel = actionLabel;
    }

    public String getStoredValue() {
        return storedValue;
    }

    public String getActionLabel() {
        return actionLabel;
    }

    /** A student must be told what to fix or why it was rejected. */
    public boolean requiresRemark() {
        return this != APPROVED;
    }

    @Nullable
    public static ReviewOutcome fromStoredValue(@Nullable String value) {
        for (ReviewOutcome o : values()) {
            if (o.storedValue.equals(value)) return o;
        }
        return null;
    }
}
