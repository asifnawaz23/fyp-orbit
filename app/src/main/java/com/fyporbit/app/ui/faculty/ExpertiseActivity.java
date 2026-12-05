package com.fyporbit.app.ui.faculty;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.data.model.Faculty;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.Supervisor;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityExpertiseBinding;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.base.SecureActivity;
import com.google.android.material.snackbar.Snackbar;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Faculty / supervisor maintain expertise and availability. The committee sees these values when
 * allocating. Role, cap and assignments are NOT editable here (blocked again by firestore.rules).
 */
public class ExpertiseActivity extends SecureActivity {

    private ActivityExpertiseBinding binding;
    private boolean saving;

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.FACULTY, Role.SUPERVISOR));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityExpertiseBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        User user = currentUser();
        if (user == null) return;

        if (savedInstanceState == null) {
            List<String> expertise = Collections.emptyList();
            boolean available = true;
            if (user instanceof Faculty) {
                expertise = ((Faculty) user).getExpertise();
                available = ((Faculty) user).isAvailable();
            } else if (user instanceof Supervisor) {
                expertise = ((Supervisor) user).getExpertise();
                available = ((Supervisor) user).isAvailable();
            }
            binding.expertiseInput.setText(String.join(", ", expertise));
            binding.availableSwitch.setChecked(available);
        }
        binding.saveButton.setOnClickListener(v -> save(user));
    }

    private void save(User user) {
        if (saving) return;
        List<String> expertise = ProposalDraft.parseTechnologies(Texts.of(binding.expertiseInput.getText()));
        if (expertise.size() > 20) {
            binding.expertiseLayout.setError(getString(R.string.expertise_too_many));
            return;
        }
        binding.expertiseLayout.setError(null);
        saving = true;
        binding.saveButton.setEnabled(false);
        binding.saveProgress.setVisibility(View.VISIBLE);
        ServiceLocator locator = ServiceLocator.get(this);
        locator.userRepository().updateExpertise(user.getUid(), expertise, binding.availableSwitch.isChecked(),
                new Callback<User>() {
                    @Override
                    public void onSuccess(User updated) {
                        saving = false;
                        locator.sessionManager().start(updated);
                        binding.saveButton.setEnabled(true);
                        binding.saveProgress.setVisibility(View.GONE);
                        Snackbar.make(binding.getRoot(), R.string.expertise_saved, Snackbar.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(AppError error) {
                        saving = false;
                        binding.saveButton.setEnabled(true);
                        binding.saveProgress.setVisibility(View.GONE);
                        Snackbar.make(binding.getRoot(), error.getMessage(), Snackbar.LENGTH_LONG).show();
                    }
                });
    }
}
