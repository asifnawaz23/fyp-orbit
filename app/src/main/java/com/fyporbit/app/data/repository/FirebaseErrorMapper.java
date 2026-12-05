package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.DomainException;
import com.fyporbit.app.data.model.ProfileException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.storage.StorageException;

/**
 * Converts Firebase exceptions into safe messages. "Wrong password" and "no such user" get the
 * same message on purpose, so an attacker cannot discover which emails are registered.
 */
final class FirebaseErrorMapper {

    private FirebaseErrorMapper() {
    }

    static AppError map(Exception e) {
        // Business-rule failures raised inside our own transactions keep their exact message.
        Throwable t = e;
        for (int depth = 0; t != null && depth < 4; depth++, t = t.getCause()) {
            if (t instanceof DomainException) return ((DomainException) t).getError();
        }
        if (e instanceof StorageException) {
            int code = ((StorageException) e).getErrorCode();
            if (code == StorageException.ERROR_NOT_AUTHORIZED) {
                return new AppError(AppError.Kind.PERMISSION_DENIED, "You are not allowed to access this file.");
            }
            if (code == StorageException.ERROR_RETRY_LIMIT_EXCEEDED) {
                return new AppError(AppError.Kind.UPLOAD,
                        "No internet connection for the file transfer. Turn on WiFi or mobile data and retry.");
            }
            if (code == StorageException.ERROR_OBJECT_NOT_FOUND) {
                return new AppError(AppError.Kind.NOT_FOUND, "The PDF could not be found.");
            }
            return new AppError(AppError.Kind.UPLOAD, "File transfer failed. Check internet and retry.");
        }
        if (e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode() == FirebaseFirestoreException.Code.ABORTED) {
            return new AppError(AppError.Kind.CONFLICT, "Someone else changed this at the same time. Try again.");
        }
        if (e instanceof ProfileException) {
            return new AppError(AppError.Kind.PROFILE, e.getMessage());
        }
        if (e instanceof FirebaseAuthInvalidUserException || e instanceof FirebaseAuthInvalidCredentialsException) {
            if (e instanceof FirebaseAuthWeakPasswordException) {
                return new AppError(AppError.Kind.WEAK_PASSWORD, "Choose a stronger password.");
            }
            return new AppError(AppError.Kind.INVALID_CREDENTIALS, "Email or password is incorrect.");
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return new AppError(AppError.Kind.EMAIL_IN_USE, "An account already uses this email. Try signing in.");
        }
        if (e instanceof FirebaseTooManyRequestsException) {
            return new AppError(AppError.Kind.TOO_MANY_REQUESTS, "Too many attempts. Wait a few minutes and try again.");
        }
        if (e instanceof FirebaseNetworkException) {
            return new AppError(AppError.Kind.NETWORK, "No connection to FYP Orbit. Check internet and retry.");
        }
        if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) e).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return new AppError(AppError.Kind.PERMISSION_DENIED, "You are not allowed to do this.");
            }
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return new AppError(AppError.Kind.NETWORK, "Server unreachable. Check internet and retry.");
            }
        }
        return new AppError(AppError.Kind.UNKNOWN, "Something went wrong. Please try again.");
    }
}
