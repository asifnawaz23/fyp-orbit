package com.fyporbit.app.ui.insight;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.insight.DomainClassifier;
import com.fyporbit.app.core.insight.ExtractiveSummarizer;
import com.fyporbit.app.core.insight.InsightSource;
import com.fyporbit.app.core.insight.SimilarityChecker;
import com.fyporbit.app.core.insight.SupervisorRecommender;
import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.SupervisorOption;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Committee / coordinator: summary, domain check, similarity to the archive and recommended
 * supervisors for ONE proposal, each with its reason and source. If the archive or supervisor
 * list cannot load, the other cards still show and manual review is unaffected.
 */
public class ProposalInsightsActivity extends InsightScreenActivity {

    private static final String EXTRA_GROUP = "groupId";

    private final List<Subscription> subs = new ArrayList<>();
    @Nullable private Proposal proposal;
    @Nullable private ProposalRevision revision;
    @Nullable private List<ArchiveProject> archive;
    @Nullable private String archiveError;
    @Nullable private List<SupervisorOption> options;
    @Nullable private String optionsError;

    public static Intent intent(Context c, String groupId) {
        return new Intent(c, ProposalInsightsActivity.class).putExtra(EXTRA_GROUP, groupId);
    }

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COMMITTEE, Role.COORDINATOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.insights_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.insights_intro);
    }

    @Override
    protected void startLoading() {
        String gid = getIntent().getStringExtra(EXTRA_GROUP);
        if (gid == null) return;
        ServiceLocator sl = ServiceLocator.get(this);
        showBusy(true);
        subs.add(sl.proposalRepository().observeProposal(gid, new Callback<Proposal>() {
            @Override
            public void onSuccess(Proposal p) {
                proposal = p;
                if (p != null) binding.toolbar.setSubtitle(p.getGroupName());
                maybeAnalyse();
            }

            @Override
            public void onError(AppError e) {
                showBusy(false);
                showError(e.getMessage());
            }
        }));
        subs.add(sl.proposalRepository().observeRevisions(gid, new Callback<List<ProposalRevision>>() {
            @Override
            public void onSuccess(List<ProposalRevision> list) {
                revision = list.isEmpty() ? null : list.get(0);           // newest first
                maybeAnalyse();
            }

            @Override
            public void onError(AppError e) {
                showBusy(false);
                showError(e.getMessage());
            }
        }));
        subs.add(sl.archiveRepository().observeArchive(new Callback<List<ArchiveProject>>() {
            @Override
            public void onSuccess(List<ArchiveProject> list) {
                archive = list;
                archiveError = null;
                maybeAnalyse();
            }

            @Override
            public void onError(AppError e) {
                archive = Collections.emptyList();
                archiveError = e.getMessage();
                maybeAnalyse();
            }
        }));
        subs.add(sl.allocationRepository().observeSupervisorOptions(new Callback<List<SupervisorOption>>() {
            @Override
            public void onSuccess(List<SupervisorOption> list) {
                options = list;
                optionsError = null;
                maybeAnalyse();
            }

            @Override
            public void onError(AppError e) {
                options = Collections.emptyList();
                optionsError = e.getMessage();
                maybeAnalyse();
            }
        }));
    }

    /** Everything is computed on the pool once all four sources have answered (data or error). */
    private void maybeAnalyse() {
        if (proposal == null || revision == null || archive == null || options == null) return;
        final ProposalRevision rev = revision;
        final List<ArchiveProject> arc = archive;
        final List<SupervisorOption> sups = options;
        final String ownId = proposal.getId();     // an already-archived copy of this project is not "similar"
        final String text = rev.getTitle() + ". " + rev.getDescription() + " " + rev.getObjectives() + " "
                + String.join(" ", rev.getTechnologies());
        compute(() -> new Analysis(
                ExtractiveSummarizer.summarize(rev.getDescription(), 2),
                DomainClassifier.classify(text),
                new SimilarityChecker(arc).check(text, 3, ownId),
                SupervisorRecommender.rank(text, rev.getDomain(), sups, arc)), this::render);
    }

    /** Immutable bundle handed from the worker thread to the UI thread. */
    private static final class Analysis {
        final ExtractiveSummarizer.Summary summary;
        final DomainClassifier.Classification domain;
        final List<SimilarityChecker.Result> similar;
        final List<SupervisorRecommender.Recommendation> supervisors;

        Analysis(ExtractiveSummarizer.Summary summary, DomainClassifier.Classification domain,
                 List<SimilarityChecker.Result> similar, List<SupervisorRecommender.Recommendation> supervisors) {
            this.summary = summary;
            this.domain = domain;
            this.similar = similar;
            this.supervisors = supervisors;
        }
    }

    private void render(Analysis a) {
        if (revision == null || archive == null) return;
        clearCards();
        addCard("SUMMARY · REVISION " + revision.getNumber(), revision.getTitle(), a.summary.text,
                InsightSource.ON_DEVICE, a.summary.reason());

        String declared = revision.getDomain();
        String domainTitle = a.domain.agreesWith(declared)
                ? "Text matches the chosen domain: " + declared
                : "Chosen: " + declared + ". Text looks like: " + a.domain.domain;
        addCard("DOMAIN CHECK", domainTitle, a.domain.reason(), InsightSource.ON_DEVICE,
                "Confidence " + Math.round(a.domain.confidence * 100) + "% of matched keywords");

        if (archiveError != null) {
            addCard("SIMILARITY", "Archive unavailable", "Similarity was skipped: " + archiveError
                    + "\nReview the proposal manually; the decision buttons do not depend on this check.", null, null);
        } else if (a.similar.isEmpty() || a.similar.get(0).level == SimilarityChecker.Level.UNRELATED) {
            addCard("SIMILARITY", "No close match in " + archive.size() + " archived projects",
                    a.similar.isEmpty() ? "" : "Closest: " + a.similar.get(0).project.getTitle() + " · " + a.similar.get(0).reason(),
                    InsightSource.ON_DEVICE, "Near match: 40% or more · related: 15% or more");
        } else {
            SimilarityChecker.Result top = a.similar.get(0);
            List<String> lines = new ArrayList<>();
            for (SimilarityChecker.Result r : a.similar) {
                lines.add(r.level.label + ": " + r.project.getTitle() + " — " + r.reason());
            }
            addCard("SIMILARITY", top.level.label + ": " + top.percent() + "% with \"" + top.project.getTitle() + "\"",
                    bullets(lines), InsightSource.ON_DEVICE,
                    "Evidence for the committee, not an automatic rejection. Near match: 40% or more.");
        }

        if (optionsError != null) {
            addCard("SUPERVISORS", "Supervisor list unavailable", optionsError, null, null);
        } else {
            List<String> lines = new ArrayList<>();
            int shown = 0;
            for (SupervisorRecommender.Recommendation r : a.supervisors) {
                if (shown++ == 4) break;
                lines.add((r.eligible ? "" : "(not available) ") + r.option.getName() + " — fit " + r.percent() + "% · " + r.reason());
            }
            String head = a.supervisors.isEmpty() || !a.supervisors.get(0).eligible
                    ? "No supervisor with free capacity"
                    : "Best fit: " + a.supervisors.get(0).option.getName();
            addCard("RECOMMENDED SUPERVISORS", head, bullets(lines), InsightSource.ON_DEVICE,
                    "Score = 60% expertise + 25% past projects in this domain + 15% free slots. Assign in Allocation.");
        }
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
