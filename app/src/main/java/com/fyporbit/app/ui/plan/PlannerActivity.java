package com.fyporbit.app.ui.plan;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.plan.AutoPlanner;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityPlannerBinding;
import com.fyporbit.app.databinding.ItemPhaseBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.DueDates;
import com.fyporbit.app.ui.common.GroupScope;
import com.fyporbit.app.ui.widget.ConfettiView;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Auto Planner. The defense date (the scheduled one, or a target the group picks) is split into six
 * standard phases (AutoPlanner); the group's real pace forecasts whether they will make it. The
 * supervisor can turn the remaining phases into milestones in one tap.
 */
public class PlannerActivity extends SecureActivity {

    private static final String EXTRA_GROUP_ID = "groupId";
    private static final long DEFAULT_WEEKS = 12;

    private ActivityPlannerBinding binding;
    private final List<Subscription> subs = new ArrayList<>();
    @Nullable private Group group;
    private List<Task> tasks = Collections.emptyList();
    private List<Milestone> milestones = Collections.emptyList();
    @Nullable private Defense defense;
    @Nullable private AutoPlanner.Plan plan;
    private SharedPreferences prefs;
    private boolean adding;

    public static Intent intent(Context c, @Nullable String groupId) {
        return new Intent(c, PlannerActivity.class).putExtra(EXTRA_GROUP_ID, groupId);
    }

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPlannerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        prefs = getSharedPreferences("planner", MODE_PRIVATE);
        User me = currentUser();
        if (me == null) return;
        binding.dateButton.setOnClickListener(v -> pickDate());
        binding.addMilestonesButton.setOnClickListener(v -> confirmAddMilestones(me));
        Motion.flyIn(binding.forecastCard, 0);

        subs.add(GroupScope.resolve(this, me, getIntent().getStringExtra(EXTRA_GROUP_ID), new GroupScope.Listener() {
            @Override
            public void onGroup(Group g) {
                boolean first = group == null;
                group = g;
                binding.toolbar.setSubtitle(g.getName());
                boolean supervisor = me.getUid().equals(g.getSupervisorUid());
                binding.addMilestonesButton.setVisibility(supervisor ? View.VISIBLE : View.GONE);
                binding.note.setText(supervisor ? R.string.planner_note_supervisor : R.string.planner_note_student);
                if (!first) return;
                ServiceLocator sl = ServiceLocator.get(PlannerActivity.this);
                subs.add(sl.workspaceRepository().observeTasks(g.getId(), cb(v -> {
                    tasks = v;
                    render();
                })));
                subs.add(sl.workspaceRepository().observeMilestones(g.getId(), cb(v -> {
                    milestones = v;
                    render();
                })));
                subs.add(sl.defenseRepository().observeDefense(g.getId(), new Callback<Defense>() {
                    @Override
                    public void onSuccess(@Nullable Defense d) {
                        defense = d;
                        render();
                    }

                    @Override
                    public void onError(AppError error) {
                        render(); // a picked target date still works
                    }
                }));
            }

            @Override
            public void onNoGroup(String message) {
                binding.error.setText(message);
                binding.error.setVisibility(View.VISIBLE);
            }
        }));
    }

    private long defenseDate() {
        if (defense != null) return defense.getStartsAtMillis();
        long saved = group == null ? 0 : prefs.getLong("target_" + group.getId(), 0);
        return saved > 0 ? saved : System.currentTimeMillis() + DEFAULT_WEEKS * 7 * AutoPlanner.DAY;
    }

    private void render() {
        if (group == null) return;
        long now = System.currentTimeMillis();
        long target = defenseDate();
        plan = AutoPlanner.plan(AutoPlanner.planStart(tasks, milestones, now), target, tasks, milestones, now);
        AutoPlanner.Forecast f = plan.forecast;

        String when = new SimpleDateFormat("EEE d MMM yyyy", Locale.ENGLISH).format(new Date(target));
        binding.defenseLine.setText(getString(defense != null ? R.string.planner_defense_scheduled
                : R.string.planner_defense_target, when));
        binding.dateButton.setVisibility(defense != null ? View.GONE : View.VISIBLE);
        binding.daysLeft.setText(getString(R.string.planner_days_left, plan.daysLeft));
        binding.headline.setText(f.headline());
        binding.detail.setText(f.detail());
        int color;
        switch (f.verdict) {
            case ON_TRACK: color = R.color.status_success; break;
            case AT_RISK: color = R.color.status_warning; break;
            case LATE:
            case PAST: color = R.color.status_error; break;
            default: color = R.color.text_primary;
        }
        binding.headline.setTextColor(getColor(color));
        if (defense != null && f.verdict == AutoPlanner.Verdict.PAST) {   // a held defense is not a missed deadline
            binding.headline.setText(R.string.planner_defense_held);
            binding.headline.setTextColor(getColor(R.color.status_success));
            binding.detail.setText(R.string.planner_defense_held_detail);
        }

        boolean showPace = f.neededPerWeek > 0;
        binding.paceBar.setVisibility(showPace ? View.VISIBLE : View.GONE);
        binding.paceLabel.setVisibility(showPace ? View.VISIBLE : View.GONE);
        if (showPace) {
            int pct = (int) Math.min(100, Math.round(100 * f.tasksPerWeek / f.neededPerWeek));
            binding.paceBar.setProgressCompat(pct, true);
            binding.paceBar.setIndicatorColor(getColor(color == R.color.text_primary ? R.color.orbit_cyan : color));
            binding.paceLabel.setText(getString(R.string.planner_pace_label, pct));
        }

        binding.phases.removeAllViews();
        int i = 0;
        for (AutoPlanner.Phase p : plan.phases) {
            ItemPhaseBinding r = ItemPhaseBinding.inflate(getLayoutInflater(), binding.phases, false);
            r.emoji.setText(p.emoji);
            r.title.setText(p.title);
            String dates = getString(R.string.planner_phase_dates, DueDates.format(p.startMillis),
                    DueDates.format(p.endMillis), p.days());
            if (p.alreadyMilestone) dates = dates + " · milestone set";
            r.dates.setText(dates);
            int stateColor;
            switch (p.state) {
                case DONE:
                    r.state.setText(R.string.planner_state_done);
                    stateColor = R.color.text_muted;
                    r.getRoot().setAlpha(0.6f);
                    break;
                case NOW:
                    r.state.setText(R.string.planner_state_now);
                    stateColor = R.color.orbit_cyan;
                    r.bar.setVisibility(View.VISIBLE);
                    long span = Math.max(1, p.endMillis - p.startMillis);
                    r.bar.setProgressCompat((int) Math.min(100, 100 * (now - p.startMillis) / span), true);
                    break;
                default:
                    r.state.setText(R.string.planner_state_next);
                    stateColor = R.color.orbit_violet;
            }
            r.state.setBackgroundTintList(ColorStateList.valueOf(getColor(stateColor)));
            binding.phases.addView(r.getRoot());
            Motion.riseIn(r.getRoot(), i++);
        }
        if (plan.phases.isEmpty()) {
            binding.detail.setText(R.string.planner_too_close);
        }
    }

    private void pickDate() {
        long now = System.currentTimeMillis();
        MaterialDatePicker<Long> dp = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.planner_pick_date)
                .setSelection(defenseDate())
                .setCalendarConstraints(new CalendarConstraints.Builder()
                        .setValidator(DateValidatorPointForward.from(now)).build())
                .build();
        dp.addOnPositiveButtonClickListener(sel -> {
            if (group == null) return;
            prefs.edit().putLong("target_" + group.getId(), DueDates.endOfLocalDay(sel)).apply();
            render();
        });
        dp.show(getSupportFragmentManager(), "target_date");
    }

    /** Supervisor: add every phase that is not finished and not yet a milestone. */
    private void confirmAddMilestones(User me) {
        if (plan == null || group == null || adding) return;
        List<AutoPlanner.Phase> todo = new ArrayList<>();
        for (AutoPlanner.Phase p : plan.phases) {
            if (p.state != AutoPlanner.PhaseState.DONE && !p.alreadyMilestone) todo.add(p);
        }
        if (todo.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.planner_nothing_to_add, Snackbar.LENGTH_LONG).show();
            return;
        }
        List<String> names = new ArrayList<>();
        for (AutoPlanner.Phase p : todo) names.add(p.emoji + " " + p.title + " · " + DueDates.format(p.endMillis));
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.planner_add_q, todo.size()))
                .setMessage(String.join("\n", names))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.planner_add_yes, (d, w) -> addAll(me, todo))
                .show();
    }

    private void addAll(User me, List<AutoPlanner.Phase> todo) {
        if (group == null) return;
        adding = true;
        AtomicInteger left = new AtomicInteger(todo.size());
        AtomicInteger failed = new AtomicInteger();
        for (AutoPlanner.Phase p : todo) {
            ServiceLocator.get(this).workspaceRepository().addMilestone(me, group.getId(), p.title, p.endMillis,
                    new Callback<Void>() {
                        @Override
                        public void onSuccess(Void value) {
                            finishOne();
                        }

                        @Override
                        public void onError(AppError error) {
                            failed.incrementAndGet();
                            finishOne();
                        }

                        private void finishOne() {
                            if (left.decrementAndGet() > 0) return;
                            adding = false;
                            if (failed.get() == 0) {
                                ConfettiView.celebrate(PlannerActivity.this);
                                Snackbar.make(binding.getRoot(), R.string.planner_added, Snackbar.LENGTH_LONG).show();
                            } else {
                                Snackbar.make(binding.getRoot(), getString(R.string.planner_add_failed, failed.get()),
                                        Snackbar.LENGTH_LONG).show();
                            }
                        }
                    });
        }
    }

    private static <T> Callback<T> cb(java.util.function.Consumer<T> ok) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                if (value != null) ok.accept(value);
            }

            @Override
            public void onError(AppError error) {
                // the plan still renders with what is available
            }
        };
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
