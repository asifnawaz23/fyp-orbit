package com.fyporbit.app.ui.meetings;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.concurrent.AppExecutors;
import com.fyporbit.app.core.concurrent.AttendanceRegister;
import com.fyporbit.app.core.concurrent.MeetingCountdown;
import com.fyporbit.app.core.concurrent.QrPayload;
import com.fyporbit.app.core.concurrent.QrTokenRotator;
import com.fyporbit.app.core.security.Clock;
import com.fyporbit.app.data.model.AttendanceRecord;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Meeting;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.CommunicationRepository;
import com.fyporbit.app.databinding.ActivityMeetingDetailBinding;
import com.fyporbit.app.databinding.DialogTextBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.Formats;
import com.fyporbit.app.ui.common.Texts;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.util.ArrayList;
import java.util.List;

/**
 * One meeting. Shows the three Java-lab thread ideas working together:
 *  - {@link MeetingCountdown}: a thread that sleeps 1 s and updates "Starts in 00:14:59" (start/sleep/stop);
 *  - {@link QrTokenRotator}: while the host shows attendance, a thread makes a new QR token every 30 s;
 *  - {@link AttendanceRegister}: synchronized guard so repeated scans check in only once.
 * Students join the Jitsi call, set a reminder and scan the QR; the host ends it with a summary.
 */
public class MeetingDetailActivity extends SecureActivity {

    private static final String EXTRA_GROUP = "groupId";
    private static final String EXTRA_MEETING = "meetingId";
    private static final long QR_ROTATE_MILLIS = 30_000L;
    private static final long QR_VALID_MILLIS = 45_000L;   // a little longer than the rotation period

    private ActivityMeetingDetailBinding binding;
    private CommunicationRepository repo;
    private final List<Subscription> subs = new ArrayList<>();
    @Nullable private Meeting meeting;
    @Nullable private Group group;
    @Nullable private User me;
    private List<AttendanceRecord> attendance = new ArrayList<>();
    @Nullable private MeetingCountdown countdown;
    @Nullable private QrTokenRotator rotator;
    private boolean started;
    private String groupId;
    private String meetingId;

    private final ActivityResultLauncher<ScanOptions> scanner =
            registerForActivityResult(new ScanContract(), r -> onScanned(r.getContents()));
    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> setReminder());

    public static Intent intent(Context c, String groupId, String meetingId) {
        return new Intent(c, MeetingDetailActivity.class).putExtra(EXTRA_GROUP, groupId).putExtra(EXTRA_MEETING, meetingId);
    }

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMeetingDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        me = currentUser();
        groupId = getIntent().getStringExtra(EXTRA_GROUP);
        meetingId = getIntent().getStringExtra(EXTRA_MEETING);
        if (me == null || groupId == null || meetingId == null) return;
        repo = ServiceLocator.get(this).communicationRepository();

        binding.joinButton.setOnClickListener(v -> joinCall());
        binding.remindButton.setOnClickListener(v -> askThenRemind());
        binding.calendarButton.setOnClickListener(v -> {
            if (meeting == null) return;
            com.fyporbit.app.ui.common.CalendarExport.event(this, meeting.getTitle(), meeting.getAgenda(),
                    meeting.getStartsAtMillis(), meeting.getStartsAtMillis() + meeting.getDurationMinutes() * 60_000L);
        });
        binding.scanButton.setOnClickListener(v -> scanner.launch(new ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt(getString(R.string.scan_prompt))
                .setBeepEnabled(false)
                .setOrientationLocked(false)));
        binding.qrButton.setOnClickListener(v -> toggleQr());
        binding.endButton.setOnClickListener(v -> askSummaryAndEnd());

        subs.add(ServiceLocator.get(this).groupRepository().observeGroup(groupId, new Callback<Group>() {
            @Override
            public void onSuccess(Group g) {
                group = g;
                render();
            }

            @Override
            public void onError(AppError e) {
                showError(e.getMessage());
            }
        }));
        subs.add(repo.observeMeeting(groupId, meetingId, new Callback<Meeting>() {
            @Override
            public void onSuccess(Meeting m) {
                boolean firstLoad = meeting == null;
                meeting = m;
                if (firstLoad && started) startCountdown();
                if (m.getStatus() == Meeting.Status.ENDED) stopRotator();
                render();
            }

            @Override
            public void onError(AppError e) {
                showError(e.getMessage());
            }
        }));
        subs.add(repo.observeAttendance(groupId, meetingId, new Callback<List<AttendanceRecord>>() {
            @Override
            public void onSuccess(List<AttendanceRecord> list) {
                attendance = list;
                render();
            }

            @Override
            public void onError(AppError e) {
                // members may read attendance; nothing to show otherwise
            }
        }));
    }

    // ---------------- lifecycle: threads run only while the screen is visible ----------------

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (meeting != null) startCountdown();
    }

    @Override
    protected void onStop() {
        started = false;
        if (countdown != null) {
            countdown.stopWorker();          // safe stop (flag + interrupt), never Thread.stop()
            countdown = null;
        }
        stopRotator();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }

    private void startCountdown() {
        Meeting m = meeting;
        if (m == null || countdown != null) return;
        countdown = new MeetingCountdown(m.getStartsAtMillis(), m.getDurationMinutes() * 60_000L, Clock.SYSTEM, 1000,
                label -> runOnUiThread(() -> binding.countdown.setText(label)));   // worker → UI thread
        countdown.start();
    }

    // ---------------- rendering ----------------

    private void render() {
        Meeting m = meeting;
        if (m == null || me == null) return;
        boolean host = me.getUid().equals(m.getHostUid());
        boolean member = group != null && group.isMember(me.getUid());
        boolean live = m.getStatus() == Meeting.Status.LIVE;
        boolean ended = m.getStatus() == Meeting.Status.ENDED;
        boolean checkedIn = false;
        for (AttendanceRecord a : attendance) if (a.getUid().equals(me.getUid())) checkedIn = true;

        binding.card.setVisibility(View.VISIBLE);
        binding.status.setText(m.getStatus().label);
        binding.status.setTextColor(getColor(live ? R.color.status_success : ended ? R.color.text_muted : R.color.orbit_cyan));
        binding.title.setText(m.getTitle());
        binding.when.setText(getString(R.string.meeting_when, Formats.dateTime(m.getStartsAtMillis()),
                m.getDurationMinutes(), m.getHostName()));
        binding.agenda.setText(m.getAgenda().isEmpty() ? getString(R.string.meeting_no_agenda) : m.getAgenda());
        binding.joinButton.setVisibility(ended ? View.GONE : View.VISIBLE);
        binding.remindButton.setVisibility(ended || host ? View.GONE : View.VISIBLE);

        // student: scan when live, or show that attendance is recorded
        binding.scanButton.setVisibility(member && live && !checkedIn ? View.VISIBLE : View.GONE);
        binding.checkedIn.setVisibility(member && checkedIn ? View.VISIBLE : View.GONE);

        // host: QR + attendance + end
        binding.hostCard.setVisibility(host ? View.VISIBLE : View.GONE);
        binding.qrButton.setVisibility(host && !ended ? View.VISIBLE : View.GONE);
        binding.qrButton.setText(rotator != null ? R.string.action_stop_qr : R.string.action_start_qr);
        binding.qrBox.setVisibility(host && rotator != null && m.getQrToken() != null ? View.VISIBLE : View.GONE);
        binding.endButton.setVisibility(host && !ended ? View.VISIBLE : View.GONE);
        int total = group == null ? 0 : group.getMemberUids().size();
        StringBuilder names = new StringBuilder();
        for (AttendanceRecord a : attendance) {
            if (names.length() > 0) names.append('\n');
            names.append("✓ ").append(a.getName()).append("  ·  ").append(Formats.dateTime(a.getCheckedAtMillis()));
        }
        binding.attendanceCount.setText(getString(R.string.attendance_count, attendance.size(), total));
        binding.attendanceList.setText(names.length() == 0 ? getString(R.string.attendance_none) : names);
        binding.attendanceCard.setVisibility(host || ended ? View.VISIBLE : View.GONE);

        binding.summaryCard.setVisibility(ended ? View.VISIBLE : View.GONE);
        binding.summary.setText(m.getSummary().isEmpty() ? getString(R.string.meeting_no_summary) : m.getSummary());

        if (host && rotator != null && m.getQrToken() != null) showQr(new QrPayload(groupId, meetingId, m.getQrToken()));
    }

    private void showError(@Nullable String message) {
        binding.error.setText(message);
        binding.error.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    // ---------------- host: rotating attendance QR ----------------

    private void toggleQr() {
        if (rotator != null) {
            stopRotator();
            render();
            return;
        }
        rotator = new QrTokenRotator(QR_ROTATE_MILLIS, token ->
                repo.publishQrToken(groupId, meetingId, token, System.currentTimeMillis() + QR_VALID_MILLIS,
                        new Callback<Void>() {
                            @Override
                            public void onSuccess(Void v) {
                                // the meeting listener receives the new token and redraws the QR
                            }

                            @Override
                            public void onError(AppError e) {
                                runOnUiThread(() -> Snackbar.make(binding.getRoot(), e.getMessage(), Snackbar.LENGTH_LONG).show());
                            }
                        }));
        rotator.start();
        render();
    }

    private void stopRotator() {
        if (rotator != null) {
            rotator.stopWorker();
            rotator = null;
        }
    }

    /** QR drawing is CPU work: done on the thread pool, then shown on the UI thread. */
    private void showQr(QrPayload payload) {
        int size = (int) (240 * getResources().getDisplayMetrics().density);
        int dark = ContextCompat.getColor(this, R.color.text_primary);
        int light = ContextCompat.getColor(this, R.color.glass_fill);
        String content = payload.encode();
        AppExecutors.get().io().execute(() -> {
            Bitmap bmp = QrBitmaps.render(content, size, dark, light);
            AppExecutors.get().main().execute(() -> {
                if (bmp != null && !isFinishing()) binding.qrImage.setImageBitmap(bmp);
            });
        });
    }

    private void askSummaryAndEnd() {
        DialogTextBinding d = DialogTextBinding.inflate(getLayoutInflater());
        d.textLayout.setHint(getString(R.string.label_summary));
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_end_meeting)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_end_meeting, (x, w) -> {
                    stopRotator();
                    repo.endMeeting(groupId, meetingId, Texts.of(d.textInput.getText()), new Callback<Void>() {
                        @Override
                        public void onSuccess(Void v) {
                            Snackbar.make(binding.getRoot(), R.string.meeting_ended, Snackbar.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(AppError e) {
                            Snackbar.make(binding.getRoot(), e.getMessage(), Snackbar.LENGTH_LONG).show();
                        }
                    });
                })
                .show();
    }

    // ---------------- student: scan, call, reminder ----------------

    private void onScanned(@Nullable String text) {
        if (text == null || me == null) return;                       // scanner cancelled
        QrPayload p = QrPayload.parse(text);
        if (p == null || !p.groupId.equals(groupId) || !p.meetingId.equals(meetingId)) {
            Snackbar.make(binding.getRoot(), R.string.scan_wrong_code, Snackbar.LENGTH_LONG).show();
            return;
        }
        AttendanceRegister register = ServiceLocator.get(this).attendanceRegister();
        if (!register.tryMark(meetingId, me.getUid())) {               // synchronized: one check-in only
            Snackbar.make(binding.getRoot(), R.string.scan_already, Snackbar.LENGTH_SHORT).show();
            return;
        }
        repo.checkIn(me, p, new Callback<Boolean>() {
            @Override
            public void onSuccess(Boolean newlyRecorded) {
                if (newlyRecorded) com.fyporbit.app.ui.widget.ConfettiView.celebrate(MeetingDetailActivity.this);
                Snackbar.make(binding.getRoot(), newlyRecorded ? R.string.scan_ok : R.string.scan_already,
                        Snackbar.LENGTH_LONG).show();
            }

            @Override
            public void onError(AppError e) {
                register.forget(meetingId, me.getUid());               // allow a retry with the new code
                Snackbar.make(binding.getRoot(), e.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void joinCall() {
        if (meeting == null) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(meeting.callUrl())));
        } catch (ActivityNotFoundException e) {
            Snackbar.make(binding.getRoot(), R.string.no_browser, Snackbar.LENGTH_LONG).show();
        }
    }

    private void askThenRemind() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            setReminder();
        }
    }

    private void setReminder() {
        if (meeting == null) return;
        MeetingReminders.ensureChannel(this);
        long at = MeetingReminders.schedule(this, meeting);
        Snackbar.make(binding.getRoot(), at == 0 ? getString(R.string.reminder_too_late)
                : getString(R.string.reminder_set, Formats.dateTime(at)),
                Snackbar.LENGTH_LONG).show();
    }
}
