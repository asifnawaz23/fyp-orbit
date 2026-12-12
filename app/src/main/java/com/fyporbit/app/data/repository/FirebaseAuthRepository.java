package com.fyporbit.app.data.repository;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/** Firebase Authentication implementation of {@link AuthRepository}. */
public class FirebaseAuthRepository implements AuthRepository {

    private final FirebaseAuth auth;
    private final UserRepository users;

    public FirebaseAuthRepository(FirebaseAuth auth, UserRepository users) {
        this.auth = auth;
        this.users = users;
    }

    @Override
    public void signIn(String email, String password, Callback<User> callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser fbUser = result.getUser();
                    if (fbUser == null) {
                        callback.onError(new AppError(AppError.Kind.UNKNOWN, "Sign-in did not complete. Try again."));
                        return;
                    }
                    loadProfileOrSignOut(fbUser.getUid(), callback);
                })
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void signUpStudent(String name, String email, String password, Callback<User> callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser fbUser = result.getUser();
                    if (fbUser == null) {
                        callback.onError(new AppError(AppError.Kind.UNKNOWN, "Account creation did not complete."));
                        return;
                    }
                    users.createStudentProfile(fbUser.getUid(), name, email, new Callback<User>() {
                        @Override
                        public void onSuccess(User value) {
                            fbUser.sendEmailVerification();   // best effort; the dashboard can resend
                            callback.onSuccess(value);
                        }

                        @Override
                        public void onError(AppError error) {
                            // Recovery: do not leave a login without a profile behind.
                            fbUser.delete().addOnCompleteListener(task -> {
                                auth.signOut();
                                callback.onError(error);
                            });
                        }
                    });
                })
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void signUpStaff(String name, String email, String password, Role requestedRole, String department,
                            String staffId, java.util.List<String> expertise, Callback<User> callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser fbUser = result.getUser();
                    if (fbUser == null) {
                        callback.onError(new AppError(AppError.Kind.UNKNOWN, "Account creation did not complete."));
                        return;
                    }
                    users.createStaffRequest(fbUser.getUid(), name, email, requestedRole, department, staffId,
                            expertise, new Callback<User>() {
                                @Override
                                public void onSuccess(User value) {
                                    callback.onSuccess(value);
                                }

                                @Override
                                public void onError(AppError error) {
                                    // Recovery: never leave a login without a profile behind.
                                    fbUser.delete().addOnCompleteListener(task -> {
                                        auth.signOut();
                                        callback.onError(error);
                                    });
                                }
                            });
                })
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void restoreSession(Callback<User> callback) {
        FirebaseUser fbUser = auth.getCurrentUser();
        if (fbUser == null) {
            callback.onSuccess(null);
            return;
        }
        // reload() asks the server whether the account still exists and is enabled.
        fbUser.reload()
                .addOnSuccessListener(unused -> loadProfileOrSignOut(fbUser.getUid(), callback))
                .addOnFailureListener(e -> {
                    AppError error = FirebaseErrorMapper.map(e);
                    if (!error.isRetryable()) auth.signOut();
                    callback.onError(error);
                });
    }

    @Override
    public void sendPasswordReset(String email, Callback<Void> callback) {
        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> {
                    AppError err = FirebaseErrorMapper.map(e);
                    // unknown email: answer exactly like success (no account enumeration)
                    if (err.getKind() == AppError.Kind.NETWORK || err.getKind() == AppError.Kind.TOO_MANY_REQUESTS) {
                        callback.onError(err);
                    } else {
                        callback.onSuccess(null);
                    }
                });
    }

    @Override
    public void sendEmailVerification(Callback<Void> callback) {
        FirebaseUser u = auth.getCurrentUser();
        if (u == null) {
            callback.onError(new AppError(AppError.Kind.PROFILE, "Sign in first."));
            return;
        }
        u.sendEmailVerification().addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void checkEmailVerified(Callback<Boolean> callback) {
        FirebaseUser u = auth.getCurrentUser();
        if (u == null) {
            callback.onSuccess(false);
            return;
        }
        u.reload().addOnSuccessListener(v -> callback.onSuccess(auth.getCurrentUser() != null
                        && auth.getCurrentUser().isEmailVerified()))
                .addOnFailureListener(e -> callback.onSuccess(u.isEmailVerified()));
    }

    @Override
    public void signOut() {
        auth.signOut();
    }

    @Nullable
    @Override
    public String currentUid() {
        FirebaseUser fbUser = auth.getCurrentUser();
        return fbUser == null ? null : fbUser.getUid();
    }

    private void loadProfileOrSignOut(String uid, Callback<User> callback) {
        users.loadProfile(uid, new Callback<User>() {
            @Override
            public void onSuccess(User value) {
                callback.onSuccess(value);
            }

            @Override
            public void onError(AppError error) {
                if (!error.isRetryable()) auth.signOut();
                callback.onError(error);
            }
        });
    }
}
