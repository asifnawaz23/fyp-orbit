package com.fyporbit.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.fyporbit.app.R;
import com.fyporbit.app.core.validation.InputValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.databinding.ActivityStaffRegisterBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.dashboard.DashboardActivity;
import com.fyporbit.app.ui.widget.Motion;

/**
 * Staff portal registration for teachers / faculty. The person chooses the role they need
 * (Faculty, Supervisor or Committee); the account is created as "pending" and gets that role only
 * after the FYP coordinator approves it in Staff Requests.
 */
public class StaffRegisterActivity extends SecureActivity {

    private ActivityStaffRegisterBinding binding;
    private StaffRegisterViewModel viewModel;
    @Nullable private Role chosenRole;

    @Override
    protected boolean requiresSession() {
        return false;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityStaffRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        viewModel = new ViewModelProvider(this).get(StaffRegisterViewModel.class);

        Role[] roles = Role.requestableStaffRoles();
        String[] labels = new String[roles.length];
        for (int i = 0; i < roles.length; i++) labels[i] = roles[i].getDisplayName();
        binding.roleInput.setSimpleItems(labels);
        binding.roleInput.setOnItemClickListener((parent, view, position, id) -> {
            chosenRole = roles[position];
            binding.roleLayout.setError(null);
        });

        for (com.google.android.material.textfield.TextInputLayout l : new com.google.android.material.textfield.TextInputLayout[]{
                binding.nameLayout, binding.emailLayout, binding.departmentLayout, binding.staffIdLayout,
                binding.passwordLayout, binding.confirmLayout}) {
            Texts.clearErrorOnEdit(l);
        }
        binding.submitButton.setOnClickListener(v -> viewModel.submit(
                Texts.of(binding.nameInput.getText()), Texts.of(binding.emailInput.getText()),
                Texts.of(binding.passwordInput.getText()), Texts.of(binding.confirmInput.getText()),
                chosenRole, Texts.of(binding.departmentInput.getText()), Texts.of(binding.staffIdInput.getText()),
                Texts.of(binding.expertiseInput.getText())));
        if (savedInstanceState == null) Motion.flyIn(binding.formCard, 80);
        viewModel.getState().observe(this, this::render);
    }

    private void render(AuthUiState s) {
        if (s.getStatus() == AuthUiState.Status.SUCCESS) {
            Intent intent = new Intent(this, DashboardActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        boolean busy = s.isBusy();
        binding.submitButton.setEnabled(!busy);
        binding.submitButton.setText(busy ? "" : getString(R.string.action_request_access));
        binding.submitProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.nameLayout.setError(s.fieldError(ValidationResult.NAME));
        binding.emailLayout.setError(s.fieldError(ValidationResult.EMAIL));
        binding.passwordLayout.setError(s.fieldError(ValidationResult.PASSWORD));
        binding.confirmLayout.setError(s.fieldError(ValidationResult.CONFIRM));
        binding.roleLayout.setError(s.fieldError(InputValidator.STAFF_ROLE));
        binding.departmentLayout.setError(s.fieldError(InputValidator.DEPARTMENT));
        binding.staffIdLayout.setError(s.fieldError(InputValidator.STAFF_ID));
        if (s.getStatus() == AuthUiState.Status.ERROR && s.getMessage() != null) {
            binding.formMessage.setText(s.getMessage());
            binding.formMessage.setVisibility(View.VISIBLE);
            Motion.shake(binding.formCard);
        } else {
            binding.formMessage.setVisibility(View.GONE);
            if (s.getStatus() == AuthUiState.Status.INVALID) Motion.shake(binding.formCard);
        }
    }
}
