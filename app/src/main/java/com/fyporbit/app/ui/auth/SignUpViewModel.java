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
import com.fyporbit.app.core.validation.InputValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.AuthRepository;

/** Student self-registration. There is deliberately no role field: the account is always a student. */
public class SignUpViewModel extends AndroidViewModel {

    private final AuthRepository auth;
    private final SessionManager session;
    private final MutableLiveData<AuthUiState> state = new MutableLiveData<>(AuthUiState.idle(null));

    public SignUpViewModel(@NonNull Application application) {
        super(application);
        ServiceLocator locator = ServiceLocator.get(application);
        auth = locator.authRepository();
        session = locator.sessionManager();
    }

    public LiveData<AuthUiState> getState() {
        return state;
    }

    public void signUp(@Nullable String name, @Nullable String email, @Nullable String password,
                       @Nullable String confirm) {
        AuthUiState current = state.getValue();
        if (current != null && current.isBusy()) return;

        ValidationResult validation = InputValidator.validateSignUp(name, email, password, confirm,
                com.fyporbit.app.BuildConfig.UNIVERSITY_EMAIL_DOMAINS);
        if (!validation.isValid()) {
            state.setValue(AuthUiState.invalid(validation));
            return;
        }
        state.setValue(AuthUiState.loading());
        String cleanName = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        auth.signUpStudent(cleanName, InputValidator.normalizeEmail(email), password, new Callback<User>() {
            @Override
            public void onSuccess(User user) {
                session.start(user);
                state.setValue(AuthUiState.success(user));
            }

            @Override
            public void onError(AppError error) {
                state.setValue(AuthUiState.error(error.getMessage(), error.isRetryable()));
            }
        });
    }
}
