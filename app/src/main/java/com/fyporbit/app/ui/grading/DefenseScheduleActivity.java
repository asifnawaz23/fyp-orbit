package com.fyporbit.app.ui.grading;

import android.content.DialogInterface;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.concurrent.AppExecutors;
import com.fyporbit.app.core.schedule.DefenseScheduler;
import com.fyporbit.app.core.validation.DefenseValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.DialogDefenseBinding;
import com.fyporbit.app.ui.common.DueDates;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.report.ReportPdf;
import com.fyporbit.app.ui.widget.ConfettiView;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Coordinator: the defense schedule. "Schedule a defense" previews clashes (room, panel member) while the
 * form is filled; saving books every 30-minute slot atomically, so a clash can never be saved.
 */
public class DefenseScheduleActivity extends RecordListActivity {

    private static final int[] MINUTES = {0, 30};
    private final List<Subscription> subs = new ArrayList<>();
    private final List<Defense> defenses = new ArrayList<>();
    private final Map<String, Group> groups = new HashMap<>();
    private final Map<String, Proposal> approved = new HashMap<>();
    private Map<String, String> staff = Collections.emptyMap();

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COORDINATOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.defense_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.defense_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.defense_empty);
    }

    @Override
    protected void startLoading() {
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        AppCompatButton schedule = (AppCompatButton) LayoutInflater.from(this).inflate(R.layout.header_action_button, actions, false);
        schedule.setText(R.string.action_schedule_defense);
        schedule.setOnClickListener(v -> showScheduleDialog());
        AppCompatButton pdf = (AppCompatButton) LayoutInflater.from(this).inflate(R.layout.header_action_button, actions, false);
        pdf.setText(R.string.action_schedule_pdf);
        pdf.setBackgroundResource(R.drawable.bg_pill);
        pdf.setTextColor(getColor(R.color.text_primary));
        pdf.setOnClickListener(v -> exportPdf());
        actions.addView(schedule);
        actions.addView(pdf);
        setHeader(actions);

        ServiceLocator sl = ServiceLocator.get(this);
        subs.add(sl.defenseRepository().observeAllDefenses(new Callback<List<Defense>>() {
            @Override
            public void onSuccess(List<Defense> list) {
                defenses.clear();
                defenses.addAll(list);
                render();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
        subs.add(sl.groupRepository().observeAllGroups(new Callback<List<Group>>() {
            @Override
            public void onSuccess(List<Group> list) {
                groups.clear();
                for (Group g : list) groups.put(g.getId(), g);
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
        subs.add(sl.proposalRepository().observeByStatus(ProposalStatus.APPROVED, new Callback<List<Proposal>>() {
            @Override
            public void onSuccess(List<Proposal> list) {
                approved.clear();
                for (Proposal p : list) approved.put(p.getId(), p);
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
        subs.add(sl.defenseRepository().observeStaff(new Callback<Map<String, String>>() {
            @Override
            public void onSuccess(Map<String, String> value) {
                staff = value;
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
    }

    private void render() {
        long now = System.currentTimeMillis();
        List<RecordItem> items = new ArrayList<>();
        for (Defense d : defenses) {
            boolean past = d.endsAtMillis() < now;
            items.add(new RecordItem(d.getGroupId(), d.getGroupName(),
                    DefenseScheduler.clock(d.getStartsAtMillis()) + "  ·  " + d.getDurationMinutes() + " min  ·  " + d.getRoom(),
                    getString(R.string.defense_panel_line, String.join(", ", d.getPanelNames())),
                    past ? getString(R.string.defense_status_held) : getString(R.string.defense_status_upcoming),
                    past ? R.color.text_muted : R.color.orbit_cyan,
                    past ? null : getString(R.string.action_cancel_defense), !past));
        }
        showItems(items);
    }

    @Override
    public void onOpen(RecordItem item) {
        startActivity(GradeSheetActivity.intent(this, item.id));
    }

    @Override
    public void onAction(RecordItem item) {
        Defense d = find(item.id);
        if (d == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_cancel_defense)
                .setMessage(getString(R.string.defense_cancel_q, d.getGroupName()))
                .setNegativeButton(R.string.action_keep, null)
                .setPositiveButton(R.string.action_cancel_defense, (x, w) ->
                        ServiceLocator.get(this).defenseRepository().cancel(d, new Callback<Void>() {
                            @Override
                            public void onSuccess(Void v) {
                                toast(getString(R.string.defense_cancelled));
                            }

                            @Override
                            public void onError(AppError e) {
                                toast(e.getMessage());
                            }
                        }))
                .show();
    }

    @Nullable
    private Defense find(String gid) {
        for (Defense d : defenses) if (d.getGroupId().equals(gid)) return d;
        return null;
    }

    /** Approved groups with a supervisor and no defense yet. */
    private List<Group> schedulable() {
        List<Group> out = new ArrayList<>();
        for (Group g : groups.values()) {
            if (approved.containsKey(g.getId()) && g.hasSupervisor() && find(g.getId()) == null) out.add(g);
        }
        out.sort((a, b) -> a.getName().compareTo(b.getName()));
        return out;
    }

    private void showScheduleDialog() {
        List<Group> options = schedulable();
        if (options.isEmpty()) {
            toast(getString(R.string.defense_nothing_to_schedule));
            return;
        }
        User me = currentUser();
        if (me == null) return;
        DialogDefenseBinding d = DialogDefenseBinding.inflate(getLayoutInflater());
        final Group[] chosen = {null};
        final Calendar when = Calendar.getInstance();
        final boolean[] picked = {false, false};
        final int[] duration = {60};
        final List<String> panel = new ArrayList<>();

        String[] groupLabels = new String[options.size()];
        for (int i = 0; i < options.size(); i++) groupLabels[i] = options.get(i).getName();
        d.groupInput.setSimpleItems(groupLabels);
        String[] durLabels = {"30 minutes", "60 minutes", "90 minutes"};
        d.durationInput.setSimpleItems(durLabels);
        d.durationInput.setText(durLabels[1], false);

        Runnable preview = () -> previewConflicts(d, chosen[0], picked[0] && picked[1] ? when.getTimeInMillis() : 0, duration[0], panel);
        d.groupInput.setOnItemClickListener((p, v, pos, id) -> {
            chosen[0] = options.get(pos);
            preview.run();
        });
        d.durationInput.setOnItemClickListener((p, v, pos, id) -> {
            duration[0] = DefenseScheduler.DURATIONS[pos];
            preview.run();
        });
        d.roomInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                preview.run();
            }
        });
        d.dateButton.setOnClickListener(v -> {
            MaterialDatePicker<Long> dp = MaterialDatePicker.Builder.datePicker()
                    .setCalendarConstraints(new CalendarConstraints.Builder().setValidator(DateValidatorPointForward.now()).build())
                    .build();
            dp.addOnPositiveButtonClickListener(sel -> {
                Calendar local = Calendar.getInstance();
                local.setTimeInMillis(DueDates.endOfLocalDay(sel));
                when.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
                picked[0] = true;
                d.dateButton.setText(DueDates.format(when.getTimeInMillis()));
                preview.run();
            });
            dp.show(getSupportFragmentManager(), "date");
        });
        d.timeButton.setOnClickListener(v -> {
            MaterialTimePicker tp = new MaterialTimePicker.Builder().setTimeFormat(TimeFormat.CLOCK_24H)
                    .setHour(10).setMinute(0).build();
            tp.addOnPositiveButtonClickListener(x -> {
                int minute = tp.getMinute() < 15 ? MINUTES[0] : tp.getMinute() < 45 ? MINUTES[1] : 0;   // snap to a slot
                int hour = tp.getMinute() >= 45 ? (tp.getHour() + 1) % 24 : tp.getHour();
                when.set(Calendar.HOUR_OF_DAY, hour);
                when.set(Calendar.MINUTE, minute);
                when.set(Calendar.SECOND, 0);
                when.set(Calendar.MILLISECOND, 0);
                picked[1] = true;
                d.timeButton.setText(String.format(java.util.Locale.ROOT, "%02d:%02d", hour, minute));
                preview.run();
            });
            tp.show(getSupportFragmentManager(), "time");
        });
        d.panelButton.setOnClickListener(v -> pickPanel(d, panel, preview));

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_schedule_defense)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (chosen[0] == null) {
                d.groupLayout.setError(getString(R.string.defense_pick_group));
                return;
            }
            d.groupLayout.setError(null);
            long startsAt = picked[0] && picked[1] ? when.getTimeInMillis() : 0L;
            String room = Texts.of(d.roomInput.getText());
            ValidationResult r = DefenseValidator.validate(startsAt, duration[0], room, panel,
                    chosen[0].getSupervisorUid(), System.currentTimeMillis());
            d.roomLayout.setError(r.errorFor(DefenseValidator.ROOM));
            String whenErr = r.errorFor(DefenseValidator.WHEN);
            d.whenError.setText(whenErr);
            d.whenError.setVisibility(whenErr == null ? View.GONE : View.VISIBLE);
            String panelErr = r.errorFor(DefenseValidator.PANEL);
            if (panelErr != null) {
                d.conflictText.setText(panelErr);
                d.conflictText.setVisibility(View.VISIBLE);
            }
            if (!r.isValid()) return;
            Defense candidate = candidate(chosen[0], startsAt, duration[0], room, panel);
            List<DefenseScheduler.Conflict> clashes = DefenseScheduler.conflicts(candidate, defenses);
            if (!clashes.isEmpty()) {
                d.conflictText.setText(clashes.get(0).describe());
                d.conflictText.setVisibility(View.VISIBLE);
                return;
            }
            v.setEnabled(false);
            ServiceLocator.get(this).defenseRepository().schedule(me, candidate, new Callback<Void>() {
                @Override
                public void onSuccess(Void x) {
                    dialog.dismiss();
                    ConfettiView.celebrate(DefenseScheduleActivity.this);
                    toast(getString(R.string.defense_scheduled, candidate.getGroupName()));
                }

                @Override
                public void onError(AppError e) {
                    v.setEnabled(true);
                    d.conflictText.setText(e.getMessage());       // e.g. a slot booked by someone else just now
                    d.conflictText.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    private Defense candidate(Group g, long startsAt, int minutes, String room, List<String> panel) {
        List<String> names = new ArrayList<>();
        for (String uid : panel) {
            String label = staff.get(uid);
            names.add(label == null ? uid : label.split(" · ")[0]);
        }
        Proposal p = approved.get(g.getId());
        return new Defense(g.getId(), g.getName(), p == null ? "" : p.getTitle(), g.getSupervisorUid(), startsAt, minutes,
                room, panel, names, DefenseScheduler.slotKeys(startsAt, minutes, room, panel));
    }

    /** Live clash preview while the coordinator fills the form. */
    private void previewConflicts(DialogDefenseBinding d, @Nullable Group g, long startsAt, int minutes, List<String> panel) {
        String room = Texts.of(d.roomInput.getText());
        if (g == null || startsAt <= 0 || (panel.isEmpty() && room.isEmpty())) {
            d.conflictText.setVisibility(View.GONE);
            return;
        }
        List<DefenseScheduler.Conflict> c = DefenseScheduler.conflicts(candidate(g, startsAt, minutes, room, panel), defenses);
        if (c.isEmpty()) {
            d.conflictText.setTextColor(getColor(R.color.status_success));
            d.conflictText.setText(R.string.defense_no_clash);
        } else {
            d.conflictText.setTextColor(getColor(R.color.status_error));
            StringBuilder sb = new StringBuilder();
            for (DefenseScheduler.Conflict x : c) sb.append(sb.length() == 0 ? "" : "\n").append("⚠ ").append(x.describe());
            d.conflictText.setText(sb.toString());
        }
        d.conflictText.setVisibility(View.VISIBLE);
    }

    private void pickPanel(DialogDefenseBinding d, List<String> panel, Runnable preview) {
        List<String> uids = new ArrayList<>(staff.keySet());
        String[] labels = new String[uids.size()];
        boolean[] checked = new boolean[uids.size()];
        for (int i = 0; i < uids.size(); i++) {
            labels[i] = staff.get(uids.get(i));
            checked[i] = panel.contains(uids.get(i));
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_pick_panel)
                .setMultiChoiceItems(labels, checked, (x, which, isChecked) -> checked[which] = isChecked)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_ok, (x, w) -> {
                    panel.clear();
                    Map<String, String> chosenNames = new LinkedHashMap<>();
                    for (int i = 0; i < uids.size(); i++) {
                        if (checked[i]) {
                            panel.add(uids.get(i));
                            chosenNames.put(uids.get(i), labels[i].split(" · ")[0]);
                        }
                    }
                    d.panelText.setText(chosenNames.isEmpty() ? "" : String.join(", ", chosenNames.values()));
                    preview.run();
                })
                .show();
    }

    private void exportPdf() {
        List<Defense> copy = new ArrayList<>(defenses);
        AppExecutors.get().io().execute(() -> {
            File f;
            try {
                f = ReportPdf.defenseSchedule(getApplicationContext(), copy);
            } catch (java.io.IOException e) {
                f = null;
            }
            final File file = f;
            AppExecutors.get().main().execute(() -> {
                if (isFinishing()) return;
                if (file == null) toast(getString(R.string.pdf_failed));
                else ReportPdf.open(this, file);
            });
        });
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
