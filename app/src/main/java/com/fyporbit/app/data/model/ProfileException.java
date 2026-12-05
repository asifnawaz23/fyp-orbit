package com.fyporbit.app.data.model;

/** Thrown when a users/{uid} document is missing, disabled or malformed. The app must not guess a role. */
public class ProfileException extends Exception {

    public enum Reason { MISSING, INACTIVE, UNKNOWN_ROLE, INVALID_FIELDS }

    private final Reason reason;

    public ProfileException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
