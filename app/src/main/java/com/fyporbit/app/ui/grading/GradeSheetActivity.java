package com.fyporbit.app.ui.grading;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.concurrent.AppExecutors;
import com.fyporbit.app.core.grading.Criterion;
import com.fyporbit.app.core.grading.GradeCalculator;
import com.fyporbit.app.core.schedule.DefenseScheduler;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.PublishedResult;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityGradeSheetBinding;
import com.fyporbit.app.databinding.ItemMarkSliderBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.report.ReportPdf;
import com.fyporbit.app.ui.widget.ConfettiView;
import com.fyporbit.app.ui.widget.Motion;
import com.fyporbit.app.ui.widget.MotionPrefs;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One group's grade sheet. What each person sees depends on who they are:
 * a panel member scores the rubric (only their own marks), the group's supervisor grades completed
 * milestones, and the coordinator publishes. Students never open this screen (and the rules hide the draft).
 */
public class GradeSheetActivity extends SecureActivity {

    private static final String EXTRA_GROUP = "groupId";

    private ActivityGradeSheetBinding binding;
    private final List<Subscription> subs = new ArrayList<>();
    private final Map<Criterion, Slider> mySliders = new EnumMap<>(Criterion.class);
    private final Map<String, Slider> milestoneSliders = new LinkedHashMap<>();
    private String gid;
    private User me;
    @Nullable private Defense defense;
    @Nullable private Group group;
    @Nullable private PublishedResult published;
    private Map<String, Map<String, Integer>> sheet = Collections.emptyMap();
    private List<Milestone> milestones = Collections.emptyList();
    private boolean marksFilled;
    private String shownTotal = "";
    @Nullable private GradeCalculator.Breakdown breakdown;

    public static Intent intent(Context c, String groupId) {
        return new Intent(c, GradeSheetActivity.class).putExtra(EXTRA_GROUP, groupId);
    }

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.SUPERVISOR, Role.COMMITTEE, Role.FACULTY, Role.COORDINATOR));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityGradeSheetBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        gid = getIntent().getStringExtra(EXTRA_GROUP);
        me = currentUser();
        if (gid == null || me == null) return;
        ServiceLocator sl = ServiceLocator.get(this);
        subs.add(sl.defenseRepository().observeDefense(gid, cb(d -> {
            defense = d;
            render();
        })));
        subs.add(sl.defenseRepository().observeGradeSheet(gid, cb(s -> {
            sheet = s;
            render();
        })));
        subs.add(sl.workspaceRepository().observeMilestones(gid, cb(m -> {
            milestones = m;
            render();
        })));
        subs.add(sl.defenseRepository().observeResult(gid, cb(r -> {
            published = r;
            render();
        })));
        subs.add(sl.groupRepository().observeGroup(gid, cb(g -> {
            group = g;
            render();
        })));
        binding.saveMarksButton.setOnClickListener(v -> saveMyMarks());
        binding.saveMilestonesButton.setOnClickListener(v -> saveMilestoneMarks());
        binding.publishButton.setOnClickListener(v -> askPublish());
        binding.transcriptButton.setOnClickListener(v -> exportTranscript());
    }

    /** Callback adapter: success goes to {@code ok}; errors show above the cards. */
    private <T> Callback<T> cb(java.util.function.Consumer<T> ok) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                binding.error.setVisibility(View.GONE);
                ok.accept(value);
            }

            @Override
            public void onError(AppError error) {
                binding.error.setText(error.getMessage());
                binding.error.setVisibility(View.VISIBLE);
            }
        };
    }

    private void render() {
        if (defense == null) {
            binding.infoTitle.setText(group == null ? "" : group.getName());
            binding.infoBody.setText(R.string.grade_no_defense);
            binding.marksCard.setVisibility(View.GONE);
        } else {
            binding.toolbar.setSubtitle(defense.getGroupName());
            binding.infoTitle.setText(defense.getProjectTitle().isEmpty() ? defense.getGroupName() : defense.getProjectTitle());
            StringBuilder panel = new StringBuilder();
            for (String uid : defense.getPanelUids()) {
                Map<String, Integer> m = sheet.get(uid);
                boolean done = m != null && m.size() == Criterion.values().length;
                panel.append("\n").append(done ? "✓ " : "○ ").append(defense.panelName(uid));
            }
            String info = getString(R.string.grade_defense_info, DefenseScheduler.clock(defense.getStartsAtMillis()),
                    defense.getDurationMinutes() + " min", defense.getRoom()) + panel;
            binding.infoBody.setText(info);
            boolean onPanel = defense.isOnPanel(me.getUid());
            binding.marksCard.setVisibility(onPanel ? View.VISIBLE : View.GONE);
            if (onPanel) buildMySliders();
        }
        boolean supervisor = group != null && me.getUid().equals(group.getSupervisorUid());
        binding.milestonesCard.setVisibility(supervisor ? View.VISIBLE : View.GONE);
        if (supervisor) buildMilestoneSliders();
        renderResult();
    }

    private void buildMySliders() {
        if (mySliders.isEmpty()) {
            for (Criterion c : Criterion.values()) {
                ItemMarkSliderBinding row = ItemMarkSliderBinding.inflate(LayoutInflater.from(this), binding.marksContainer, true);
                row.label.setText(c.label);
                row.slider.setValueTo(c.max);
                row.value.setText(getString(R.string.mark_value, 0, c.max));
                row.slider.addOnChangeListener((s, value, fromUser) ->
                        row.value.setText(getString(R.string.mark_value, (int) value, c.max)));
                mySliders.put(c, row.slider);
            }
        }
        Map<String, Integer> mine = sheet.get(me.getUid());
        if (!marksFilled && mine != null) {                 // fill once: never overwrite marks being edited
            marksFilled = true;
            for (Criterion c : Criterion.values()) {
                Integer v = mine.get(c.key);
                if (v != null) mySliders.get(c).setValue(Math.max(0, Math.min(c.max, v)));
            }
        }
    }

    private void buildMilestoneSliders() {
        binding.milestonesContainer.removeAllViews();
        Map<String, Float> current = new HashMap<>();
        for (Map.Entry<String, Slider> e : milestoneSliders.entrySet()) current.put(e.getKey(), e.getValue().getValue());
        milestoneSliders.clear();
        for (Milestone m : milestones) {
            ItemMarkSliderBinding row = ItemMarkSliderBinding.inflate(LayoutInflater.from(this), binding.milestonesContainer, true);
            row.label.setText(m.isDone() ? m.getTitle() : getString(R.string.grade_milestone_pending, m.getTitle()));
            row.slider.setEnabled(m.isDone());
            float start = current.containsKey(m.getId()) ? current.get(m.getId()) : m.getScore() == null ? 0 : m.getScore();
            row.slider.setValue(Math.max(0, Math.min(GradeCalculator.MILESTONE_MAX, start)));
            row.value.setText(m.getScore() == null && !current.containsKey(m.getId()) ? getString(R.string.mark_not_graded)
                    : getString(R.string.mark_value, (int) row.slider.getValue(), GradeCalculator.MILESTONE_MAX));
            row.slider.addOnChangeListener((s, value, fromUser) ->
                    row.value.setText(getString(R.string.mark_value, (int) value, GradeCalculator.MILESTONE_MAX)));
            if (m.isDone()) milestoneSliders.put(m.getId(), row.slider);
        }
        binding.milestonesHint.setVisibility(milestones.isEmpty() ? View.VISIBLE : View.GONE);
        binding.saveMilestonesButton.setEnabled(!milestoneSliders.isEmpty());
    }

    private List<GradeCalculator.MilestoneMark> marks() {
        List<GradeCalculator.MilestoneMark> out = new ArrayList<>();
        for (Milestone m : milestones) out.add(new GradeCalculator.MilestoneMark(m.getTitle(), m.getScore()));
        return out;
    }

    private Map<String, String> milestoneLines() {
        Map<String, String> out = new LinkedHashMap<>();
        for (Milestone m : milestones) {
            out.put(m.getTitle(), m.getScore() == null ? "—" : m.getScore() + "/" + GradeCalculator.MILESTONE_MAX);
        }
        return out;
    }

    private void renderResult() {
        List<String> panel = defense == null ? Collections.emptyList() : defense.getPanelUids();
        breakdown = GradeCalculator.compute(sheet, panel, marks());
        GradeCalculator.Breakdown b = breakdown;
        animateTotal(b.total);
        if (!b.letter.equals(String.valueOf(binding.letterText.getText()))) {
            binding.letterText.setText(b.letter);
            Motion.pop(binding.letterText);
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : GradeCalculator.rubricLines(b).entrySet()) {
            sb.append(e.getKey()).append("   ").append(e.getValue()).append('\n');
        }
        sb.append(getString(R.string.grade_rubric_line, b.rubric.format()))
                .append('\n').append(getString(R.string.grade_milestone_line, b.milestones.format(), b.milestonesGraded + "/" + b.milestonesTotal));
        binding.breakdownText.setText(sb.toString());
        binding.statusText.setText(published != null ? getString(R.string.grade_published, published.summary()) : b.status());

        boolean coordinator = me.getRole() == Role.COORDINATOR;
        binding.coordinatorBar.setVisibility(coordinator ? View.VISIBLE : View.GONE);
        binding.publishButton.setText(published == null ? R.string.action_publish : R.string.action_publish_again);
        binding.publishButton.setEnabled(defense != null && (b.isComplete() || published != null));
        binding.transcriptButton.setEnabled(published != null);
    }

    /** Total counts up from the previous value ("0/80" → "68/80"). */
    private void animateTotal(GradeCalculator.Score total) {
        String target = total.format();
        if (target.equals(shownTotal)) return;
        shownTotal = target;
        if (!MotionPrefs.animationsEnabled(this)) {
            binding.totalText.setText(target);
            return;
        }
        ValueAnimator va = ValueAnimator.ofFloat(0f, (float) total.points);
        va.setDuration(900);
        va.setInterpolator(new DecelerateInterpolator());
        va.addUpdateListener(a -> binding.totalText.setText(new GradeCalculator.Score(
                Math.round((float) a.getAnimatedValue() * 10) / 10.0, total.max).format()));
        va.start();
    }

    private void saveMyMarks() {
        Map<String, Integer> marks = new HashMap<>();
        for (Map.Entry<Criterion, Slider> e : mySliders.entrySet()) marks.put(e.getKey().key, (int) e.getValue().getValue());
        binding.saveMarksButton.setEnabled(false);
        ServiceLocator.get(this).defenseRepository().savePanelMarks(gid, me.getUid(), marks, new Callback<Void>() {
            @Override
            public void onSuccess(Void v) {
                binding.saveMarksButton.setEnabled(true);
                Snackbar.make(binding.getRoot(), R.string.marks_saved, Snackbar.LENGTH_SHORT).show();
                Motion.pop(binding.resultCard);
            }

            @Override
            public void onError(AppError e) {
                binding.saveMarksButton.setEnabled(true);
                Snackbar.make(binding.getRoot(), e.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void saveMilestoneMarks() {
        List<String[]> changed = new ArrayList<>();
        for (Milestone m : milestones) {
            Slider s = milestoneSliders.get(m.getId());
            if (s == null) continue;
            int v = (int) s.getValue();
            if (m.getScore() == null || m.getScore() != v) changed.add(new String[]{m.getId(), String.valueOf(v)});
        }
        if (changed.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.marks_unchanged, Snackbar.LENGTH_SHORT).show();
            return;
        }
        binding.saveMilestonesButton.setEnabled(false);
        final int[] left = {changed.size()};
        final boolean[] failed = {false};
        for (String[] c : changed) {
            ServiceLocator.get(this).defenseRepository().gradeMilestone(gid, c[0], Integer.parseInt(c[1]), new Callback<Void>() {
                @Override
                public void onSuccess(Void v) {
                    done();
                }

                @Override
                public void onError(AppError e) {
                    failed[0] = true;
                    Snackbar.make(binding.getRoot(), e.getMessage(), Snackbar.LENGTH_LONG).show();
                    done();
                }

                private void done() {
                    if (--left[0] > 0) return;
                    binding.saveMilestonesButton.setEnabled(true);
                    if (!failed[0]) Snackbar.make(binding.getRoot(), R.string.marks_saved, Snackbar.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void askPublish() {
        if (defense == null || breakdown == null) return;
        GradeCalculator.Breakdown b = breakdown;
        MaterialAlertDialogBuilder d = new MaterialAlertDialogBuilder(this)
                .setTitle(published == null ? R.string.action_publish : R.string.action_publish_again)
                .setMessage(getString(R.string.publish_confirm, defense.getGroupName(), b.total.format(), b.letter))
                .setNegativeButton(R.string.action_cancel, null);
        if (b.isComplete()) d.setPositiveButton(R.string.action_publish, (x, w) -> publish(b));
        if (published != null) d.setNeutralButton(R.string.action_unpublish, (x, w) -> unpublish());
        d.show();
    }

    private void publish(GradeCalculator.Breakdown b) {
        binding.publishButton.setEnabled(false);
        ServiceLocator.get(this).defenseRepository().publish(me, defense, b, milestoneLines(), new Callback<Void>() {
            @Override
            public void onSuccess(Void v) {
                ConfettiView.celebrate(GradeSheetActivity.this);
                Snackbar.make(binding.getRoot(), R.string.published_ok, Snackbar.LENGTH_LONG).show();
            }

            @Override
            public void onError(AppError e) {
                binding.publishButton.setEnabled(true);
                Snackbar.make(binding.getRoot(), e.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void unpublish() {
        ServiceLocator.get(this).defenseRepository().unpublish(gid, new Callback<Void>() {
            @Override
            public void onSuccess(Void v) {
                Snackbar.make(binding.getRoot(), R.string.unpublished_ok, Snackbar.LENGTH_LONG).show();
            }

            @Override
            public void onError(AppError e) {
                Snackbar.make(binding.getRoot(), e.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    /** Draws the transcript PDF on the worker pool, then opens it. */
    private void exportTranscript() {
        if (published == null) return;
        PublishedResult r = published;
        List<String> members = new ArrayList<>(group == null ? Collections.emptyList() : group.getMemberNames().values());
        binding.transcriptButton.setEnabled(false);
        AppExecutors.get().io().execute(() -> {
            File f;
            try {
                f = ReportPdf.transcript(getApplicationContext(), r, members);
            } catch (java.io.IOException e) {
                f = null;
            }
            final File file = f;
            AppExecutors.get().main().execute(() -> {
                if (isFinishing()) return;
                binding.transcriptButton.setEnabled(true);
                if (file == null) Snackbar.make(binding.getRoot(), R.string.pdf_failed, Snackbar.LENGTH_LONG).show();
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
