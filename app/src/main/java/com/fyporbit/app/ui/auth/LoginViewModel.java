package com.fyporbit.app.ui.auth;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.SessionManager;
import com.fyporbit.app.core.security.LoginAttemptLimiter;
import com.fyporbit.app.core.validation.InputValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.AuthRepository;

/** Login screen logic. Survives rotation, so an in-flight sign-in is never sent twice. */
public class LoginViewModel extends AndroidViewModel {

    private final AuthRepository auth;
    private final LoginAttemptLimiter limiter;
    private final SessionManager session;
    private final MutableLiveData<AuthUiState> state = new MutableLiveData<>();
    private boolean restoreStarted;

    public LoginViewModel(@NonNull Application application) {
        super(application);
        ServiceLocator locator = ServiceLocator.get(application);
        auth = locator.authRepository();
        limiter = locator.loginLimiter();
        session = locator.sessionManager();
    }

    public LiveData<AuthUiState> getState() {
        return state;
    }

    /** Called once when the screen opens: resume the previous session if there is one. */
    public void restoreSession(@Nullable String notice) {
        if (restoreStarted) return;
        restoreStarted = true;
        if (session.peekUser() != null) {
            state.setValue(AuthUiState.success(session.peekUser()));
            return;
        }
        state.setValue(AuthUiState.restoring());
        auth.restoreSession(new Callback<User>() {
            @Override
            public void onSuccess(User user) {
                if (user == null) {
                    state.setValue(limiter.isLocked()
                            ? AuthUiState.locked(limiter.remainingLockMillis())
                            : AuthUiState.idle(notice));
                } else {
                    session.start(user);
                    state.setValue(AuthUiState.success(user));
                }
            }

            @Override
            public void onError(AppError error) {
                state.setValue(AuthUiState.error(error.getMessage(), false));
            }
        });
    }

    public void signIn(@Nullable String email, @Nullable String password) {
        AuthUiState current = state.getValue();
        if (current != null && current.isBusy()) return; // duplicate tap while a request is running

        if (limiter.isLocked()) {
            state.setValue(AuthUiState.locked(limiter.remainingLockMillis()));
            return;
        }
        ValidationResult validation = InputValidator.validateLogin(email, password);
        if (!validation.isValid()) {
            state.setValue(AuthUiState.invalid(validation));
            return;
        }

        state.setValue(AuthUiState.loading());
        auth.signIn(InputValidator.normalizeEmail(email), password, new Callback<User>() {
            @Override
            public void onSuccess(User user) {
                limiter.recordSuccess();
                session.start(user);
                state.setValue(AuthUiState.success(user));
            }

            @Override
            public void onError(AppError error) {
                if (error.getKind() == AppError.Kind.INVALID_CREDENTIALS && limiter.recordFailure()) {
                    state.setValue(AuthUiState.locked(limiter.remainingLockMillis()));
                    return;
                }
                String message = error.getMessage();
                if (error.getKind() == AppError.Kind.INVALID_CREDENTIALS) {
                    int left = limiter.attemptsLeft();
                    message = message + " " + left + (left == 1 ? " attempt" : " attempts") + " left.";
                }
                state.setValue(AuthUiState.error(message, error.isRetryable()));
            }
        });
    }

    /** Lock countdown finished. */
    public void unlock() {
        if (!limiter.isLocked()) state.setValue(AuthUiState.idle(null));
    }
}
