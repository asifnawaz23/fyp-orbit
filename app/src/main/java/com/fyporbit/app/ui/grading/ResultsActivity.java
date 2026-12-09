package com.fyporbit.app.ui.grading;

import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.analytics.BadgeEngine;
import com.fyporbit.app.core.analytics.ReadinessChecklist;
import com.fyporbit.app.core.concurrent.AppExecutors;
import com.fyporbit.app.core.schedule.DefenseScheduler;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.PublishedResult;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.common.GroupScope;
import com.fyporbit.app.ui.insight.InsightScreenActivity;
import com.fyporbit.app.ui.report.ReportPdf;
import com.fyporbit.app.ui.widget.ConfettiView;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Student: published result (never the draft marks), defense details, the readiness checklist and badges.
 * Everything updates live: the moment the coordinator publishes, the result appears with confetti.
 */
public class ResultsActivity extends InsightScreenActivity {

    private final List<Subscription> subs = new ArrayList<>();
    private Subscription scope = Subscription.NONE;
    @Nullable private Group group;
    @Nullable private Proposal proposal;
    @Nullable private Defense defense;
    @Nullable private PublishedResult result;
    private List<Task> tasks = Collections.emptyList();
    private List<Milestone> milestones = Collections.emptyList();
    private AppCompatButton pdfButton;
    private boolean resultSeen;
    private final Runnable renderTask = this::render;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.STUDENT));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.results_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.results_intro);
    }

    @Override
    protected void startLoading() {
        User me = currentUser();
        if (me == null) return;
        pdfButton = (AppCompatButton) LayoutInflater.from(this).inflate(R.layout.header_action_button, binding.topSlot, false);
        pdfButton.setText(R.string.action_transcript_pdf);
        pdfButton.setOnClickListener(v -> exportTranscript());
        setTop(pdfButton);
        pdfButton.setVisibility(View.GONE);
        showBusy(true);
        scope = GroupScope.resolve(this, me, null, new GroupScope.Listener() {
            @Override
            public void onGroup(Group g) {
                boolean first = group == null;
                group = g;
                if (first) watch(g.getId());
                scheduleRender();
            }

            @Override
            public void onNoGroup(String message) {
                showBusy(false);
                render();
            }
        });
    }

    private void watch(String gid) {
        ServiceLocator sl = ServiceLocator.get(this);
        subs.add(sl.proposalRepository().observeProposal(gid, cb(p -> proposal = p)));
        subs.add(sl.workspaceRepository().observeTasks(gid, cb(t -> tasks = t)));
        subs.add(sl.workspaceRepository().observeMilestones(gid, cb(m -> milestones = m)));
        subs.add(sl.defenseRepository().observeDefense(gid, cb(d -> defense = d)));
        subs.add(sl.defenseRepository().observeResult(gid, cb(r -> {
            boolean justPublished = result == null && r != null && resultSeen;
            result = r;
            resultSeen = true;
            if (justPublished) ConfettiView.celebrate(this);
        })));
    }

    private <T> Callback<T> cb(java.util.function.Consumer<T> set) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                set.accept(value);
                scheduleRender();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        };
    }

    /** Live listeners fire in bursts; draw once per burst so the cards do not flicker. */
    private void scheduleRender() {
        binding.cards.removeCallbacks(renderTask);
        binding.cards.postDelayed(renderTask, 150);
    }

    private void render() {
        showBusy(false);
        clearCards();
        User me = currentUser();
        if (me == null) return;
        long now = System.currentTimeMillis();
        pdfButton.setVisibility(result == null ? View.GONE : View.VISIBLE);

        if (result != null) {
            StringBuilder body = new StringBuilder();
            for (Map.Entry<String, String> e : result.getRubric().entrySet()) body.append(e.getKey()).append("   ").append(e.getValue()).append('\n');
            if (!result.getMilestones().isEmpty()) body.append('\n');
            for (Map.Entry<String, String> e : result.getMilestones().entrySet()) body.append(e.getKey()).append("   ").append(e.getValue()).append('\n');
            addCard(getString(R.string.results_published_label), result.summary(), body.toString().trim(), null,
                    getString(R.string.results_published_by, result.getPublishedByName()));
        } else {
            addCard(getString(R.string.results_label), getString(R.string.results_not_published),
                    getString(R.string.results_not_published_body), null, null);
        }

        if (group == null) {
            addCard(getString(R.string.results_defense_label), getString(R.string.results_no_group), "", null, null);
        } else if (defense == null) {
            addCard(getString(R.string.results_defense_label), getString(R.string.results_no_defense),
                    getString(R.string.results_no_defense_body), null, null);
        } else {
            addCard(getString(R.string.results_defense_label), DefenseScheduler.clock(defense.getStartsAtMillis()),
                    getString(R.string.results_defense_body, defense.getRoom(), defense.getDurationMinutes() + " min",
                            String.join(", ", defense.getPanelNames())), null, null);
        }

        ReadinessChecklist.Report ready = ReadinessChecklist.evaluate(group, proposal, tasks, milestones, defense, now);
        List<String> lines = new ArrayList<>();
        for (ReadinessChecklist.Item i : ready.items) lines.add((i.done ? "✓  " : "○  ") + i.label);
        ReadinessChecklist.Item next = ready.nextStep();
        addCard(getString(R.string.results_ready_label, ready.percent()), ready.headline(),
                String.join("\n", lines) + (next == null ? "" : "\n\n" + getString(R.string.results_next_step, next.hint)),
                null, null);

        List<BadgeEngine.Badge> badges = BadgeEngine.evaluate(me.getUid(), proposal, tasks, milestones, ready.percent(),
                result == null ? null : result.getLetter(), now);
        // one short line per badge: earned first, locked ones show only their progress
        List<String> b = new ArrayList<>();
        for (BadgeEngine.Badge x : badges) if (x.earned) b.add(x.emoji + "  " + x.title);
        for (BadgeEngine.Badge x : badges) {
            if (!x.earned) b.add("Locked: " + x.title + " · " + x.progress);
        }
        addCard(getString(R.string.results_badges_label), getString(R.string.results_badges_title,
                BadgeEngine.earnedCount(badges), badges.size()), String.join("\n", b), null, null);
    }

    private void exportTranscript() {
        if (result == null) return;
        PublishedResult r = result;
        List<String> members = new ArrayList<>(group == null ? Collections.emptyList() : group.getMemberNames().values());
        pdfButton.setEnabled(false);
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
                pdfButton.setEnabled(true);
                if (file == null) showError(getString(R.string.pdf_failed));
                else ReportPdf.open(this, file);
            });
        });
    }

    @Override
    protected void onDestroy() {
        scope.cancel();
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
