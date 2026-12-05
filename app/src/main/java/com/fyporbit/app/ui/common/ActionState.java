package com.fyporbit.app.ui.common;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.validation.ValidationResult;

/** State of one user action (submit, join, review…): idle → running → success / error. Immutable. */
public final class ActionState {

    public enum Status { IDLE, RUNNING, INVALID, SUCCESS, ERROR }

    private final Status status;
    @Nullable private final String message;
    @Nullable private final ValidationResult validation;
    private final boolean retryable;

    private ActionState(Status status, @Nullable String message, @Nullable ValidationResult validation, boolean retryable) {
        this.status = status;
        this.message = message;
        this.validation = validation;
        this.retryable = retryable;
    }

    public static ActionState idle() {
        return new ActionState(Status.IDLE, null, null, false);
    }

    public static ActionState running(String message) {
        return new ActionState(Status.RUNNING, message, null, false);
    }

    public static ActionState invalid(ValidationResult v) {
        return new ActionState(Status.INVALID, null, v, false);
    }

    public static ActionState invalid(String message) {
        return new ActionState(Status.INVALID, message, null, false);
    }

    public static ActionState success(String message) {
        return new ActionState(Status.SUCCESS, message, null, false);
    }

    public static ActionState error(AppError e) {
        return new ActionState(Status.ERROR, e.getMessage(), null, e.isRetryable());
    }

    public Status getStatus() {
        return status;
    }

    @Nullable
    public String getMessage() {
        return message;
    }

    @Nullable
    public String fieldError(String field) {
        return validation == null ? null : validation.errorFor(field);
    }

    public boolean isRunning() {
        return status == Status.RUNNING;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
