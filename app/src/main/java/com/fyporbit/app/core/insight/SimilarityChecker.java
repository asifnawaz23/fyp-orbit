package com.fyporbit.app.core.insight;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.ArchiveProject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Compares a proposal (or any idea text) with every archived project and explains each score
 * with the shared key terms. Thresholds were set on the fictional seed archive: an almost
 * copied project scores far above {@link #NEAR}, an unrelated one stays below {@link #RELATED}.
 * The result is evidence for the committee, never an automatic rejection.
 */
public final class SimilarityChecker {

    public static final double NEAR = 0.40;
    public static final double RELATED = 0.15;

    public enum Level {
        NEAR_MATCH("Near match"), RELATED("Related"), UNRELATED("Unrelated");

        public final String label;

        Level(String label) {
            this.label = label;
        }
    }

    /** One archived project compared with the text. */
    public static final class Result {
        public final ArchiveProject project;
        public final double score;
        public final List<String> sharedTerms;
        public final Level level;

        Result(ArchiveProject project, double score, List<String> sharedTerms) {
            this.project = project;
            this.score = score;
            this.sharedTerms = sharedTerms;
            this.level = levelOf(score);
        }

        public int percent() {
            return (int) Math.round(score * 100);
        }

        /** Why the score is what it is, in one line. */
        public String reason() {
            String shared = sharedTerms.isEmpty() ? "no shared key terms" : "shares " + String.join(", ", sharedTerms);
            return percent() + "% similar · " + shared + " · " + project.getYear()
                    + (project.getSupervisorName().isEmpty() ? "" : " · " + project.getSupervisorName());
        }
    }

    private final TfIdfIndex index;
    private final Map<String, ArchiveProject> byId = new HashMap<>();

    public SimilarityChecker(List<ArchiveProject> archive) {
        List<TfIdfIndex.Doc> docs = new ArrayList<>();
        for (ArchiveProject p : archive) {
            byId.put(p.getId(), p);
            docs.add(new TfIdfIndex.Doc(p.getId(), p.searchableText()));
        }
        index = new TfIdfIndex(docs);
    }

    public static Level levelOf(double score) {
        if (score >= NEAR) return Level.NEAR_MATCH;
        if (score >= RELATED) return Level.RELATED;
        return Level.UNRELATED;
    }

    /** Top {@code limit} archived projects for the text, most similar first. */
    public List<Result> check(String text, int limit, @Nullable String excludeId) {
        List<Result> out = new ArrayList<>();
        for (TfIdfIndex.Match m : index.rank(text, limit, excludeId == null ? "" : excludeId)) {
            out.add(new Result(byId.get(m.id), m.score, m.sharedTerms));
        }
        return out;
    }

    /** Highest score of the text against the archive (0 when the archive is empty). */
    public double maxScore(String text) {
        List<Result> top = check(text, 1, null);
        return top.isEmpty() ? 0 : top.get(0).score;
    }

    public List<String> keyTerms(String text, int limit) {
        return index.topTerms(text, limit);
    }
}
