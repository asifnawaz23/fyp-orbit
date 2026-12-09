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
    // "This week" radar (students)
    private final java.util.List<Subscription> radarSubs = new java.util.ArrayList<>();
    @Nullable private String radarGroupId;
    private java.util.List<com.fyporbit.app.data.model.Task> radarTasks = java.util.Collections.emptyList();
    private java.util.List<com.fyporbit.app.data.model.Milestone> radarMilestones = java.util.Collections.emptyList();
    private java.util.List<com.fyporbit.app.data.model.Meeting> radarMeetings = java.util.Collections.emptyList();
    @Nullable private com.fyporbit.app.data.model.Defense radarDefense;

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
        binding.assistantFab.setOnClickListener(v -> startActivity(new Intent(this, com.fyporbit.app.ui.assistant.AssistantActivity.class)));
        // the assistant button shrinks to an icon while scrolling down and grows back when scrolling up
        binding.scroll.setOnScrollChangeListener((androidx.core.widget.NestedScrollView.OnScrollChangeListener)
                (v, x, y, oldX, oldY) -> {
                    if (y > oldY + 6) binding.assistantFab.shrink();
                    else if (y < oldY - 6) binding.assistantFab.extend();
                });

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
        renderSmartTools(user.getRole());
        watchJourney(user);
        if (binding.headerCard.getTag() == null) {
            binding.headerCard.setTag("shown");
            Motion.flyIn(binding.greeting, 0);
            Motion.flyIn(binding.focusCard, 160);
        }
    }

    /** One chip per problem-solving feature of this role; built once per role. */
    private void renderSmartTools(Role role) {
        if (role == binding.smartTools.getTag()) return;
        binding.smartTools.setTag(role);
        binding.smartTools.removeAllViews();
        java.util.List<com.fyporbit.app.core.assistant.SmartTools.Tool> tools =
                com.fyporbit.app.core.assistant.SmartTools.forRole(role);
        int vis = tools.isEmpty() ? View.GONE : View.VISIBLE;
        binding.smartLabel.setVisibility(vis);
        binding.smartTools.setVisibility(vis);
        int i = 0;
        for (com.fyporbit.app.core.assistant.SmartTools.Tool t : tools) {
            com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this);
            chip.setText(t.label);
            chip.setOnClickListener(v -> {
                Intent target = t.opensAssistant()
                        ? new Intent(this, com.fyporbit.app.ui.assistant.AssistantActivity.class)
                        : ModuleRouter.intentFor(this, t.module);
                if (target != null) startActivity(target);
            });
            binding.smartTools.addView(chip);
            Motion.riseIn(chip, i++);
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
                watchRadar(g);
                proposalSub.cancel();
                proposal = null;
                if (g != null) {
                    proposalSub = sl.proposalRepository().observeProposal(g.getId(), new Callback<Proposal>() {
                        @Override
                        public void onSuccess(@Nullable Proposal p) {
                            proposal = p;
                            binding.orbitView.setActiveStage(JourneyStage.of(group, proposal));
                            binding.focusLine.setText(JourneyStage.focus(group, proposal, user.getUid()));
                            if (radarGroupId != null) renderRadar();   // readiness depends on the proposal too
                        }

                        @Override
                        public void onError(AppError e) {
                            // keep the last known stage
                        }
                    });
                }
                binding.orbitView.setActiveStage(JourneyStage.of(group, proposal));
                binding.focusLine.setText(JourneyStage.focus(group, proposal, user.getUid()));
            }

            @Override
            public void onError(AppError e) {
                binding.orbitView.setActiveStage(-1);
            }
        });
    }

    /** Students: tasks, milestones, meetings and the defense feed the "This week" card, live. */
    private void watchRadar(@Nullable Group g) {
        String gid = g == null ? null : g.getId();
        if (gid != null && gid.equals(radarGroupId)) return;
        for (Subscription s : radarSubs) s.cancel();
        radarSubs.clear();
        radarGroupId = gid;
        if (gid == null) {
            binding.radarCard.setVisibility(View.GONE);
            return;
        }
        ServiceLocator sl = ServiceLocator.get(this);
        radarSubs.add(sl.workspaceRepository().observeTasks(gid, radarCb(v -> radarTasks = v)));
        radarSubs.add(sl.workspaceRepository().observeMilestones(gid, radarCb(v -> radarMilestones = v)));
        radarSubs.add(sl.communicationRepository().observeMeetings(gid, radarCb(v -> radarMeetings = v)));
        radarSubs.add(sl.defenseRepository().observeDefense(gid, radarCb(v -> radarDefense = v)));
    }

    private <T> Callback<T> radarCb(java.util.function.Consumer<T> set) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                set.accept(value);
                renderRadar();
            }

            @Override
            public void onError(AppError e) {
                // the radar is a convenience: the modules still work without it
            }
        };
    }

    private void renderRadar() {
        User me = ServiceLocator.get(this).sessionManager().peekUser();
        if (me == null) return;
        long now = System.currentTimeMillis();
        java.util.List<com.fyporbit.app.core.analytics.DeadlineRadar.Item> items =
                com.fyporbit.app.core.analytics.DeadlineRadar.scan(me.getUid(), radarTasks, radarMilestones, radarMeetings, radarDefense, now);
        int late = 0;
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (com.fyporbit.app.core.analytics.DeadlineRadar.Item i : items) {
            if (i.late) late++;
            if (shown++ >= 4) continue;
            String icon = i.late ? "🔴" : i.kind == com.fyporbit.app.core.analytics.DeadlineRadar.Kind.MEETING ? "📅"
                    : i.kind == com.fyporbit.app.core.analytics.DeadlineRadar.Kind.DEFENSE ? "🛡️" : i.mine ? "🟣" : "⚪";
            sb.append(sb.length() == 0 ? "" : "\n").append(icon).append("  ").append(i.title).append(" · ").append(i.when(now));
        }
        if (items.size() > 4) sb.append("\n").append(getString(R.string.radar_more, items.size() - 4));
        binding.radarTitle.setText(items.isEmpty() ? getString(R.string.radar_clear)
                : late > 0 ? getString(R.string.radar_late, late) : getString(R.string.radar_count, items.size()));
        binding.radarList.setText(items.isEmpty() ? getString(R.string.radar_clear_body) : sb.toString());
        com.fyporbit.app.core.analytics.ReadinessChecklist.Report r = com.fyporbit.app.core.analytics.ReadinessChecklist.evaluate(
                group, proposal, radarTasks, radarMilestones, radarDefense, now);
        binding.radarReady.setText(getString(R.string.radar_ready, r.percent(), r.headline()));
        if (binding.radarCard.getVisibility() != View.VISIBLE) {
            binding.radarCard.setVisibility(View.VISIBLE);
            Motion.riseIn(binding.radarCard, 1);
        }
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : radarSubs) s.cancel();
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
