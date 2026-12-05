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
