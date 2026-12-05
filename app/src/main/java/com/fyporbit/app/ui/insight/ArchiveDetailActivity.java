package com.fyporbit.app.ui.insight;

import android.content.Context;
import android.content.Intent;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.insight.DomainClassifier;
import com.fyporbit.app.core.insight.InsightSource;
import com.fyporbit.app.core.insight.SimilarityChecker;
import com.fyporbit.app.data.model.ArchiveProject;

import java.util.ArrayList;
import java.util.List;

/** One archived project: its record, a domain check and related archived projects with reasons. */
public class ArchiveDetailActivity extends InsightScreenActivity {

    private static final String EXTRA_ID = "archiveId";
    private Subscription sub = Subscription.NONE;

    public static Intent intent(Context c, String id) {
        return new Intent(c, ArchiveDetailActivity.class).putExtra(EXTRA_ID, id);
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.archive_detail_title);
    }

    @Override
    protected String screenIntro() {
        return "";
    }

    @Override
    protected void startLoading() {
        String id = getIntent().getStringExtra(EXTRA_ID);
        if (id == null) return;
        showBusy(true);
        sub = ServiceLocator.get(this).archiveRepository().observeArchive(new Callback<List<ArchiveProject>>() {
            @Override
            public void onSuccess(List<ArchiveProject> list) {
                ArchiveProject found = null;
                for (ArchiveProject p : list) if (p.getId().equals(id)) found = p;
                if (found == null) {
                    showBusy(false);
                    showError(getString(R.string.archive_not_found));
                    return;
                }
                final ArchiveProject p = found;
                compute(() -> new Analysis(DomainClassifier.classify(p.searchableText()),
                        new SimilarityChecker(list).check(p.searchableText(), 3, p.getId())),
                        a -> render(p, a.domain, a.related));
            }

            @Override
            public void onError(AppError error) {
                showBusy(false);
                showError(error.getMessage());
            }
        });
    }

    /** Worker-thread result, handed to the UI thread unchanged. */
    private static final class Analysis {
        final DomainClassifier.Classification domain;
        final List<SimilarityChecker.Result> related;

        Analysis(DomainClassifier.Classification domain, List<SimilarityChecker.Result> related) {
            this.domain = domain;
            this.related = related;
        }
    }

    private void render(ArchiveProject p, DomainClassifier.Classification c, List<SimilarityChecker.Result> related) {
        clearCards();
        binding.toolbar.setSubtitle(String.valueOf(p.getYear()));
        StringBuilder body = new StringBuilder(p.getDescription());
        body.append("\n\nGroup: ").append(p.getGroupName());
        if (!p.getSupervisorName().isEmpty()) body.append("\nSupervisor: ").append(p.getSupervisorName());
        if (!p.getLanguages().isEmpty()) body.append("\nLanguages: ").append(String.join(", ", p.getLanguages()));
        if (!p.getTechnologies().isEmpty()) body.append("\nTechnologies: ").append(String.join(", ", p.getTechnologies()));
        addCard(p.getYear() + " · " + p.getDomain().toUpperCase(java.util.Locale.ROOT), p.getTitle(), body, null,
                p.getSourceGroupId() == null ? "Fictional development fixture (seed data)" : "Archived from an approved group");

        addCard("DOMAIN CHECK", c.agreesWith(p.getDomain()) ? "Text matches " + p.getDomain()
                : "Filed as " + p.getDomain() + ", text looks like " + c.domain, c.reason(), InsightSource.ON_DEVICE, null);

        List<String> lines = new ArrayList<>();
        for (SimilarityChecker.Result r : related) {
            if (r.level != SimilarityChecker.Level.UNRELATED) lines.add(r.project.getTitle() + " — " + r.reason());
        }
        addCard("RELATED PROJECTS", lines.isEmpty() ? "No related archived project" : lines.size() + " related",
                bullets(lines), InsightSource.ON_DEVICE, null);
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }
}
