package com.fyporbit.app.ui.workspace;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fyporbit.app.R;
import com.fyporbit.app.core.validation.TaskValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.ProgressStats;
import com.fyporbit.app.data.model.TaskStatus;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.model.WeeklyRemark;
import com.fyporbit.app.databinding.ActivityWorkspaceBinding;
import com.fyporbit.app.databinding.DialogTaskBinding;
import com.fyporbit.app.databinding.DialogTextBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.chat.ChatActivity;
import com.fyporbit.app.ui.meetings.MeetingsActivity;
import com.fyporbit.app.ui.chart.ChartSegment;
import com.fyporbit.app.ui.chart.Legend;
import com.fyporbit.app.ui.common.ActionState;
import com.fyporbit.app.ui.common.DueDates;
import com.fyporbit.app.ui.common.StatusStyle;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * P3 group workspace: live donut of task statuses ("40% approved tasks"), milestone progress,
 * weekly supervisor remarks and the task list with filters. Members add tasks; the supervisor
 * adds milestones and remarks. Committee/coordinator can open it read-only.
 */
public class WorkspaceActivity extends SecureActivity {

    private static final String EXTRA_GROUP_ID = "groupId";

    private ActivityWorkspaceBinding binding;
    private WorkspaceViewModel viewModel;
    private TaskAdapter adapter;

    /** Opens a specific group (supervisor / committee). Students can use {@link #forMyGroup}. */
    public static Intent intent(Context c, String groupId) {
        return new Intent(c, WorkspaceActivity.class).putExtra(EXTRA_GROUP_ID, groupId);
    }

    public static Intent forMyGroup(Context c) {
        return new Intent(c, WorkspaceActivity.class);
    }

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityWorkspaceBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        User user = currentUser();
        if (user == null) return;

        adapter = new TaskAdapter(task -> {
            Group g = viewModel.getGroup().getValue();
            if (g != null) startActivity(TaskDetailActivity.intent(this, g.getId(), task.getId()));
        });
        binding.taskList.setLayoutManager(new LinearLayoutManager(this));
        binding.taskList.setAdapter(adapter);
        binding.taskList.setNestedScrollingEnabled(false);

        viewModel = new ViewModelProvider(this).get(WorkspaceViewModel.class);
        binding.chipAll.setOnClickListener(v -> viewModel.setFilter(WorkspaceViewModel.Filter.ALL));
        binding.chipMine.setOnClickListener(v -> viewModel.setFilter(WorkspaceViewModel.Filter.MINE));
        binding.chipLate.setOnClickListener(v -> viewModel.setFilter(WorkspaceViewModel.Filter.LATE));
        binding.chipReview.setOnClickListener(v -> viewModel.setFilter(WorkspaceViewModel.Filter.TO_REVIEW));
        binding.newTaskButton.setOnClickListener(v -> showTaskDialog(false));
        binding.addMilestoneButton.setOnClickListener(v -> showTaskDialog(true));
        binding.addRemarkButton.setOnClickListener(v -> showRemarkDialog());
        binding.chatButton.setOnClickListener(v -> {
            Group g = viewModel.getGroup().getValue();
            if (g != null) startActivity(ChatActivity.intent(this, g.getId()));
        });
        binding.meetingsButton.setOnClickListener(v -> {
            Group g = viewModel.getGroup().getValue();
            if (g != null) startActivity(MeetingsActivity.intent(this, g.getId()));
        });
        binding.helpButton.setOnClickListener(v -> {
            Group g = viewModel.getGroup().getValue();
            if (g != null) startActivity(com.fyporbit.app.ui.help.HelpDeskActivity.intent(this, g.getId()));
        });
        binding.plannerButton.setOnClickListener(v -> {
            Group g = viewModel.getGroup().getValue();
            if (g != null) startActivity(com.fyporbit.app.ui.plan.PlannerActivity.intent(this, g.getId()));
        });

        viewModel.getGroup().observe(this, this::renderGroup);
        viewModel.getNoGroup().observe(this, none -> binding.noGroupText.setVisibility(
                Boolean.TRUE.equals(none) ? View.VISIBLE : View.GONE));
        viewModel.getStats().observe(this, this::renderStats);
        viewModel.getAllTasks().observe(this, t -> renderContribution());
        viewModel.getGroup().observe(this, g -> renderContribution());
        viewModel.getVisibleTasks().observe(this, list -> {
            adapter.submitList(list);
            ProgressStats s = viewModel.getStats().getValue();
            boolean noTasksAtAll = s == null || !s.hasTasks();
            binding.tasksEmpty.setText(noTasksAtAll ? R.string.workspace_no_tasks : R.string.workspace_no_match);
            binding.tasksEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
        viewModel.getMilestones().observe(this, this::renderMilestones);
        viewModel.getRemarks().observe(this, this::renderRemarks);
        viewModel.getLoadError().observe(this, err -> {
            binding.loadError.setText(err);
            binding.loadError.setVisibility(err == null ? View.GONE : View.VISIBLE);
        });
        viewModel.getAction().observe(this, this::renderAction);
        viewModel.start(user, getIntent().getStringExtra(EXTRA_GROUP_ID));
        if (savedInstanceState == null) Motion.flyIn(binding.progressCard, 80);
    }

    private void renderGroup(@Nullable Group g) {
        binding.content.setVisibility(g == null ? View.GONE : View.VISIBLE);
        if (g == null) return;
        binding.toolbar.setTitle(g.getName());
        binding.toolbar.setSubtitle(g.hasSupervisor() ? getString(R.string.group_supervisor, g.getSupervisorName())
                : getString(R.string.group_no_supervisor));
        boolean member = viewModel.isMember();
        boolean supervisor = viewModel.isSupervisor();
        binding.newTaskButton.setVisibility(member || supervisor ? View.VISIBLE : View.GONE);
        binding.addMilestoneButton.setVisibility(supervisor ? View.VISIBLE : View.GONE);
        binding.addRemarkButton.setVisibility(supervisor ? View.VISIBLE : View.GONE);
        binding.chipMine.setVisibility(member ? View.VISIBLE : View.GONE);
        renderMilestones(viewModel.getMilestones().getValue());
    }

    private void renderStats(ProgressStats s) {
        List<ChartSegment> segs = new ArrayList<>();
        for (TaskStatus st : new TaskStatus[]{TaskStatus.APPROVED, TaskStatus.SUBMITTED, TaskStatus.IN_PROGRESS,
                TaskStatus.NEEDS_CHANGES, TaskStatus.OPEN}) {
            int n = s.count(st);
            segs.add(new ChartSegment(st.getLabel(), n, getColor(StatusStyle.color(st)), String.valueOf(n)));
        }
        binding.donut.setData(segs, s.hasTasks() ? s.approvedPercent() + "%" : "—",
                s.hasTasks() ? getString(R.string.workspace_approved_sub, s.getApprovedTasks(), s.getTotalTasks())
                        : getString(R.string.workspace_no_tasks));
        binding.progressHeadline.setText(s.approvedLabel());
        binding.legend.setText(Legend.of(segs));
        binding.lateLine.setText(getResources().getQuantityString(R.plurals.late_tasks, s.getLateTasks(), s.getLateTasks()));
        binding.lateLine.setTextColor(getColor(s.getLateTasks() > 0 ? R.color.status_error : R.color.text_muted));
        binding.milestoneLabel.setText(s.milestoneLabel());
        int pct = s.getTotalMilestones() == 0 ? 0 : s.getDoneMilestones() * 100 / s.getTotalMilestones();
        binding.milestoneBar.setProgressCompat(pct, true);
    }

    /** Fair share of approved work per member; members below half of a fair share are flagged. */
    private void renderContribution() {
        Group g = viewModel.getGroup().getValue();
        List<Task> all = viewModel.getAllTasks().getValue();
        if (g == null || all == null) return;
        com.fyporbit.app.core.analytics.ContributionMeter.Report r =
                com.fyporbit.app.core.analytics.ContributionMeter.evaluate(g.getMemberNames(), all);
        int[] palette = {R.color.tile_a1, R.color.tile_b1, R.color.tile_d1, R.color.tile_c1};
        List<ChartSegment> bars = new ArrayList<>();
        int i = 0;
        for (com.fyporbit.app.core.analytics.ContributionMeter.Share s : r.shares) {
            int color = s.low ? R.color.status_error : palette[i++ % palette.length];
            bars.add(new ChartSegment(s.name, s.percent, getColor(color),
                    getString(R.string.contribution_value, s.approved, s.percent)));
        }
        binding.contributionChart.setData(bars, getString(R.string.contribution_empty));
        boolean flagged = false;
        for (com.fyporbit.app.core.analytics.ContributionMeter.Share s : r.shares) flagged |= s.low;
        binding.contributionVerdict.setText(getString(R.string.contribution_verdict, r.verdict(), r.fairPercent));
        binding.contributionVerdict.setTextColor(getColor(flagged ? R.color.status_error : R.color.text_secondary));
    }

    private void renderMilestones(@Nullable List<Milestone> list) {
        binding.milestonesContainer.removeAllViews();
        if (list == null || list.isEmpty()) {
            binding.milestonesEmpty.setVisibility(View.VISIBLE);
            return;
        }
        binding.milestonesEmpty.setVisibility(View.GONE);
        boolean supervisor = viewModel.isSupervisor();
        long now = System.currentTimeMillis();
        LayoutInflater inflater = getLayoutInflater();
        for (Milestone m : list) {
            TextView row = (TextView) inflater.inflate(R.layout.item_milestone, binding.milestonesContainer, false);
            String state = m.isDone() ? "✓ " : m.isLate(now) ? "! " : "○ ";
            row.setText(getString(R.string.milestone_row, state, m.getTitle(), DueDates.format(m.getDueAtMillis()),
                    m.isDone() ? getString(R.string.milestone_done) : m.isLate(now) ? getString(R.string.milestone_late) : ""));
            row.setTextColor(getColor(m.isDone() ? R.color.status_success : m.isLate(now) ? R.color.status_error : R.color.text_primary));
            if (supervisor) {
                row.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                        .setTitle(m.getTitle())
                        .setMessage(m.isDone() ? R.string.milestone_reopen_q : R.string.milestone_done_q)
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.action_ok, (d, w) -> viewModel.toggleMilestone(m))
                        .show());
            }
            binding.milestonesContainer.addView(row);
        }
    }

    private void renderRemarks(@Nullable List<WeeklyRemark> list) {
        binding.remarksContainer.removeAllViews();
        boolean empty = list == null || list.isEmpty();
        binding.remarksEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) return;
        LayoutInflater inflater = getLayoutInflater();
        for (int i = 0; i < Math.min(3, list.size()); i++) {
            WeeklyRemark r = list.get(i);
            TextView row = (TextView) inflater.inflate(R.layout.item_milestone, binding.remarksContainer, false);
            row.setText(getString(R.string.remark_row, r.getWeek(), r.getText(), r.getAuthorName()));
            binding.remarksContainer.addView(row);
        }
    }

    private void renderAction(ActionState a) {
        binding.actionProgress.setVisibility(a.isRunning() ? View.VISIBLE : View.GONE);
        if (a.getStatus() == ActionState.Status.SUCCESS || a.getStatus() == ActionState.Status.ERROR
                || (a.getStatus() == ActionState.Status.INVALID && a.getMessage() != null)) {
            Snackbar.make(binding.getRoot(), String.valueOf(a.getMessage()), Snackbar.LENGTH_LONG).show();
            viewModel.consumeAction();
        } else if (a.getStatus() == ActionState.Status.INVALID) {
            viewModel.consumeAction(); // field errors are shown inside the dialog
        }
    }

    // ---------- dialogs ----------

    /** New task (members/supervisor) or new milestone (supervisor): title + deadline (+ assignee). */
    private void showTaskDialog(boolean milestone) {
        Group g = viewModel.getGroup().getValue();
        if (g == null) return;
        DialogTaskBinding d = DialogTaskBinding.inflate(getLayoutInflater());
        final long[] due = {0L};
        final String[] assignee = {null};
        List<String> uids = new ArrayList<>(g.getMemberUids());
        List<String> names = new ArrayList<>();
        Map<String, String> nameMap = g.getMemberNames();
        for (String u : uids) names.add(nameMap.containsKey(u) ? nameMap.get(u) : "Member");
        d.assigneeInput.setSimpleItems(names.toArray(new String[0]));
        d.assigneeInput.setOnItemClickListener((parent, view, position, id) -> {
            assignee[0] = uids.get(position);
            d.assigneeLayout.setError(null);
        });
        d.assigneeLayout.setVisibility(milestone ? View.GONE : View.VISIBLE);
        d.descriptionLayout.setVisibility(milestone ? View.GONE : View.VISIBLE);
        Texts.clearErrorOnEdit(d.titleLayout);
        d.dueButton.setOnClickListener(v -> {
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText(R.string.label_deadline)
                    .setCalendarConstraints(new CalendarConstraints.Builder()
                            .setValidator(DateValidatorPointForward.now()).build())
                    .build();
            picker.addOnPositiveButtonClickListener(sel -> {
                due[0] = DueDates.endOfLocalDay(sel);
                d.dueButton.setText(getString(R.string.deadline_chosen, DueDates.format(due[0])));
                d.dueError.setVisibility(View.GONE);
            });
            picker.show(getSupportFragmentManager(), "due");
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(milestone ? R.string.dialog_new_milestone : R.string.dialog_new_task)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .show();
        // Validate before closing, so typed text is never lost on a mistake.
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = Texts.of(d.titleInput.getText());
            ValidationResult r = TaskValidator.validateNewTask(title, milestone ? "-" : assignee[0], due[0],
                    System.currentTimeMillis());
            d.titleLayout.setError(r.errorFor(TaskValidator.TITLE));
            d.assigneeLayout.setError(r.errorFor(TaskValidator.ASSIGNEE));
            String dueErr = r.errorFor(TaskValidator.DUE);
            d.dueError.setText(dueErr);
            d.dueError.setVisibility(dueErr == null ? View.GONE : View.VISIBLE);
            if (!r.isValid()) return;
            if (milestone) viewModel.addMilestone(title, due[0]);
            else viewModel.createTask(title, Texts.of(d.descriptionInput.getText()), assignee[0], due[0]);
            dialog.dismiss();
        });
    }

    private void showRemarkDialog() {
        DialogTextBinding d = DialogTextBinding.inflate(getLayoutInflater());
        d.textLayout.setHint(getString(R.string.label_weekly_remark, WeeklyRemark.weekLabel(System.currentTimeMillis())));
        Texts.clearErrorOnEdit(d.textLayout);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_weekly_remark)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = Texts.of(d.textInput.getText());
            ValidationResult r = TaskValidator.validateText(true, text, 2000);
            d.textLayout.setError(r.errorFor(TaskValidator.TEXT));
            if (!r.isValid()) return;
            viewModel.addRemark(text);
            dialog.dismiss();
        });
    }
}
