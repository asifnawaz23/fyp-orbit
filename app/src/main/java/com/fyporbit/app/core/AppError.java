package com.fyporbit.app.core;

/**
 * A safe, user-facing error. Raw Firebase messages are never shown, so the UI cannot leak
 * whether an email is registered or how the backend is configured.
 */
public final class AppError {

    public enum Kind {
        INVALID_CREDENTIALS,
        EMAIL_IN_USE,
        WEAK_PASSWORD,
        TOO_MANY_REQUESTS,
        NETWORK,
        PERMISSION_DENIED,
        PROFILE,
        VALIDATION,
        CONFLICT,
        CAPACITY,
        NOT_FOUND,
        UPLOAD,
        UNKNOWN
    }

    private final Kind kind;
    private final String message;

    public AppError(Kind kind, String message) {
        this.kind = kind;
        this.message = message;
    }

    public Kind getKind() {
        return kind;
    }

    public String getMessage() {
        return message;
    }

    /** Retrying makes sense for network problems only. */
    public boolean isRetryable() {
        return kind == Kind.NETWORK || kind == Kind.UPLOAD;
    }
}
