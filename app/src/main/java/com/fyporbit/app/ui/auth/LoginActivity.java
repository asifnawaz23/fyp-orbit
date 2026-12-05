package com.fyporbit.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.Nullable;
import androidx.core.splashscreen.SplashScreen;
import androidx.lifecycle.ViewModelProvider;

import com.fyporbit.app.BuildConfig;
import com.fyporbit.app.R;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.databinding.ActivityLoginBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.dashboard.DashboardActivity;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.snackbar.Snackbar;

/**
 * Entry screen. Shows the splash while a previous session is restored, then either jumps to the
 * role dashboard or shows the animated login form.
 */
public class LoginActivity extends SecureActivity {

    private ActivityLoginBinding binding;
    private LoginViewModel viewModel;
    private CountDownTimer lockTimer;
    private boolean formShown;

    @Override
    protected boolean requiresSession() {
        return false;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(LoginViewModel.class);
        // Keep the splash on screen until we know whether a session exists.
        splash.setKeepOnScreenCondition(() -> {
            AuthUiState s = viewModel.getState().getValue();
            return s == null || s.getStatus() == AuthUiState.Status.RESTORING;
        });

        setupForm();
        viewModel.getState().observe(this, this::render);
        viewModel.restoreSession(getIntent().getStringExtra(EXTRA_NOTICE));
    }

    private void setupForm() {
        Motion.gradientText(binding.appTitle, getColor(R.color.orbit_cyan), getColor(R.color.orbit_violet));
        binding.envBadge.setVisibility(BuildConfig.USE_FIREBASE_EMULATOR ? View.VISIBLE : View.GONE);

        binding.signInButton.setOnClickListener(v -> submit());
        binding.passwordInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
        binding.createAccountButton.setOnClickListener(v ->
                startActivity(new Intent(this, SignUpActivity.class)));

        // Clear a field's error as soon as the user starts fixing it.
        binding.emailInput.addTextChangedListener(new ClearErrorWatcher(() -> binding.emailLayout.setError(null)));
        binding.passwordInput.addTextChangedListener(new ClearErrorWatcher(() -> binding.passwordLayout.setError(null)));
    }

    private void submit() {
        viewModel.signIn(text(binding.emailInput.getText()), text(binding.passwordInput.getText()));
    }

    private void render(AuthUiState state) {
        if (state.getStatus() == AuthUiState.Status.SUCCESS) {
            openDashboard();
            return;
        }
        if (state.getStatus() != AuthUiState.Status.RESTORING) showFormOnce();

        boolean busy = state.isBusy();
        boolean locked = state.getStatus() == AuthUiState.Status.LOCKED;
        binding.signInButton.setEnabled(!busy && !locked);
        binding.signInButton.setText(busy ? "" : getString(R.string.action_sign_in));
        binding.signInProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.emailInput.setEnabled(!busy);
        binding.passwordInput.setEnabled(!busy);

        binding.emailLayout.setError(state.fieldError(ValidationResult.EMAIL));
        binding.passwordLayout.setError(state.fieldError(ValidationResult.PASSWORD));

        binding.formMessage.setVisibility(View.GONE);
        switch (state.getStatus()) {
            case INVALID:
                Motion.shake(binding.loginCard);
                if (state.fieldError(ValidationResult.EMAIL) != null) binding.emailInput.requestFocus();
                else binding.passwordInput.requestFocus();
                break;
            case ERROR:
                showMessage(state.getMessage(), R.color.status_error);
                Motion.shake(binding.loginCard);
                if (state.isRetryable()) {
                    Snackbar.make(binding.getRoot(), R.string.network_retry_hint, Snackbar.LENGTH_LONG)
                            .setAction(R.string.action_retry, v -> submit()).show();
                }
                break;
            case LOCKED:
                startLockCountdown(state.getLockMillis());
                break;
            case IDLE:
                if (state.getMessage() != null) showMessage(state.getMessage(), R.color.status_warning);
                break;
            default:
                break;
        }
    }

    private void showMessage(@Nullable String message, int colorRes) {
        if (message == null) return;
        binding.formMessage.setText(message);
        binding.formMessage.setTextColor(getColor(colorRes));
        binding.formMessage.setVisibility(View.VISIBLE);
    }

    private void startLockCountdown(long millis) {
        if (lockTimer != null) lockTimer.cancel();
        lockTimer = new CountDownTimer(millis, 1000) {
            @Override
            public void onTick(long remaining) {
                showMessage(getString(R.string.login_locked, (int) Math.ceil(remaining / 1000.0)),
                        R.color.status_warning);
            }

            @Override
            public void onFinish() {
                viewModel.unlock();
            }
        }.start();
    }

    private void showFormOnce() {
        if (formShown) return;
        formShown = true;
        Motion.flyIn(binding.appTitle, 0);
        Motion.flyIn(binding.appTagline, 120);
        Motion.flyIn(binding.loginCard, 260);
        Motion.flyIn(binding.footerGroup, 420);
    }

    private void openDashboard() {
        Intent intent = new Intent(this, DashboardActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(R.anim.orbit_enter, R.anim.orbit_exit);
        finish();
    }

    @Override
    protected void onDestroy() {
        if (lockTimer != null) lockTimer.cancel();
        super.onDestroy();
    }

    static String text(@Nullable Editable editable) {
        return editable == null ? "" : editable.toString();
    }

    /** Small reusable TextWatcher: runs one action whenever the text changes. */
    static final class ClearErrorWatcher implements TextWatcher {
        private final Runnable onChange;

        ClearErrorWatcher(Runnable onChange) {
            this.onChange = onChange;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            onChange.run();
        }

        @Override
        public void afterTextChanged(Editable s) {
        }
    }
}
