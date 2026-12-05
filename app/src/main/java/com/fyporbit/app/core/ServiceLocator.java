package com.fyporbit.app.core;

import android.content.Context;

import com.fyporbit.app.BuildConfig;
import com.fyporbit.app.core.security.Clock;
import com.fyporbit.app.core.security.LoginAttemptLimiter;
import com.fyporbit.app.core.security.PrefsAttemptStore;
import com.fyporbit.app.core.security.SessionGuard;
import com.fyporbit.app.data.repository.AuthRepository;
import com.fyporbit.app.data.repository.FirebaseAuthRepository;
import com.fyporbit.app.data.repository.FirestoreUserRepository;
import com.fyporbit.app.data.repository.UserRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Singleton that builds and shares app-wide objects in one place, so Activities never
 * create Firebase clients themselves. Tests can swap in fakes with {@link #overrideAuth}.
 */
public final class ServiceLocator {

    private static volatile ServiceLocator instance;

    private final SessionManager sessionManager = new SessionManager();
    private final SessionGuard sessionGuard;
    private final LoginAttemptLimiter loginLimiter;
    private AuthRepository authRepository;

    private ServiceLocator(Context appContext) {
        sessionGuard = new SessionGuard(Clock.SYSTEM, BuildConfig.INACTIVITY_TIMEOUT_MS);
        loginLimiter = new LoginAttemptLimiter(new PrefsAttemptStore(appContext), Clock.SYSTEM,
                BuildConfig.MAX_LOGIN_ATTEMPTS);
    }

    public static ServiceLocator get(Context context) {
        if (instance == null) {
            synchronized (ServiceLocator.class) {
                if (instance == null) instance = new ServiceLocator(context.getApplicationContext());
            }
        }
        return instance;
    }

    public synchronized AuthRepository authRepository() {
        if (authRepository == null) {
            UserRepository users = new FirestoreUserRepository(FirebaseFirestore.getInstance());
            authRepository = new FirebaseAuthRepository(FirebaseAuth.getInstance(), users);
        }
        return authRepository;
    }

    public SessionManager sessionManager() {
        return sessionManager;
    }

    public SessionGuard sessionGuard() {
        return sessionGuard;
    }

    public LoginAttemptLimiter loginLimiter() {
        return loginLimiter;
    }

    /** For instrumentation tests only. */
    public synchronized void overrideAuth(AuthRepository fake) {
        authRepository = fake;
    }
}
