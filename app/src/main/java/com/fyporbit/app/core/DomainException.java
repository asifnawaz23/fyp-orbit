package com.fyporbit.app.core;

/**
 * Thrown inside a Firestore transaction when a business rule fails (slot taken, stale revision...).
 * Carries the safe user-facing error so the repository can report exactly what happened.
 */
public class DomainException extends RuntimeException {

    private final AppError error;

    public DomainException(AppError.Kind kind, String message) {
        super(message);
        this.error = new AppError(kind, message);
    }

    public AppError getError() {
        return error;
    }
}
