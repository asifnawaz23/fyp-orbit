package com.fyporbit.app.data.repository;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.data.model.Role;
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

    /**
     * Teacher / faculty self-registration. Creates a PENDING account with the requested role; it has
     * no permissions until the coordinator approves it (enforced by firestore.rules).
     */
    void signUpStaff(String name, String email, String password, Role requestedRole, String department,
                     String staffId, java.util.List<String> expertise, Callback<User> callback);

    /** Restores the previous session after relaunch. Delivers null when nobody is signed in. */
    void restoreSession(Callback<User> callback);

    void signOut();

    /** Sends a reset link. Always reports success for an unknown email, so accounts cannot be guessed. */
    void sendPasswordReset(String email, Callback<Void> callback);

    /** Sends (again) the verification link to the signed-in user's email. */
    void sendEmailVerification(Callback<Void> callback);

    /** True when the signed-in user has opened the verification link (reloads from the server). */
    void checkEmailVerified(Callback<Boolean> callback);

    @Nullable
    String currentUid();
}
