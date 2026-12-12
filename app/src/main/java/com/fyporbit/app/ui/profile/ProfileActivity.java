package com.fyporbit.app.ui.profile;

import android.os.Bundle;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.validation.InputValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityProfileBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.Texts;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;
import java.util.Map;

/** My profile: details teammates and supervisors need, and skills for Idea Lab and Group Finder. */
public class ProfileActivity extends SecureActivity {

    private ActivityProfileBinding binding;

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        User me = currentUser();
        if (me == null) return;
        binding.email.setText(me.getEmail());
        binding.nameInput.setText(me.getName());
        ServiceLocator.get(this).userRepository().loadProfileFields(me.getUid(), new Callback<Map<String, Object>>() {
            @Override
            public void onSuccess(Map<String, Object> m) {
                binding.rollInput.setText(str(m.get("rollNumber")));
                binding.programInput.setText(str(m.get("program")));
                binding.aboutInput.setText(str(m.get("about")));
                Object skills = m.get("skills");
                if (skills instanceof List) {
                    StringBuilder b = new StringBuilder();
                    for (Object o : (List<?>) skills) b.append(b.length() == 0 ? "" : ", ").append(o);
                    binding.skillsInput.setText(b);
                }
            }

            @Override
            public void onError(AppError error) {
                Snackbar.make(binding.getRoot(), error.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
        binding.saveButton.setOnClickListener(v -> save(me));
    }

    private void save(User me) {
        String name = Texts.of(binding.nameInput.getText()).trim();
        ValidationResult r = InputValidator.validateSignUp(name, me.getEmail(), "Valid#Pass1", "Valid#Pass1");
        binding.nameLayout.setError(r.errorFor(ValidationResult.NAME));
        if (r.errorFor(ValidationResult.NAME) != null) return;
        List<String> skills = ProposalDraft.parseTechnologies(Texts.of(binding.skillsInput.getText()));
        binding.saveButton.setEnabled(false);
        ServiceLocator.get(this).userRepository().updateProfile(me.getUid(), name,
                Texts.of(binding.rollInput.getText()), Texts.of(binding.programInput.getText()), skills,
                Texts.of(binding.aboutInput.getText()), new Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                        binding.saveButton.setEnabled(true);
                        Snackbar.make(binding.getRoot(), R.string.profile_saved, Snackbar.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(AppError error) {
                        binding.saveButton.setEnabled(true);
                        Snackbar.make(binding.getRoot(), error.getMessage(), Snackbar.LENGTH_LONG).show();
                    }
                });
    }

    private static String str(@Nullable Object o) {
        return o instanceof String ? (String) o : "";
    }
}
