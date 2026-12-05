package com.fyporbit.app.core.insight;

import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.SupervisorLoad;
import com.fyporbit.app.data.model.SupervisorOption;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ranks supervisors for one proposal. Score = 60% expertise fit + 25% past projects in the same
 * domain + 15% free capacity. Full or unavailable supervisors are still listed (with the reason)
 * but never recommended. The committee decides; this only orders the list.
 */
public final class SupervisorRecommender {

    static final double W_EXPERTISE = 0.60;
    static final double W_HISTORY = 0.25;
    static final double W_CAPACITY = 0.15;

    /** One ranked supervisor and the reasons behind the score. */
    public static final class Recommendation {
        public final SupervisorOption option;
        public final double score;
        public final boolean eligible;
        public final List<String> reasons;

        Recommendation(SupervisorOption option, double score, boolean eligible, List<String> reasons) {
            this.option = option;
            this.score = score;
            this.eligible = eligible;
            this.reasons = Collections.unmodifiableList(reasons);
        }

        public int percent() {
            return (int) Math.round(score * 100);
        }

        public String reason() {
            return String.join(" · ", reasons);
        }
    }

    /** A past supervisor of similar archived work (what a student may see; no live load data). */
    public static final class PastSupervisor {
        public final String name;
        public final List<String> projects;
        public final double bestScore;

        PastSupervisor(String name, List<String> projects, double bestScore) {
            this.name = name;
            this.projects = projects;
            this.bestScore = bestScore;
        }

        public String reason() {
            return "Guided " + String.join("; ", projects);
        }
    }

    private SupervisorRecommender() {
    }

    public static List<Recommendation> rank(String proposalText, String domain, List<SupervisorOption> options,
                                            List<ArchiveProject> archive) {
        Set<String> textTerms = TextAnalyzer.termSet(proposalText + " " + domain);
        List<Recommendation> out = new ArrayList<>();
        for (SupervisorOption o : options) {
            List<String> reasons = new ArrayList<>();
            double expertise = expertiseFit(o.getExpertise(), domain, textTerms, reasons);

            int past = 0;
            for (ArchiveProject p : archive) {
                boolean same = o.getUid().equals(p.getSupervisorUid()) || o.getName().equalsIgnoreCase(p.getSupervisorName());
                if (same && p.getDomain().equalsIgnoreCase(domain)) past++;
            }
            double history = Math.min(past, 3) / 3.0;
            if (past > 0) reasons.add("guided " + past + " past " + domain + " project" + (past == 1 ? "" : "s"));

            SupervisorLoad load = o.getLoad();
            double capacity = load.getCap() == 0 ? 0 : load.freeSlots() / (double) load.getCap();
            boolean eligible = o.canTakeGroup();
            if (!o.isAvailable()) reasons.add("marked unavailable");
            else if (!load.hasCapacity()) reasons.add("full (" + load.describe() + ")");
            else reasons.add(load.freeSlots() + " of " + load.getCap() + " slots free");

            double score = W_EXPERTISE * expertise + W_HISTORY * history + W_CAPACITY * capacity;
            out.add(new Recommendation(o, score, eligible, reasons));
        }
        out.sort((a, b) -> {
            if (a.eligible != b.eligible) return a.eligible ? -1 : 1;
            int c = Double.compare(b.score, a.score);
            return c != 0 ? c : a.option.getName().compareTo(b.option.getName());
        });
        return out;
    }

    private static double expertiseFit(List<String> expertise, String domain, Set<String> textTerms, List<String> reasons) {
        for (String e : expertise) {
            if (e.equalsIgnoreCase(domain)) {
                reasons.add("expertise: " + e);
                return 1.0;
            }
        }
        List<String> hit = new ArrayList<>();
        int termsTotal = 0;
        int termsHit = 0;
        for (String e : expertise) {
            Set<String> et = TextAnalyzer.termSet(e);
            termsTotal += et.size();
            boolean any = false;
            for (String t : et) {
                if (textTerms.contains(t)) {
                    termsHit++;
                    any = true;
                }
            }
            if (any) hit.add(e);
        }
        if (hit.isEmpty()) {
            reasons.add(expertise.isEmpty() ? "no expertise listed" : "expertise outside this topic");
            return 0;
        }
        reasons.add("related expertise: " + String.join(", ", hit));
        return 0.6 * termsHit / Math.max(1, termsTotal);
    }

    /** Groups similar archive results by supervisor name, best match first. */
    public static List<PastSupervisor> fromSimilarWork(List<SimilarityChecker.Result> similar) {
        Map<String, List<String>> projects = new LinkedHashMap<>();
        Map<String, Double> best = new LinkedHashMap<>();
        for (SimilarityChecker.Result r : similar) {
            String name = r.project.getSupervisorName();
            if (name.isEmpty() || r.level == SimilarityChecker.Level.UNRELATED) continue;
            projects.computeIfAbsent(name, k -> new ArrayList<>())
                    .add("\"" + r.project.getTitle() + "\" (" + r.project.getYear() + ", " + r.percent() + "%)");
            best.merge(name, r.score, Math::max);
        }
        List<PastSupervisor> out = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : projects.entrySet()) {
            out.add(new PastSupervisor(e.getKey(), e.getValue(), best.get(e.getKey())));
        }
        out.sort((a, b) -> Double.compare(b.bestScore, a.bestScore));
        return out;
    }
}
