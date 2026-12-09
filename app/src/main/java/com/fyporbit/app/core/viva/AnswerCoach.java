package com.fyporbit.app.core.viva;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.insight.TextAnalyzer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Coaches one typed or spoken viva answer: did it cover the key points, was it deep enough, did it
 * give reasons, and did it SOUND confident (no "shayad", "I think", "umm")? Every point it gives can
 * be traced to a rule below. On-device, not an AI model.
 */
public final class AnswerCoach {

    static final int W_COVERAGE = 55;
    static final int W_DEPTH = 20;
    static final int W_REASON = 10;
    static final int W_CONFIDENCE = 15;

    static final List<String> HEDGES = Arrays.asList("i think", "maybe", "shayad", "pata nahi", "not sure",
            "i guess", "kinda", "probably", "i don't know", "idk", "mujhe nahi pata", "lagta hai", "perhaps");
    static final Set<String> FILLERS = new HashSet<>(Arrays.asList("umm", "um", "uh", "uhh", "hmm", "er", "like",
            "matlab", "basically", "actually", "yani", "wo", "toh"));

    private static final Pattern WORD = Pattern.compile("[a-z0-9+#']+");

    public static final class Feedback {
        public final int score;
        public final int stars;
        public final String level;
        public final List<String> covered;
        public final List<KeyPoint> missed;
        public final List<String> strengths;
        public final List<String> tips;
        public final int words;
        public final int wordsPerMinute;
        public final int confidence;
        @Nullable public final VivaQuestion followUp;

        Feedback(int score, List<String> covered, List<KeyPoint> missed, List<String> strengths, List<String> tips,
                 int words, int wpm, int confidence, @Nullable VivaQuestion followUp) {
            this.score = score;
            this.stars = Math.max(1, Math.min(5, (score + 19) / 20));
            this.level = score >= 80 ? "Panel-ready 🔥" : score >= 60 ? "Good · polish it 👍"
                    : score >= 40 ? "Getting there 💪" : "Practice again 🔁";
            this.covered = Collections.unmodifiableList(covered);
            this.missed = Collections.unmodifiableList(missed);
            this.strengths = Collections.unmodifiableList(strengths);
            this.tips = Collections.unmodifiableList(tips);
            this.words = words;
            this.wordsPerMinute = wpm;
            this.confidence = confidence;
            this.followUp = followUp;
        }
    }

    private AnswerCoach() {
    }

    /**
     * @param spokenSeconds how long the student spoke (0 for a typed answer); used only for the pace tip
     */
    public static Feedback evaluate(VivaQuestion q, @Nullable String answer, int spokenSeconds) {
        String text = answer == null ? "" : answer.trim();
        String low = " " + text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ") + " ";
        List<String> raw = rawWords(text);
        Set<String> words = wordsOf(raw);
        int n = raw.size();

        List<String> covered = new ArrayList<>();
        List<KeyPoint> missed = new ArrayList<>();
        for (KeyPoint k : q.keyPoints) {
            if (k.isIn(words)) covered.add(k.label);
            else missed.add(k);
        }
        double coverage = q.keyPoints.isEmpty() ? 1 : (double) covered.size() / q.keyPoints.size();

        double depth = n == 0 ? 0 : n < 12 ? 0.2 : n < 30 ? 0.6 : n <= 150 ? 1.0 : 0.8;
        boolean reasoned = containsAny(words, VivaQuestionBank.REASON);

        int hedges = 0;
        List<String> hedgeWords = new ArrayList<>();
        for (String h : HEDGES) {
            int c = count(low, " " + h + " ");
            if (c > 0) {
                hedges += c;
                hedgeWords.add("\"" + h + "\"");
            }
        }
        int fillers = 0;
        Set<String> fillerWords = new java.util.TreeSet<>();
        for (String w : raw) {
            if (FILLERS.contains(w)) {
                fillers++;
                fillerWords.add(w);
            }
        }
        double fillerRate = n == 0 ? 0 : fillers * 100.0 / n;
        double conf = n == 0 ? 0 : Math.max(0, 1 - Math.min(1, hedges * 0.25 + Math.max(0, fillerRate - 3) * 0.06));
        int confidence = (int) Math.round(conf * 100);

        int score = (int) Math.round(coverage * W_COVERAGE + depth * W_DEPTH + (reasoned ? W_REASON : 0)
                + conf * W_CONFIDENCE);
        if (n == 0) score = 0;

        int wpm = spokenSeconds > 0 ? (int) Math.round(n * 60.0 / spokenSeconds) : 0;

        List<String> strengths = new ArrayList<>();
        List<String> tips = new ArrayList<>();
        if (n == 0) {
            tips.add("Say or type something: even 2 lines is a start.");
            return new Feedback(0, covered, missed, strengths, tips, 0, 0, 0, null);
        }
        if (!covered.isEmpty()) strengths.add("Covered: " + String.join(", ", covered));
        if (depth >= 1.0) strengths.add("Good length");
        if (reasoned) strengths.add("You gave reasons");
        if (hedges == 0 && fillers <= 1 && n >= 12) strengths.add("Sounded confident");

        if (!missed.isEmpty()) tips.add("Mention: " + labels(missed));
        if (n < 12) tips.add("Too short. Aim for 3–4 sentences.");
        else if (n < 30) tips.add("Add one example to go deeper.");
        else if (n > 150) tips.add("Too long. Keep it under a minute.");
        if (!reasoned) tips.add("Add a reason: \"…because …\"");
        if (hedges > 0) tips.add("Drop " + String.join(", ", hedgeWords) + ". Say it like you mean it.");
        if (fillerRate > 3) tips.add("Fillers: " + fillers + " (" + String.join(", ", fillerWords) + "). Pause instead.");
        if (wpm > 0 && wpm < 90) tips.add("A bit slow (" + wpm + " words/min). Aim for 110–150.");
        if (wpm > 170) tips.add("Too fast (" + wpm + " words/min). Slow down.");
        if (wpm >= 90 && wpm <= 170) strengths.add("Good pace (" + wpm + " words/min)");

        VivaQuestion followUp = missed.isEmpty() || q.category == VivaQuestion.Category.FOLLOW_UP
                ? null : q.followUp(missed.get(0));
        return new Feedback(Math.max(0, Math.min(100, score)), covered, missed, strengths, tips, n, wpm, confidence,
                followUp);
    }

    static List<String> rawWords(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = WORD.matcher(text.toLowerCase(Locale.ROOT));
        while (m.find()) out.add(m.group());
        return out;
    }

    /** Raw words plus their stems, so both "my" and "tested"→"test" can match key points. */
    static Set<String> wordsOf(List<String> raw) {
        Set<String> out = new HashSet<>(raw);
        for (String w : raw) out.addAll(TextAnalyzer.terms(w));
        return out;
    }

    private static boolean containsAny(Set<String> words, String[] options) {
        for (String o : options) if (words.contains(o)) return true;
        return false;
    }

    private static int count(String hay, String needle) {
        int c = 0;
        for (int i = hay.indexOf(needle); i >= 0; i = hay.indexOf(needle, i + 1)) c++;
        return c;
    }

    private static String labels(List<KeyPoint> ks) {
        List<String> l = new ArrayList<>();
        for (KeyPoint k : ks) l.add(k.label);
        return String.join(", ", l);
    }
}
