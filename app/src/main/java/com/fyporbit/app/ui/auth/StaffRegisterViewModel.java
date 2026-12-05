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
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.AuthRepository;

/** Teacher / faculty access request. The account starts as PENDING until the coordinator approves. */
public class StaffRegisterViewModel extends AndroidViewModel {

    private final AuthRepository auth;
    private final SessionManager session;
    private final MutableLiveData<AuthUiState> state = new MutableLiveData<>(AuthUiState.idle(null));

    public StaffRegisterViewModel(@NonNull Application application) {
        super(application);
        ServiceLocator locator = ServiceLocator.get(application);
        auth = locator.authRepository();
        session = locator.sessionManager();
    }

    public LiveData<AuthUiState> getState() {
        return state;
    }

    public void submit(@Nullable String name, @Nullable String email, @Nullable String password,
                       @Nullable String confirm, @Nullable Role role, @Nullable String department,
                       @Nullable String staffId, @Nullable String expertiseText) {
        AuthUiState current = state.getValue();
        if (current != null && current.isBusy()) return; // duplicate tap
        ValidationResult v = InputValidator.validateStaffRequest(name, email, password, confirm, role, department, staffId);
        if (!v.isValid()) {
            state.setValue(AuthUiState.invalid(v));
            return;
        }
        state.setValue(AuthUiState.loading());
        String cleanName = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        auth.signUpStaff(cleanName, InputValidator.normalizeEmail(email), password, role,
                department == null ? "" : department, staffId == null ? "" : staffId,
                ProposalDraft.parseTechnologies(expertiseText), new Callback<User>() {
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
