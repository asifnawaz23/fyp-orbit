package com.fyporbit.app.ui.help;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.ColorRes;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.support.SupportPolicy;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.SupportItem;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityHelpDeskBinding;
import com.fyporbit.app.databinding.DialogTextBinding;
import com.fyporbit.app.databinding.ItemSupportBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.DueDates;
import com.fyporbit.app.ui.common.GroupScope;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.widget.ConfettiView;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.chip.Chip;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Help Desk for one group. Students raise "I'm stuck" and ask for more time on a task; the
 * supervisor answers, approves/rejects and adds remark to-dos that stay open until verified.
 * Which buttons appear is decided by SupportPolicy; firestore.rules enforce the same on the server.
 */
public class HelpDeskActivity extends SecureActivity {

    private static final String EXTRA_GROUP_ID = "groupId";

    private enum Filter { OPEN, STUCK, EXTENSION, TODO, ALL }

    private ActivityHelpDeskBinding binding;
    private final List<Subscription> subs = new ArrayList<>();
    @Nullable private Group group;
    private List<SupportItem> items = Collections.emptyList();
    private List<Task> tasks = Collections.emptyList();
    private Filter filter = Filter.OPEN;
    private boolean busy;
    private int lastResolved = -1;

    public static Intent intent(Context c, @Nullable String groupId) {
        return new Intent(c, HelpDeskActivity.class).putExtra(EXTRA_GROUP_ID, groupId);
    }

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityHelpDeskBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        User me = currentUser();
        if (me == null) return;

        addFilter(Filter.OPEN, getString(R.string.help_filter_open));
        addFilter(Filter.STUCK, getString(R.string.help_filter_stuck));
        addFilter(Filter.EXTENSION, getString(R.string.help_filter_time));
        addFilter(Filter.TODO, getString(R.string.help_filter_todo));
        addFilter(Filter.ALL, getString(R.string.help_filter_all));

        binding.stuckButton.setOnClickListener(v -> askText(R.string.help_stuck_title, R.string.help_stuck_hint, null,
                text -> ServiceLocator.get(this).supportRepository().raiseStuck(me, gid(), text,
                        done(R.string.help_sent_stuck, () -> com.fyporbit.app.ui.notice.Notify.supervisor(this, me, group, "Stuck: " + me.getName(), text)))));
        binding.extensionButton.setOnClickListener(v -> pickTaskForExtension(me));
        binding.todoButton.setOnClickListener(v -> askText(R.string.help_todo_title, R.string.help_todo_hint, null,
                text -> ServiceLocator.get(this).supportRepository().addTodo(me, gid(), text,
                        done(R.string.help_sent_todo, () -> com.fyporbit.app.ui.notice.Notify.members(this, me, group, "New to-do", text)))));

        subs.add(GroupScope.resolve(this, me, getIntent().getStringExtra(EXTRA_GROUP_ID), new GroupScope.Listener() {
            @Override
            public void onGroup(Group g) {
                boolean first = group == null;
                group = g;
                boolean member = g.isMember(me.getUid());
                boolean supervisor = me.getUid().equals(g.getSupervisorUid());
                binding.toolbar.setSubtitle(g.getName());
                binding.studentActions.setVisibility(member ? View.VISIBLE : View.GONE);
                binding.todoButton.setVisibility(supervisor ? View.VISIBLE : View.GONE);
                if (!first) {
                    render();
                    return;
                }
                ServiceLocator sl = ServiceLocator.get(HelpDeskActivity.this);
                subs.add(sl.workspaceRepository().observeTasks(g.getId(), new Callback<List<Task>>() {
                    @Override
                    public void onSuccess(List<Task> value) {
                        tasks = value;
                    }

                    @Override
                    public void onError(AppError error) {
                        // only needed for the extension picker
                    }
                }));
                subs.add(sl.supportRepository().observe(g.getId(), new Callback<List<SupportItem>>() {
                    @Override
                    public void onSuccess(List<SupportItem> value) {
                        items = value;
                        binding.error.setVisibility(View.GONE);
                        render();
                    }

                    @Override
                    public void onError(AppError error) {
                        binding.loading.setVisibility(View.GONE);
                        binding.error.setText(error.getMessage());
                        binding.error.setVisibility(View.VISIBLE);
                    }
                }));
            }

            @Override
            public void onNoGroup(String message) {
                binding.loading.setVisibility(View.GONE);
                binding.error.setText(message);
                binding.error.setVisibility(View.VISIBLE);
            }
        }));
    }

    private String gid() {
        return group == null ? "" : group.getId();
    }

    private void addFilter(Filter f, String label) {
        Chip c = new Chip(this);
        c.setText(label);
        c.setCheckable(true);
        c.setChecked(f == filter);
        c.setOnClickListener(v -> {
            filter = f;
            render();
        });
        binding.filters.addView(c);
    }

    private void render() {
        User me = currentUser();
        if (me == null || group == null) return;
        binding.loading.setVisibility(View.GONE);
        long now = System.currentTimeMillis();
        boolean member = group.isMember(me.getUid());
        boolean supervisor = me.getUid().equals(group.getSupervisorUid());

        int waiting = SupportPolicy.waitingOnSupervisor(items);
        int urgent = SupportPolicy.urgentStuck(items, now);
        int todos = SupportPolicy.openTodos(items);
        String summary = supervisor
                ? getString(R.string.help_summary_supervisor, waiting, urgent)
                : getString(R.string.help_summary_student, todos, waiting);
        binding.summary.setText(summary);
        binding.summary.setTextColor(getColor(urgent > 0 ? R.color.status_error : R.color.text_primary));

        int resolved = 0;
        for (SupportItem s : items) if (s.status.isClosed()) resolved++;
        if (lastResolved >= 0 && resolved > lastResolved) ConfettiView.celebrate(this);
        lastResolved = resolved;

        binding.list.removeAllViews();
        int shown = 0;
        for (SupportItem s : items) {
            if (!matches(s)) continue;
            binding.list.addView(row(s, me, member, supervisor, now));
            shown++;
        }
        binding.empty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private boolean matches(SupportItem s) {
        switch (filter) {
            case OPEN: return !s.status.isClosed();
            case STUCK: return s.kind == SupportItem.Kind.STUCK;
            case EXTENSION: return s.kind == SupportItem.Kind.EXTENSION;
            case TODO: return s.kind == SupportItem.Kind.TODO;
            default: return true;
        }
    }

    private View row(SupportItem s, User me, boolean member, boolean supervisor, long now) {
        ItemSupportBinding r = ItemSupportBinding.inflate(getLayoutInflater(), binding.list, false);
        r.kind.setText(s.kind.label);
        r.status.setText(s.status.label);
        r.status.setBackgroundTintList(ColorStateList.valueOf(getColor(statusColor(s, now))));
        r.text.setText(s.text);
        if (s.kind == SupportItem.Kind.EXTENSION) {
            r.detail.setText(getString(R.string.help_extension_detail, s.taskTitle == null ? "Task" : s.taskTitle,
                    DueDates.format(s.currentDueMillis), DueDates.format(s.requestedDueMillis), s.extraDays()));
            r.detail.setVisibility(View.VISIBLE);
        }
        List<String> notes = new ArrayList<>();
        if (s.fixNote != null && !s.fixNote.isEmpty()) notes.add(getString(R.string.help_fix_note, s.fixNote));
        if (s.reply != null && !s.reply.isEmpty()) {
            notes.add(getString(R.string.help_reply, s.replyByName == null ? "Supervisor" : s.replyByName, s.reply));
        }
        if (!notes.isEmpty()) {
            r.reply.setText(String.join("\n", notes));
            r.reply.setVisibility(View.VISIBLE);
        }
        int days = s.daysOpen(now);
        String age = days == 0 ? getString(R.string.help_today) : getString(R.string.help_days, days);
        r.meta.setText(getString(R.string.help_meta, s.createdByName, age));
        if (s.kind == SupportItem.Kind.STUCK && !s.status.isClosed() && days >= SupportPolicy.URGENT_DAYS) {
            r.meta.setTextColor(getColor(R.color.status_error));
        }
        List<SupportPolicy.Action> actions = SupportPolicy.actionsFor(s, me.getUid(), member, supervisor);
        r.actions.setVisibility(actions.isEmpty() ? View.GONE : View.VISIBLE);
        for (SupportPolicy.Action a : actions) {
            AppCompatButton b = new AppCompatButton(this, null, 0);
            b.setText(a.label);
            b.setTextAppearance(R.style.TextAppearance_FypOrbit_Mono);
            b.setTextColor(getColor(R.color.text_primary));
            b.setAllCaps(false);
            b.setBackgroundResource(R.drawable.bg_pill);
            b.setGravity(android.view.Gravity.CENTER);
            b.setTextSize(13);
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            b.setPadding(8, 0, 8, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    (int) (44 * getResources().getDisplayMetrics().density), 1f);
            lp.setMarginEnd((int) (8 * getResources().getDisplayMetrics().density));
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> act(me, s, a));
            r.actions.addView(b);
        }
        Motion.makePressable(r.getRoot());
        return r.getRoot();
    }

    @ColorRes
    private static int statusColor(SupportItem s, long now) {
        switch (s.status) {
            case APPROVED:
            case RESOLVED: return R.color.status_success;
            case REJECTED: return R.color.status_error;
            case FIXED: return R.color.orbit_violet;
            default:
                return s.kind == SupportItem.Kind.STUCK && s.daysOpen(now) >= SupportPolicy.URGENT_DAYS
                        ? R.color.status_error : R.color.status_warning;
        }
    }

    private void act(User me, SupportItem s, SupportPolicy.Action a) {
        if (a.needsNote) {
            int title = a == SupportPolicy.Action.MARK_FIXED ? R.string.help_fixed_title
                    : a == SupportPolicy.Action.REOPEN ? R.string.help_reopen_title
                    : a == SupportPolicy.Action.REJECT ? R.string.help_reject_title : R.string.help_reply_title;
            askText(title, R.string.help_note_hint, s.text, note -> ServiceLocator.get(this).supportRepository()
                    .act(me, gid(), s.id, a, note, done(R.string.help_saved, () -> tell(me, s, a, note))));
        } else {
            ServiceLocator.get(this).supportRepository().act(me, gid(), s.id, a, "", done(
                    a == SupportPolicy.Action.APPROVE ? R.string.help_approved : R.string.help_saved,
                    () -> tell(me, s, a, "")));
        }
    }

    private void pickTaskForExtension(User me) {
        List<Task> eligible = new ArrayList<>();
        for (Task t : tasks) {
            if (t.isAssignedTo(me.getUid()) && SupportPolicy.canRequestExtension(t, items)) eligible.add(t);
        }
        if (eligible.isEmpty()) {
            snack(getString(R.string.help_no_tasks_for_extension));
            return;
        }
        String[] names = new String[eligible.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = eligible.get(i).getTitle() + " · " + DueDates.format(eligible.get(i).getDueAtMillis());
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.help_pick_task)
                .setItems(names, (d, which) -> pickDate(me, eligible.get(which)))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void pickDate(User me, Task t) {
        long from = Math.max(t.getDueAtMillis(), System.currentTimeMillis());
        MaterialDatePicker<Long> dp = MaterialDatePicker.Builder.datePicker()
                .setTitleText(getString(R.string.help_new_deadline, t.getTitle()))
                .setSelection(from + 3 * 86_400_000L)
                .setCalendarConstraints(new CalendarConstraints.Builder()
                        .setValidator(DateValidatorPointForward.from(from)).build())
                .build();
        dp.addOnPositiveButtonClickListener(sel -> {
            long requested = DueDates.endOfLocalDay(sel);
            String bad = SupportPolicy.checkExtension(t.getDueAtMillis(), requested, System.currentTimeMillis());
            if (bad != null) {
                snack(bad);
                return;
            }
            askText(R.string.help_reason_title, R.string.help_reason_hint, null, reason ->
                    ServiceLocator.get(this).supportRepository().requestExtension(me, gid(), t, requested, reason,
                            done(R.string.help_sent_extension, () -> com.fyporbit.app.ui.notice.Notify.supervisor(this, me, group,
                                    "More time asked: " + t.getTitle(), reason))));
        });
        dp.show(getSupportFragmentManager(), "extension_date");
    }

    private interface TextAction {
        void run(String text);
    }

    private void askText(int title, int hint, @Nullable String context, TextAction action) {
        DialogTextBinding d = DialogTextBinding.inflate(getLayoutInflater());
        d.textLayout.setHint(getString(hint));
        d.textLayout.setCounterMaxLength(SupportPolicy.TEXT_MAX);
        Texts.clearErrorOnEdit(d.textLayout);
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_send, null);
        if (context != null) b.setMessage(context);
        AlertDialog dialog = b.show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = Texts.of(d.textInput.getText());
            String bad = SupportPolicy.checkText(text);
            d.textLayout.setError(bad);
            if (bad != null || busy) return;
            busy = true;   // a double tap cannot send twice
            action.run(text);
            dialog.dismiss();
        });
    }

    /** Who hears about a Help Desk action: the student for supervisor answers, the supervisor for fixes. */
    private void tell(User me, SupportItem s, SupportPolicy.Action a, String note) {
        String body = note == null || note.isEmpty() ? s.text : note;
        if (a == SupportPolicy.Action.MARK_FIXED) {
            com.fyporbit.app.ui.notice.Notify.supervisor(this, me, group, "To-do fixed", body);
        } else if (a != SupportPolicy.Action.SELF_SOLVED) {
            com.fyporbit.app.ui.notice.Notify.person(this, me, group, s.createdBy, s.kind.label + ": " + a.result.label, body);
        }
    }

    private Callback<Void> done(int message) {
        return done(message, null);
    }

    private Callback<Void> done(int message, @Nullable Runnable after) {
        return new Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                busy = false;
                snack(getString(message));
                if (after != null) after.run();
            }

            @Override
            public void onError(AppError error) {
                busy = false;
                snack(error.getMessage());
            }
        };
    }

    private void snack(String text) {
        Snackbar.make(binding.getRoot(), text, Snackbar.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
