package com.fyporbit.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.fyporbit.app.R;
import com.fyporbit.app.core.validation.InputValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.databinding.ActivitySignUpBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.dashboard.DashboardActivity;
import com.fyporbit.app.ui.widget.Motion;

/** Student-only registration with a live password strength meter. */
public class SignUpActivity extends SecureActivity {

    private static final int[] STRENGTH_LABELS = {
            R.string.strength_none, R.string.strength_weak, R.string.strength_fair,
            R.string.strength_good, R.string.strength_strong};
    private static final int[] STRENGTH_COLORS = {
            R.color.text_muted, R.color.status_error, R.color.status_warning,
            R.color.orbit_cyan, R.color.status_success};

    private ActivitySignUpBinding binding;
    private SignUpViewModel viewModel;

    @Override
    protected boolean requiresSession() {
        return false;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySignUpBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(SignUpViewModel.class);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.createButton.setOnClickListener(v -> viewModel.signUp(
                LoginActivity.text(binding.nameInput.getText()),
                LoginActivity.text(binding.emailInput.getText()),
                LoginActivity.text(binding.passwordInput.getText()),
                LoginActivity.text(binding.confirmInput.getText())));
        binding.passwordInput.addTextChangedListener(new LoginActivity.ClearErrorWatcher(() -> {
            binding.passwordLayout.setError(null);
            updateStrength(LoginActivity.text(binding.passwordInput.getText()));
        }));
        binding.nameInput.addTextChangedListener(new LoginActivity.ClearErrorWatcher(() -> binding.nameLayout.setError(null)));
        binding.emailInput.addTextChangedListener(new LoginActivity.ClearErrorWatcher(() -> binding.emailLayout.setError(null)));
        binding.confirmInput.addTextChangedListener(new LoginActivity.ClearErrorWatcher(() -> binding.confirmLayout.setError(null)));
        updateStrength("");

        if (savedInstanceState == null) Motion.flyIn(binding.signUpCard, 80);
        viewModel.getState().observe(this, this::render);
    }

    private void updateStrength(String password) {
        int score = InputValidator.passwordStrength(password);
        binding.strengthMeter.setProgressCompat(score * 25, true);
        binding.strengthMeter.setIndicatorColor(getColor(STRENGTH_COLORS[score]));
        binding.strengthLabel.setText(STRENGTH_LABELS[score]);
        binding.strengthLabel.setTextColor(getColor(STRENGTH_COLORS[score]));
    }

    private void render(AuthUiState state) {
        if (state.getStatus() == AuthUiState.Status.SUCCESS) {
            Intent intent = new Intent(this, DashboardActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        boolean busy = state.isBusy();
        binding.createButton.setEnabled(!busy);
        binding.createButton.setText(busy ? "" : getString(R.string.action_create_account));
        binding.createProgress.setVisibility(busy ? View.VISIBLE : View.GONE);

        binding.nameLayout.setError(state.fieldError(ValidationResult.NAME));
        binding.emailLayout.setError(state.fieldError(ValidationResult.EMAIL));
        binding.passwordLayout.setError(state.fieldError(ValidationResult.PASSWORD));
        binding.confirmLayout.setError(state.fieldError(ValidationResult.CONFIRM));

        if (state.getStatus() == AuthUiState.Status.ERROR && state.getMessage() != null) {
            binding.formMessage.setText(state.getMessage());
            binding.formMessage.setVisibility(View.VISIBLE);
            Motion.shake(binding.signUpCard);
        } else {
            binding.formMessage.setVisibility(View.GONE);
            if (state.getStatus() == AuthUiState.Status.INVALID) Motion.shake(binding.signUpCard);
        }
    }
}
