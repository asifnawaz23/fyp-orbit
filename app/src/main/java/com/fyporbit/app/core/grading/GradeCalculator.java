package com.fyporbit.app.core.grading;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns raw marks into a final result.
 * <ul>
 *   <li>Panel rubric: each criterion = average of the panel members who scored it (one decimal).</li>
 *   <li>Supervisor milestones: each graded milestone out of 10 (P3 milestones carry the score).</li>
 *   <li>Total = rubric + milestones; equal-point marks simply add up: 8/10 + 9/10 = 17/20.</li>
 * </ul>
 * Pure Java, so every number on the results screen and in the PDF is unit tested.
 */
public final class GradeCalculator {

    public static final int MILESTONE_MAX = 10;

    /** Points out of a maximum, printed like "17/20" or "17.5/20". */
    public static final class Score {
        public final double points;
        public final int max;

        public Score(double points, int max) {
            this.points = points;
            this.max = max;
        }

        public Score plus(Score other) {
            return new Score(points + other.points, max + other.max);
        }

        public double percent() {
            return max == 0 ? 0 : points * 100.0 / max;
        }

        public String format() {
            return number(points) + "/" + max;
        }

        @Override
        public String toString() {
            return format();
        }
    }

    /** One milestone mark (null = not graded yet). */
    public static final class MilestoneMark {
        public final String title;
        public final Integer score;

        public MilestoneMark(String title, Integer score) {
            this.title = title;
            this.score = score;
        }
    }

    /** Everything the results screen, the coordinator list and the PDF need. */
    public static final class Breakdown {
        public final Map<Criterion, Double> criterionAverage;
        public final int panelSize;
        public final int panelFinished;
        public final Score rubric;
        public final Score milestones;
        public final int milestonesGraded;
        public final int milestonesTotal;
        public final Score total;
        public final String letter;

        Breakdown(Map<Criterion, Double> criterionAverage, int panelSize, int panelFinished, Score rubric,
                  Score milestones, int milestonesGraded, int milestonesTotal) {
            this.criterionAverage = Collections.unmodifiableMap(criterionAverage);
            this.panelSize = panelSize;
            this.panelFinished = panelFinished;
            this.rubric = rubric;
            this.milestones = milestones;
            this.milestonesGraded = milestonesGraded;
            this.milestonesTotal = milestonesTotal;
            this.total = rubric.plus(milestones);
            this.letter = letter(total.percent());
        }

        /** Ready to publish: every panel member scored everything and every milestone is graded. */
        public boolean isComplete() {
            return panelSize > 0 && panelFinished == panelSize && milestonesGraded == milestonesTotal;
        }

        public String status() {
            List<String> missing = new ArrayList<>();
            if (panelFinished < panelSize) missing.add("panel " + panelFinished + "/" + panelSize);
            if (milestonesGraded < milestonesTotal) missing.add("milestones " + milestonesGraded + "/" + milestonesTotal);
            return missing.isEmpty() ? "Ready to publish" : "Waiting for " + String.join(", ", missing);
        }
    }

    private GradeCalculator() {
    }

    /**
     * @param panelScores panel member uid → (criterion key → points); members who did not save yet are absent
     * @param panelUids   everyone on the panel (to know who is still missing)
     */
    public static Breakdown compute(Map<String, Map<String, Integer>> panelScores, List<String> panelUids,
                                    List<MilestoneMark> marks) {
        Map<Criterion, Double> avg = new EnumMap<>(Criterion.class);
        double rubricPoints = 0;
        for (Criterion c : Criterion.values()) {
            int sum = 0;
            int n = 0;
            for (String uid : panelUids) {
                Map<String, Integer> mine = panelScores.get(uid);
                Integer v = mine == null ? null : mine.get(c.key);
                if (v != null) {
                    sum += clamp(v, c.max);
                    n++;
                }
            }
            if (n > 0) {
                double a = round1((double) sum / n);
                avg.put(c, a);
                rubricPoints += a;
            }
        }
        int finished = 0;
        for (String uid : panelUids) {
            Map<String, Integer> mine = panelScores.get(uid);
            boolean all = mine != null;
            if (all) for (Criterion c : Criterion.values()) if (mine.get(c.key) == null) all = false;
            if (all) finished++;
        }
        double milestonePoints = 0;
        int graded = 0;
        for (MilestoneMark m : marks) {
            if (m.score != null) {
                milestonePoints += clamp(m.score, MILESTONE_MAX);
                graded++;
            }
        }
        return new Breakdown(avg, panelUids.size(), finished, new Score(round1(rubricPoints), Criterion.rubricMax()),
                new Score(milestonePoints, MILESTONE_MAX * marks.size()), graded, marks.size());
    }

    /** Adds equal-point (or any) scores: sum([8/10, 9/10]) = 17/20. */
    public static Score sum(List<Score> scores) {
        Score s = new Score(0, 0);
        for (Score x : scores) s = s.plus(x);
        return s;
    }

    /** Departmental letter scale (documented in the P6 handoff; change here to change it everywhere). */
    public static String letter(double percent) {
        if (percent >= 85) return "A";
        if (percent >= 80) return "A-";
        if (percent >= 75) return "B+";
        if (percent >= 70) return "B";
        if (percent >= 65) return "B-";
        if (percent >= 61) return "C+";
        if (percent >= 58) return "C";
        if (percent >= 55) return "C-";
        if (percent >= 50) return "D";
        return "F";
    }

    /** Letter bucket for the grade-distribution chart: A, B, C, D or F. */
    public static String band(String letter) {
        return letter.isEmpty() ? "F" : letter.substring(0, 1);
    }

    static int clamp(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }

    static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }

    /** Criterion label → "8.5/10" lines in rubric order (for screens and the PDF). */
    public static Map<String, String> rubricLines(Breakdown b) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Criterion c : Criterion.values()) {
            Double a = b.criterionAverage.get(c);
            out.put(c.label, a == null ? "—" : number(a) + "/" + c.max);
        }
        return out;
    }
}
