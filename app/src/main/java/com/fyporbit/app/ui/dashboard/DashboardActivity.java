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
        binding.noticeButton.setOnClickListener(v -> startActivity(new Intent(this, com.fyporbit.app.ui.notice.NoticesActivity.class)));
        com.fyporbit.app.ui.notice.NoticeWorker.schedule(this);
        askNotificationPermissionOnce();
        binding.avatar.setOnClickListener(v -> startActivity(new Intent(this, com.fyporbit.app.ui.profile.ProfileActivity.class)));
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
        // the orbit is the student's journey; staff get the space back
        binding.orbitView.setVisibility(user.getRole() == Role.STUDENT ? View.VISIBLE : View.GONE);
        binding.emailLine.setText(user.getEmail());
        adapter.submit(user.getDashboardTiles());
        checkVerified();
        watchNotices(user);
        watchStaff(user);
        watchJourney(user);
        if (binding.headerCard.getTag() == null) {
            binding.headerCard.setTag("shown");
            Motion.flyIn(binding.greeting, 0);
            Motion.flyIn(binding.focusCard, 160);
        }
    }

    /** Shows a quiet banner until the email is verified (never blocks: the emulator has no inbox). */
    private void checkVerified() {
        com.fyporbit.app.data.repository.AuthRepository auth = ServiceLocator.get(this).authRepository();
        auth.checkEmailVerified(new Callback<Boolean>() {
            @Override
            public void onSuccess(Boolean ok) {
                binding.verifyBanner.setVisibility(Boolean.TRUE.equals(ok) ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onError(AppError e) {
                binding.verifyBanner.setVisibility(View.GONE);
            }
        });
        binding.resendButton.setOnClickListener(v -> auth.sendEmailVerification(new Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                Snackbar.make(binding.getRoot(), R.string.verify_sent, Snackbar.LENGTH_SHORT).show();
            }

            @Override
            public void onError(AppError e) {
                Snackbar.make(binding.getRoot(), e.getMessage(), Snackbar.LENGTH_SHORT).show();
            }
        }));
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
            renderSignals();
            return;
        }
        ServiceLocator sl = ServiceLocator.get(this);
        radarSubs.add(sl.workspaceRepository().observeTasks(gid, radarCb(v -> radarTasks = v)));
        radarSubs.add(sl.workspaceRepository().observeMilestones(gid, radarCb(v -> radarMilestones = v)));
        radarSubs.add(sl.communicationRepository().observeMeetings(gid, radarCb(v -> radarMeetings = v)));
        radarSubs.add(sl.defenseRepository().observeDefense(gid, radarCb(v -> radarDefense = v)));
        radarSubs.add(sl.communicationRepository().observeMessages(gid, radarCb(v -> radarMessages = v)));
        radarSubs.add(sl.supportRepository().observe(gid, radarCb(v -> radarSupport = v)));
    }

    private <T> Callback<T> radarCb(java.util.function.Consumer<T> set) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                set.accept(value);
                renderRadar();
                renderSignals();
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
        noticeSub.cancel();
        for (Subscription s : staffSubs) s.cancel();
        super.onDestroy();
    }

    private java.util.List<com.fyporbit.app.data.model.ChatMessage> radarMessages;
    private java.util.List<com.fyporbit.app.data.model.SupportItem> radarSupport;

    /** Student tiles: counts ("2 late", "3 new") or a lock until the student has a group. */
    private void renderSignals() {
        User me = currentUser();
        if (me == null || me.getRole() != Role.STUDENT) return;
        long seen = radarGroupId == null ? 0 : com.fyporbit.app.ui.chat.ChatSeen.get(this, me.getUid(), radarGroupId);
        adapter.setSignals(com.fyporbit.app.core.analytics.DashboardSignals.forStudent(radarGroupId != null,
                me.getUid(), radarTasks, radarSupport,
                com.fyporbit.app.core.analytics.DashboardSignals.unread(radarMessages, me.getUid(), seen),
                System.currentTimeMillis()));
    }

    private void onTileClick(DashboardTile tile) {
        com.fyporbit.app.core.analytics.DashboardSignals.Signal sig = adapter.signalFor(tile.getModule());
        if (sig != null && sig.locked) {             // send them where they can fix it
            startActivity(ModuleRouter.intentFor(this, com.fyporbit.app.data.model.Module.GROUP_AND_PROPOSAL));
            Snackbar.make(binding.getRoot(), sig.text, Snackbar.LENGTH_SHORT).show();
            return;
        }
        Intent target = tile.isAvailable() ? ModuleRouter.intentFor(this, tile.getModule()) : null;
        if (target != null) {
            startActivity(target);
            return;
        }
        Snackbar.make(binding.getRoot(),
                getString(R.string.tile_not_ready, tile.getTitle(), String.valueOf(tile.getArrivesIn())),
                Snackbar.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderSignals();   // the unread count changes after visiting the chat
    }

    private final java.util.List<Subscription> staffSubs = new java.util.ArrayList<>();
    @Nullable private String staffUid;
    private int sWaiting, sUnassigned, sPending, sDefenses;
    private final java.util.Map<String, java.util.List<com.fyporbit.app.data.model.Task>> sTasks = new java.util.HashMap<>();
    private final java.util.List<Group> sGroups = new java.util.ArrayList<>();

    /** Staff dashboards: live counts on tiles and a real "Today's focus". */
    private void watchStaff(User user) {
        Role r = user.getRole();
        if (r == Role.STUDENT || r == Role.PENDING || user.getUid().equals(staffUid)) return;
        staffUid = user.getUid();
        for (Subscription s : staffSubs) s.cancel();
        staffSubs.clear();
        ServiceLocator sl = ServiceLocator.get(this);
        if (r == Role.COMMITTEE || r == Role.COORDINATOR) {
            staffSubs.add(sl.proposalRepository().observeByStatus(com.fyporbit.app.data.model.ProposalStatus.SUBMITTED,
                    staffCb(list -> sWaiting = list.size())));
            staffSubs.add(sl.proposalRepository().observeByStatus(com.fyporbit.app.data.model.ProposalStatus.APPROVED,
                    staffCb(list -> {
                        sApproved.clear();
                        for (com.fyporbit.app.data.model.Proposal p : list) sApproved.add(p.getGroupId());
                        countUnassigned();
                    })));
            staffSubs.add(sl.groupRepository().observeAllGroups(staffCb(list -> {
                sAllGroups.clear();
                sAllGroups.addAll(list);
                countUnassigned();
            })));
        }
        if (r == Role.COORDINATOR) {
            staffSubs.add(sl.userRepository().observePendingStaff(staffCb(list -> sPending = list.size())));
            staffSubs.add(sl.defenseRepository().observeAllDefenses(staffCb(list -> {
                long now = System.currentTimeMillis();
                int n = 0;
                for (com.fyporbit.app.data.model.Defense d : list) {
                    if (d.getStartsAtMillis() >= now && d.getStartsAtMillis() < now + 7 * 86_400_000L) n++;
                }
                sDefenses = n;
            })));
        }
        if (r == Role.SUPERVISOR) {
            staffSubs.add(sl.groupRepository().observeSupervisedGroups(user.getUid(), staffCb(list -> {
                sGroups.clear();
                sGroups.addAll(list);
                for (Group g : list) {
                    if (sTasks.containsKey(g.getId())) continue;
                    sTasks.put(g.getId(), new java.util.ArrayList<>());
                    String gid = g.getId();
                    staffSubs.add(sl.workspaceRepository().observeTasks(gid, staffCb(t -> sTasks.put(gid, t))));
                }
            })));
        }
    }

    private final java.util.Set<String> sApproved = new java.util.HashSet<>();
    private final java.util.List<Group> sAllGroups = new java.util.ArrayList<>();

    /** Approved proposals whose group still has no supervisor. */
    private void countUnassigned() {
        int n = 0;
        for (Group g : sAllGroups) if (!g.hasSupervisor() && sApproved.contains(g.getId())) n++;
        sUnassigned = n;
    }

    private <T> Callback<T> staffCb(java.util.function.Consumer<T> set) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                if (value != null) set.accept(value);
                renderStaffSignals();
            }

            @Override
            public void onError(AppError e) {
                // counts are a convenience; the tiles still open
            }
        };
    }

    private void renderStaffSignals() {
        User me = currentUser();
        if (me == null) return;
        long now = System.currentTimeMillis();
        int toReview = com.fyporbit.app.core.analytics.ReviewInbox.build(sGroups, sTasks,
                com.fyporbit.app.core.analytics.ReviewInbox.Mode.TO_REVIEW, now).size();
        int late = com.fyporbit.app.core.analytics.ReviewInbox.build(sGroups, sTasks,
                com.fyporbit.app.core.analytics.ReviewInbox.Mode.LATE, now).size();
        java.util.Map<com.fyporbit.app.data.model.Module, com.fyporbit.app.core.analytics.DashboardSignals.Signal> s =
                com.fyporbit.app.core.analytics.DashboardSignals.forStaff(sWaiting, sUnassigned, sPending, sDefenses,
                        toReview, late);
        adapter.setSignals(s);
        binding.focusLine.setText(com.fyporbit.app.core.analytics.DashboardSignals.staffFocus(s,
                getString(R.string.focus_all_clear)));
    }

    private Subscription noticeSub = Subscription.NONE;
    @Nullable private String noticeUid;

    /** The bell shows how many updates are unread, live. */
    private void watchNotices(User user) {
        if (user.getUid().equals(noticeUid)) return;
        noticeUid = user.getUid();
        noticeSub.cancel();
        noticeSub = ServiceLocator.get(this).noticeRepository().observe(user.getUid(), new Callback<java.util.List<com.fyporbit.app.data.model.Notice>>() {
            @Override
            public void onSuccess(java.util.List<com.fyporbit.app.data.model.Notice> list) {
                int unread = 0;
                for (com.fyporbit.app.data.model.Notice n : list) if (!n.read) unread++;
                binding.noticeButton.setText(unread == 0 ? getString(R.string.notice_bell)
                        : getString(R.string.notice_bell_count, unread));
            }

            @Override
            public void onError(AppError e) {
                // the bell stays plain
            }
        });
    }

    private void askNotificationPermissionOnce() {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        android.content.SharedPreferences p = getSharedPreferences("notices", MODE_PRIVATE);
        if (p.getBoolean("asked", false)) return;
        p.edit().putBoolean("asked", true).apply();
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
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
        if (hour < 12) return getString(R.string.greet_morning);
        if (hour < 17) return getString(R.string.greet_afternoon);
        return getString(R.string.greet_evening);
    }
}
