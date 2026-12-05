package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

/**
 * Proposal state machine (stored in proposals/{pid}.status):
 * NONE → SUBMITTED → CHANGES_REQUESTED → SUBMITTED → … → APPROVED or REJECTED.
 * The same transitions are enforced again on the server by firestore.rules.
 */
public enum ProposalStatus {
    NONE("none", "Not submitted"),
    SUBMITTED("submitted", "Waiting for review"),
    CHANGES_REQUESTED("changes_requested", "Changes requested"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected");

    private final String storedValue;
    private final String label;

    ProposalStatus(String storedValue, String label) {
        this.storedValue = storedValue;
        this.label = label;
    }

    public String getStoredValue() {
        return storedValue;
    }

    public String getLabel() {
        return label;
    }

    /** A student may send a (new) revision only before the first submission or after a change request. */
    public boolean canStudentSubmit() {
        return this == NONE || this == CHANGES_REQUESTED;
    }

    /** The committee reviews only a submitted revision. */
    public boolean canCommitteeReview() {
        return this == SUBMITTED;
    }

    public boolean isFinal() {
        return this == APPROVED || this == REJECTED;
    }

    public static ProposalStatus fromStoredValue(@Nullable String value) {
        if (value != null) {
            for (ProposalStatus s : values()) {
                if (s.storedValue.equals(value)) return s;
            }
        }
        return NONE;
    }

    /** Status that a review outcome moves the proposal to. */
    public static ProposalStatus after(ReviewOutcome outcome) {
        switch (outcome) {
            case APPROVED:
                return APPROVED;
            case REJECTED:
                return REJECTED;
            case CHANGES_REQUESTED:
            default:
                return CHANGES_REQUESTED;
        }
    }
}
