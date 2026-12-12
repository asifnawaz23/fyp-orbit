package com.fyporbit.app.ui.insight;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.insight.DomainClassifier;
import com.fyporbit.app.core.insight.IdeaGenerator;
import com.fyporbit.app.core.insight.InsightSource;
import com.fyporbit.app.core.insight.ProjectRecommender;
import com.fyporbit.app.core.insight.SimilarityChecker;
import com.fyporbit.app.core.insight.SupervisorRecommender;
import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.Student;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.FormIdeasBinding;
import com.fyporbit.app.ui.common.Texts;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Student Idea Lab: checks the student's own idea against the archive, recommends past projects for
 * their skills, names supervisors who guided similar work and suggests catalogue ideas that are not
 * copies of archived projects. Works offline from the archive cache; nothing is sent anywhere.
 */
public class IdeasActivity extends InsightScreenActivity {

    private static final int MIN_IDEA_CHARS = 20;

    private FormIdeasBinding form;
    private Subscription sub = Subscription.NONE;
    private List<ArchiveProject> archive = Collections.emptyList();
    @Nullable private String archiveError;
    private boolean archiveLoaded;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.STUDENT));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.ideas_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.ideas_intro);
    }

    @Override
    protected void startLoading() {
        form = FormIdeasBinding.inflate(LayoutInflater.from(this));
        setTop(form.getRoot());
        // Ideas & Archive share one dashboard tile: the archive is one tap away
        android.view.ViewGroup formBody = (android.view.ViewGroup) ((android.view.ViewGroup) form.getRoot()).getChildAt(0);
        androidx.appcompat.widget.AppCompatButton archiveButton = (androidx.appcompat.widget.AppCompatButton)
                LayoutInflater.from(this).inflate(R.layout.header_action_button, formBody, false);
        archiveButton.setText(R.string.action_browse_archive);
        archiveButton.setOnClickListener(v -> startActivity(new android.content.Intent(this, ArchiveActivity.class)));
        formBody.addView(archiveButton, 0);
        User me = currentUser();
        if (me instanceof Student) form.skillsInput.setText(String.join(", ", ((Student) me).getSkills()));
        List<String> domains = new ArrayList<>();
        domains.add("Any");
        for (String d : ProposalDraft.DOMAINS) if (!d.equals(DomainClassifier.OTHER)) domains.add(d);
        form.domainInput.setSimpleItems(domains.toArray(new String[0]));
        form.domainInput.setText(domains.get(0), false);
        form.suggestButton.setEnabled(false);
        form.suggestButton.setOnClickListener(v -> suggest());
        sub = ServiceLocator.get(this).archiveRepository().observeArchive(new Callback<List<ArchiveProject>>() {
            @Override
            public void onSuccess(List<ArchiveProject> list) {
                archive = list;
                archiveError = null;
                ready();
            }

            @Override
            public void onError(AppError error) {
                archive = Collections.emptyList();
                archiveError = error.getMessage();
                ready();
            }
        });
    }

    private void ready() {
        boolean first = !archiveLoaded;
        archiveLoaded = true;
        form.suggestButton.setEnabled(true);
        if (first) suggest();                       // show suggestions for the profile skills right away
    }

    private void suggest() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(form.getRoot().getWindowToken(), 0);
        final List<String> skills = ProposalDraft.parseTechnologies(Texts.of(form.skillsInput.getText()));
        final String domain = Texts.of(form.domainInput.getText());
        final String idea = Texts.of(form.ideaInput.getText());
        final List<ArchiveProject> arc = archive;
        compute(() -> {
            SimilarityChecker checker = new SimilarityChecker(arc);
            Result r = new Result();
            if (idea.length() >= MIN_IDEA_CHARS) {
                r.ideaDomain = DomainClassifier.classify(idea);
                r.similar = checker.check(idea, 3, null);
                r.pastSupervisors = SupervisorRecommender.fromSimilarWork(r.similar);
            }
            r.projects = ProjectRecommender.forSkills(skills, arc, 4);
            r.ideas = IdeaGenerator.generate(skills, domain, checker, 4);
            return r;
        }, r -> render(r, skills, idea));
    }

    /** Worker-thread result; written once on the worker, then only read on the UI thread. */
    private static final class Result {
        @Nullable DomainClassifier.Classification ideaDomain;
        List<SimilarityChecker.Result> similar = Collections.emptyList();
        List<SupervisorRecommender.PastSupervisor> pastSupervisors = Collections.emptyList();
        List<ProjectRecommender.Suggestion> projects = Collections.emptyList();
        List<IdeaGenerator.Idea> ideas = Collections.emptyList();
    }

    private void render(Result r, List<String> skills, String idea) {
        clearCards();
        if (archiveError != null) {
            addCard("ARCHIVE", "Past projects unavailable", archiveError
                    + "\nIdeas below are unchecked.", null, null);
        }
        if (r.ideaDomain != null) {
            List<String> lines = new ArrayList<>();
            for (SimilarityChecker.Result s : r.similar) lines.add(s.level.label + ": " + s.project.getTitle() + " — " + s.reason());
            SimilarityChecker.Result top = r.similar.isEmpty() ? null : r.similar.get(0);
            String head = top == null || top.level == SimilarityChecker.Level.UNRELATED
                    ? "Looks new: no close archived project"
                    : top.level == SimilarityChecker.Level.NEAR_MATCH
                    ? "Very close to \"" + top.project.getTitle() + "\" (" + top.project.getYear() + "). Add something new."
                    : "Related to \"" + top.project.getTitle() + "\"";
            addCard("YOUR IDEA · " + r.ideaDomain.domain.toUpperCase(java.util.Locale.ROOT), head,
                    "Domain evidence: " + r.ideaDomain.reason() + (lines.isEmpty() ? "" : "\n\n" + bullets(lines)),
                    InsightSource.ON_DEVICE, null);
            if (!r.pastSupervisors.isEmpty()) {
                List<String> sl = new ArrayList<>();
                for (SupervisorRecommender.PastSupervisor p : r.pastSupervisors) sl.add(p.name + " — " + p.reason());
                addCard("SUPERVISORS WHO GUIDED SIMILAR WORK", r.pastSupervisors.get(0).name, bullets(sl),
                        InsightSource.ON_DEVICE, null);
            }
        } else if (!idea.isEmpty()) {
            addCard("YOUR IDEA", "Write a little more", "Write at least " + MIN_IDEA_CHARS + " characters.", null, null);
        }

        List<String> pl = new ArrayList<>();
        for (ProjectRecommender.Suggestion s : r.projects) pl.add(s.project.getTitle() + " — " + s.reason());
        addCard("LEARN FROM PAST PROJECTS", skills.isEmpty() ? "Add your skills to get matches"
                        : pl.isEmpty() ? "No archived project uses " + String.join(", ", skills) : pl.size() + " projects use your skills",
                bullets(pl), InsightSource.ON_DEVICE, null);

        for (IdeaGenerator.Idea i : r.ideas) {
            addCard("IDEA · " + i.domain.toUpperCase(java.util.Locale.ROOT), i.title,
                    i.problem + "\nSuggested stack: " + String.join(", ", i.stack),
                    InsightSource.TEMPLATE, i.reason());
        }
        if (r.ideas.isEmpty()) {
            addCard("IDEAS", "No catalogue idea for this domain", "Choose \"Any\" to see all domains.", null, null);
        }
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }
}
