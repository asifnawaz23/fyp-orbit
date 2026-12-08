package com.fyporbit.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.fyporbit.app.BuildConfig;
import com.fyporbit.app.R;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.databinding.ActivityLoginBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.ThemePrefs;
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
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // The launch screen (WelcomeActivity) already checked the saved session; this check is quick
        // and also covers opening the login page directly (e.g. after sign-out).
        viewModel = new ViewModelProvider(this).get(LoginViewModel.class);

        setupForm();
        viewModel.getState().observe(this, this::render);
        viewModel.restoreSession(getIntent().getStringExtra(EXTRA_NOTICE));
    }

    private void setupForm() {
        binding.themeButton.setText(ThemePrefs.get(this).label);
        binding.themeButton.setOnClickListener(v -> binding.themeButton.setText(ThemePrefs.cycle(this).label));
        binding.staffAccessButton.setOnClickListener(v ->
                startActivity(new Intent(this, StaffRegisterActivity.class)));
        binding.envBadge.setVisibility(BuildConfig.USE_FIREBASE_EMULATOR ? View.VISIBLE : View.GONE);

        binding.signInButton.setOnClickListener(v -> submit());
        binding.passwordInput.setOnEditorActionListener((v, actionId, event) -> {
            boolean hardwareEnter = event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE || hardwareEnter) {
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
        Motion.flyIn(binding.headline, 0);
        Motion.flowingGradientText(binding.headline, getColor(R.color.grad_start), getColor(R.color.grad_mid), getColor(R.color.orbit_cyan));
        Motion.flyIn(binding.loginCard, 260);
        Motion.flyIn(binding.footerGroup, 420);
    }

    private void openDashboard() {
        startActivity(WelcomeActivity.route(this, DashboardActivity.class, null));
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
