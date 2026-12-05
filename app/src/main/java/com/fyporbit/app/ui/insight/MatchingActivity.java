package com.fyporbit.app.ui.insight;

import android.content.Intent;
import android.view.LayoutInflater;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.insight.InsightSource;
import com.fyporbit.app.core.insight.StableMatcher;
import com.fyporbit.app.core.insight.SupervisorRecommender;
import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.SupervisorOption;
import com.fyporbit.app.ui.committee.AllocationActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Advisory Gale–Shapley matching of approved, unassigned groups to supervisors with free slots.
 * Preferences come from SupervisorRecommender scores. Nothing is written: the committee assigns in
 * Allocation, where the transaction and the rules enforce the capacity cap.
 */
public class MatchingActivity extends InsightScreenActivity {

    private final List<Subscription> subs = new ArrayList<>();
    @Nullable private List<Proposal> approved;
    @Nullable private List<Group> groups;
    @Nullable private List<SupervisorOption> options;
    private List<ArchiveProject> archive = Collections.emptyList();
    private boolean archiveAnswered;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COMMITTEE, Role.COORDINATOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.matching_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.matching_intro);
    }

    @Override
    protected void startLoading() {
        AppCompatButton open = (AppCompatButton) LayoutInflater.from(this)
                .inflate(R.layout.header_action_button, binding.topSlot, false);
        open.setText(R.string.action_open_allocation);
        open.setOnClickListener(v -> startActivity(new Intent(this, AllocationActivity.class)));
        setTop(open);
        showBusy(true);
        ServiceLocator sl = ServiceLocator.get(this);
        subs.add(sl.proposalRepository().observeByStatus(ProposalStatus.APPROVED, new Callback<List<Proposal>>() {
            @Override
            public void onSuccess(List<Proposal> list) {
                approved = list;
                maybeMatch();
            }

            @Override
            public void onError(AppError e) {
                showError(e.getMessage());
            }
        }));
        subs.add(sl.groupRepository().observeAllGroups(new Callback<List<Group>>() {
            @Override
            public void onSuccess(List<Group> list) {
                groups = list;
                maybeMatch();
            }

            @Override
            public void onError(AppError e) {
                showError(e.getMessage());
            }
        }));
        subs.add(sl.allocationRepository().observeSupervisorOptions(new Callback<List<SupervisorOption>>() {
            @Override
            public void onSuccess(List<SupervisorOption> list) {
                options = list;
                maybeMatch();
            }

            @Override
            public void onError(AppError e) {
                showError(e.getMessage());
            }
        }));
        subs.add(sl.archiveRepository().observeArchive(new Callback<List<ArchiveProject>>() {
            @Override
            public void onSuccess(List<ArchiveProject> list) {
                archive = list;
                archiveAnswered = true;
                maybeMatch();
            }

            @Override
            public void onError(AppError e) {
                archiveAnswered = true;                 // match on expertise and capacity only
                maybeMatch();
            }
        }));
    }

    private void maybeMatch() {
        if (approved == null || groups == null || options == null || !archiveAnswered) return;
        final List<Proposal> props = new ArrayList<>(approved);
        final List<Group> gs = new ArrayList<>(groups);
        final List<SupervisorOption> sups = new ArrayList<>(options);
        final List<ArchiveProject> arc = archive;
        compute(() -> plan(props, gs, sups, arc), this::render);
    }

    /** The matching inputs and output, built on the worker thread. */
    static final class Plan {
        final List<Proposal> waiting = new ArrayList<>();
        final Map<String, List<String>> groupPrefs = new LinkedHashMap<>();
        final Map<String, List<String>> supervisorPrefs = new HashMap<>();
        final Map<String, Integer> capacity = new HashMap<>();
        final Map<String, Map<String, SupervisorRecommender.Recommendation>> recs = new HashMap<>();
        final Map<String, String> names = new HashMap<>();
        StableMatcher.Result result;
        boolean stable;
    }

    static Plan plan(List<Proposal> approved, List<Group> groups, List<SupervisorOption> options, List<ArchiveProject> archive) {
        Plan p = new Plan();
        Map<String, Group> byId = new HashMap<>();
        for (Group g : groups) byId.put(g.getId(), g);
        for (Proposal pr : approved) {
            Group g = byId.get(pr.getId());
            if (g != null && !g.hasSupervisor()) p.waiting.add(pr);
        }
        p.waiting.sort((a, b) -> Long.compare(a.getSubmittedAtMillis(), b.getSubmittedAtMillis()));
        for (SupervisorOption o : options) {
            p.names.put(o.getUid(), o.getName());
            if (o.canTakeGroup()) p.capacity.put(o.getUid(), o.getLoad().freeSlots());
        }
        Map<String, Map<String, Double>> score = new HashMap<>();
        for (Proposal pr : p.waiting) {
            List<SupervisorRecommender.Recommendation> ranked =
                    SupervisorRecommender.rank(pr.getTitle(), pr.getDomain(), options, archive);
            List<String> prefs = new ArrayList<>();
            Map<String, SupervisorRecommender.Recommendation> mine = new HashMap<>();
            for (SupervisorRecommender.Recommendation r : ranked) {
                if (!r.eligible) continue;
                prefs.add(r.option.getUid());
                mine.put(r.option.getUid(), r);
                score.computeIfAbsent(r.option.getUid(), k -> new HashMap<>()).put(pr.getId(), r.score);
            }
            p.groupPrefs.put(pr.getId(), prefs);
            p.recs.put(pr.getId(), mine);
        }
        // a supervisor prefers the groups that fit them best; earlier submission breaks ties
        List<String> order = new ArrayList<>();
        for (Proposal pr : p.waiting) order.add(pr.getId());
        for (Map.Entry<String, Map<String, Double>> e : score.entrySet()) {
            List<String> gsorted = new ArrayList<>(e.getValue().keySet());
            gsorted.sort((a, b) -> {
                int c = Double.compare(e.getValue().get(b), e.getValue().get(a));
                return c != 0 ? c : Integer.compare(order.indexOf(a), order.indexOf(b));
            });
            p.supervisorPrefs.put(e.getKey(), gsorted);
        }
        p.result = StableMatcher.match(p.groupPrefs, p.supervisorPrefs, p.capacity);
        p.stable = StableMatcher.isStable(p.result, p.groupPrefs, p.supervisorPrefs, p.capacity);
        return p;
    }

    private void render(Plan p) {
        clearCards();
        int freeSlots = 0;
        for (int c : p.capacity.values()) freeSlots += c;
        addCard("ADVISORY · GALE-SHAPLEY", p.waiting.size() + (p.waiting.size() == 1 ? " approved group waits · " : " approved groups wait · ")
                        + freeSlots + (freeSlots == 1 ? " free slot" : " free slots"),
                getString(R.string.matching_explain), InsightSource.ON_DEVICE,
                p.waiting.isEmpty() ? null : "Stable result: " + (p.stable ? "yes (no group and supervisor would both swap)" : "no"));
        for (Proposal pr : p.waiting) {
            String sup = p.result.assignment.get(pr.getId());
            if (sup == null) continue;
            List<String> prefs = p.groupPrefs.get(pr.getId());
            SupervisorRecommender.Recommendation r = p.recs.get(pr.getId()).get(sup);
            int rank = prefs == null ? 0 : prefs.indexOf(sup) + 1;
            addCard("SUGGESTED PAIR", pr.getGroupName() + "  ->  " + p.names.get(sup),
                    pr.getTitle() + " (" + pr.getDomain() + ")\nGroup's choice " + rank + " of " + (prefs == null ? 0 : prefs.size())
                            + (r == null ? "" : " · fit " + r.percent() + "% · " + r.reason()),
                    null, null);
        }
        if (!p.result.unmatched.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (Proposal pr : p.waiting) if (p.result.unmatched.contains(pr.getId())) names.add(pr.getGroupName() + ": " + pr.getTitle());
            addCard("NOT MATCHED", names.size() + " group" + (names.size() == 1 ? "" : "s") + " without a free supervisor",
                    bullets(names), null, "Add capacity or approve new supervisors, then assign in Allocation.");
        }
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
