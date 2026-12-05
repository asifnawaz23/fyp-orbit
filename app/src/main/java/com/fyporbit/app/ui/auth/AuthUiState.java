package com.fyporbit.app.ui.auth;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.User;

/**
 * Immutable snapshot of the login / sign-up screen. The Activity only renders it;
 * all decisions are made in the ViewModel.
 */
public final class AuthUiState {

    public enum Status { RESTORING, IDLE, INVALID, LOADING, LOCKED, ERROR, SUCCESS }

    private final Status status;
    @Nullable private final ValidationResult validation;
    @Nullable private final String message;
    @Nullable private final User user;
    private final long lockMillis;
    private final boolean retryable;

    private AuthUiState(Status status, @Nullable ValidationResult validation, @Nullable String message,
                        @Nullable User user, long lockMillis, boolean retryable) {
        this.status = status;
        this.validation = validation;
        this.message = message;
        this.user = user;
        this.lockMillis = lockMillis;
        this.retryable = retryable;
    }

    public static AuthUiState restoring() {
        return new AuthUiState(Status.RESTORING, null, null, null, 0, false);
    }

    public static AuthUiState idle(@Nullable String notice) {
        return new AuthUiState(Status.IDLE, null, notice, null, 0, false);
    }

    public static AuthUiState invalid(ValidationResult validation) {
        return new AuthUiState(Status.INVALID, validation, null, null, 0, false);
    }

    public static AuthUiState loading() {
        return new AuthUiState(Status.LOADING, null, null, null, 0, false);
    }

    public static AuthUiState locked(long lockMillis) {
        return new AuthUiState(Status.LOCKED, null, null, null, lockMillis, false);
    }

    public static AuthUiState error(String message, boolean retryable) {
        return new AuthUiState(Status.ERROR, null, message, null, 0, retryable);
    }

    public static AuthUiState success(User user) {
        return new AuthUiState(Status.SUCCESS, null, null, user, 0, false);
    }

    public Status getStatus() {
        return status;
    }

    @Nullable
    public String fieldError(String field) {
        return validation == null ? null : validation.errorFor(field);
    }

    @Nullable
    public String getMessage() {
        return message;
    }

    @Nullable
    public User getUser() {
        return user;
    }

    public long getLockMillis() {
        return lockMillis;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public boolean isBusy() {
        return status == Status.LOADING || status == Status.RESTORING;
    }
}
