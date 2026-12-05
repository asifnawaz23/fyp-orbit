package com.fyporbit.app.data.repository;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.data.model.User;

/**
 * Everything the UI may ask about identity. Screens depend on this interface,
 * not on Firebase, so a fake can replace it in tests (Abstraction / Dependency Inversion).
 */
public interface AuthRepository {

    /** Signs in and loads the role profile. A user without a valid profile is signed out again. */
    void signIn(String email, String password, Callback<User> callback);

    /** Creates a STUDENT account only. Staff roles are provisioned by a trusted admin. */
    void signUpStudent(String name, String email, String password, Callback<User> callback);

    /** Restores the previous session after relaunch. Delivers null when nobody is signed in. */
    void restoreSession(Callback<User> callback);

    void signOut();

    @Nullable
    String currentUid();
}
