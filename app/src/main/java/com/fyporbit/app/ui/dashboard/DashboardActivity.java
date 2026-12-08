package com.fyporbit.app.ui.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;

import com.fyporbit.app.BuildConfig;
import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.JourneyStage;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.DashboardTile;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityDashboardBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.ThemePrefs;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.Calendar;

/**
 * One dashboard Activity for all five roles. It never checks "if student ... else if supervisor";
 * it asks the User object for its tiles and focus line (Polymorphism).
 */
public class DashboardActivity extends SecureActivity {

    private ActivityDashboardBinding binding;
    private TileAdapter adapter;
    private Subscription groupSub = Subscription.NONE;
    private Subscription proposalSub = Subscription.NONE;
    @Nullable private Group group;
    @Nullable private Proposal proposal;
    @Nullable private String watchedUid;

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        adapter = new TileAdapter(this::onTileClick);
        binding.tileGrid.setLayoutManager(new GridLayoutManager(this, 2));
        binding.tileGrid.setAdapter(adapter);
        binding.tileGrid.setNestedScrollingEnabled(false);
        binding.signOutButton.setOnClickListener(v -> confirmSignOut());
        binding.themeButton.setText(ThemePrefs.get(this).label);
        binding.themeButton.setOnClickListener(v -> binding.themeButton.setText(ThemePrefs.cycle(this).label));
        binding.envBadge.setVisibility(BuildConfig.USE_FIREBASE_EMULATOR ? View.VISIBLE : View.GONE);

        ServiceLocator.get(this).sessionManager().getCurrentUser().observe(this, this::render);
    }

    private void render(@Nullable User user) {
        if (user == null) return; // SecureActivity.onResume sends the user to login
        binding.avatar.setText(user.getInitials());
        binding.greeting.setText(getString(R.string.dashboard_greeting, timeOfDay(), user.getFirstName()));
        Motion.flowingGradientText(binding.greeting, getColor(R.color.grad_start), getColor(R.color.grad_mid), getColor(R.color.orbit_cyan));
        binding.roleChip.setText(getString(R.string.dashboard_role_line, user.getRole().getDisplayName().toUpperCase(java.util.Locale.ROOT)));
        binding.focusLine.setText(user.getFocusLine());
        binding.emailLine.setText(user.getEmail());
        adapter.submit(user.getDashboardTiles());
        watchJourney(user);
        if (binding.headerCard.getTag() == null) {
            binding.headerCard.setTag("shown");
            Motion.flyIn(binding.greeting, 0);
            Motion.flyIn(binding.focusCard, 160);
        }
    }

    /** Students: highlight their current stage on the orbit, live (group → proposal → supervisor). */
    private void watchJourney(User user) {
        if (user.getRole() != Role.STUDENT || user.getUid().equals(watchedUid)) return;
        watchedUid = user.getUid();
        ServiceLocator sl = ServiceLocator.get(this);
        groupSub = sl.groupRepository().observeMyGroup(user.getUid(), new Callback<Group>() {
            @Override
            public void onSuccess(@Nullable Group g) {
                group = g;
                proposalSub.cancel();
                proposal = null;
                if (g != null) {
                    proposalSub = sl.proposalRepository().observeProposal(g.getId(), new Callback<Proposal>() {
                        @Override
                        public void onSuccess(@Nullable Proposal p) {
                            proposal = p;
                            binding.orbitView.setActiveStage(JourneyStage.of(group, proposal));
                        }

                        @Override
                        public void onError(AppError e) {
                            // keep the last known stage
                        }
                    });
                }
                binding.orbitView.setActiveStage(JourneyStage.of(group, proposal));
            }

            @Override
            public void onError(AppError e) {
                binding.orbitView.setActiveStage(-1);
            }
        });
    }

    @Override
    protected void onDestroy() {
        groupSub.cancel();
        proposalSub.cancel();
        super.onDestroy();
    }

    private void onTileClick(DashboardTile tile) {
        Intent target = tile.isAvailable() ? ModuleRouter.intentFor(this, tile.getModule()) : null;
        if (target != null) {
            startActivity(target);
            return;
        }
        Snackbar.make(binding.getRoot(),
                getString(R.string.tile_not_ready, tile.getTitle(), String.valueOf(tile.getArrivesIn())),
                Snackbar.LENGTH_SHORT).show();
    }

    private void confirmSignOut() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sign_out_title)
                .setMessage(R.string.sign_out_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_sign_out, (d, w) -> signOutAndGoToLogin(null))
                .show();
    }

    private String timeOfDay() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Good morning";
        if (hour < 17) return "Good afternoon";
        return "Good evening";
    }
}
