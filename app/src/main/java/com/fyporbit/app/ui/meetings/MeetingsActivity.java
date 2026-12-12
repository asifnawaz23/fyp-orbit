package com.fyporbit.app.ui.meetings;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.validation.MeetingValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Meeting;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.DialogMeetingBinding;
import com.fyporbit.app.ui.common.DueDates;
import com.fyporbit.app.ui.common.Formats;
import com.fyporbit.app.ui.common.GroupScope;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.common.Texts;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Meetings of one group: upcoming first, then history. The assigned supervisor schedules new ones. */
public class MeetingsActivity extends RecordListActivity {

    private static final String EXTRA_GROUP = "groupId";
    private static final int[] DURATIONS = {15, 30, 45, 60, 90, 120};

    private Subscription scope = Subscription.NONE;
    private Subscription meetingsSub = Subscription.NONE;
    @Nullable private Group group;

    public static Intent intent(Context c, @Nullable String groupId) {
        Intent i = new Intent(c, MeetingsActivity.class);
        if (groupId != null) i.putExtra(EXTRA_GROUP, groupId);
        return i;
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.meetings_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.meetings_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.meetings_empty);
    }

    @Override
    protected void startLoading() {
        User me = currentUser();
        if (me == null) return;
        scope = GroupScope.resolve(this, me, getIntent().getStringExtra(EXTRA_GROUP), new GroupScope.Listener() {
            @Override
            public void onGroup(Group g) {
                boolean first = group == null || !group.getId().equals(g.getId());
                group = g;
                binding.toolbar.setSubtitle(g.getName());
                if (me.getUid().equals(g.getSupervisorUid())) showScheduleButton(me);
                if (first) watch(g.getId());
            }

            @Override
            public void onNoGroup(String message) {
                showError(message);
            }
        });
    }

    private void showScheduleButton(User me) {
        AppCompatButton b = (AppCompatButton) LayoutInflater.from(this).inflate(R.layout.header_action_button, binding.headerSlot, false);
        b.setText(R.string.action_schedule_meeting);
        b.setOnClickListener(v -> showScheduleDialog(me));
        setHeader(b);
    }

    private void watch(String gid) {
        meetingsSub.cancel();
        meetingsSub = ServiceLocator.get(this).communicationRepository().observeMeetings(gid, new Callback<List<Meeting>>() {
            @Override
            public void onSuccess(List<Meeting> list) {
                long now = System.currentTimeMillis();
                List<RecordItem> upcoming = new ArrayList<>();
                List<RecordItem> past = new ArrayList<>();
                for (Meeting m : list) {
                    boolean soon = m.isUpcoming(now);
                    String status = m.getStatus() == Meeting.Status.LIVE ? "Live" : soon ? "Upcoming" : "Ended";
                    int color = m.getStatus() == Meeting.Status.LIVE ? R.color.status_success
                            : soon ? R.color.orbit_cyan : R.color.text_muted;
                    String meta = m.getDurationMinutes() + " min  ·  host " + m.getHostName()
                            + (m.getSummary().isEmpty() ? "" : "  ·  summary saved");
                    RecordItem item = new RecordItem(m.getId(), m.getTitle(), Formats.dateTime(m.getStartsAtMillis()),
                            meta, status, color, null, false);
                    (soon ? upcoming : past).add(item);
                }
                upcoming.addAll(past); // upcoming first (already newest-first from the query)
                showItems(upcoming);
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        });
    }

    @Override
    public void onOpen(RecordItem item) {
        if (group != null) startActivity(MeetingDetailActivity.intent(this, group.getId(), item.id));
    }

    private void showScheduleDialog(User me) {
        if (group == null) return;
        DialogMeetingBinding d = DialogMeetingBinding.inflate(getLayoutInflater());
        final Calendar when = Calendar.getInstance();
        final boolean[] picked = {false, false};
        final int[] duration = {30};
        String[] labels = new String[DURATIONS.length];
        for (int i = 0; i < DURATIONS.length; i++) labels[i] = DURATIONS[i] + " minutes";
        d.durationInput.setSimpleItems(labels);
        d.durationInput.setText(labels[1], false);
        d.durationInput.setOnItemClickListener((p, v, pos, id) -> duration[0] = DURATIONS[pos]);
        Texts.clearErrorOnEdit(d.titleLayout);

        d.dateButton.setOnClickListener(v -> {
            MaterialDatePicker<Long> dp = MaterialDatePicker.Builder.datePicker()
                    .setCalendarConstraints(new CalendarConstraints.Builder()
                            .setValidator(DateValidatorPointForward.now()).build()).build();
            dp.addOnPositiveButtonClickListener(sel -> {
                Calendar local = Calendar.getInstance();
                local.setTimeInMillis(DueDates.endOfLocalDay(sel));
                when.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
                picked[0] = true;
                d.dateButton.setText(DueDates.format(when.getTimeInMillis()));
            });
            dp.show(getSupportFragmentManager(), "date");
        });
        d.timeButton.setOnClickListener(v -> {
            MaterialTimePicker tp = new MaterialTimePicker.Builder().setTimeFormat(TimeFormat.CLOCK_12H)
                    .setHour(15).setMinute(0).build();
            tp.addOnPositiveButtonClickListener(x -> {
                when.set(Calendar.HOUR_OF_DAY, tp.getHour());
                when.set(Calendar.MINUTE, tp.getMinute());
                when.set(Calendar.SECOND, 0);
                when.set(Calendar.MILLISECOND, 0);
                picked[1] = true;
                d.timeButton.setText(String.format(java.util.Locale.ROOT, "%02d:%02d", tp.getHour(), tp.getMinute()));
            });
            tp.show(getSupportFragmentManager(), "time");
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_schedule_meeting)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            long startsAt = picked[0] && picked[1] ? when.getTimeInMillis() : 0L;
            String title = Texts.of(d.titleInput.getText());
            ValidationResult r = MeetingValidator.validateMeeting(title, startsAt, duration[0], System.currentTimeMillis());
            d.titleLayout.setError(r.errorFor(MeetingValidator.TITLE));
            String whenErr = r.errorFor(MeetingValidator.WHEN);
            d.whenError.setText(whenErr);
            d.whenError.setVisibility(whenErr == null ? View.GONE : View.VISIBLE);
            if (!r.isValid()) return;
            v.setEnabled(false);
            ServiceLocator.get(this).communicationRepository().scheduleMeeting(me, group.getId(), title,
                    Texts.of(d.agendaInput.getText()), startsAt, duration[0], new Callback<String>() {
                        @Override
                        public void onSuccess(String id) {
                            dialog.dismiss();
                            toast(getString(R.string.meeting_scheduled));
                            com.fyporbit.app.ui.notice.Notify.members(MeetingsActivity.this, me, group, "Meeting: " + title,
                                    com.fyporbit.app.ui.common.Formats.dateTime(startsAt));
                        }

                        @Override
                        public void onError(AppError error) {
                            v.setEnabled(true);
                            toast(error.getMessage());
                        }
                    });
        });
    }

    @Override
    protected void onDestroy() {
        scope.cancel();
        meetingsSub.cancel();
        super.onDestroy();
    }
}
