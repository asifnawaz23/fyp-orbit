package com.fyporbit.app.core.insight;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Extractive summary: keeps the original sentences that carry the most frequent key terms,
 * in their original order. Nothing is invented, so the summary can always be traced back to
 * the student's own words.
 */
public final class ExtractiveSummarizer {

    public static final int MAX_CHARS = 400;

    /** A summary and how it was made. */
    public static final class Summary {
        public final String text;
        public final int usedSentences;
        public final int totalSentences;

        Summary(String text, int usedSentences, int totalSentences) {
            this.text = text;
            this.usedSentences = usedSentences;
            this.totalSentences = totalSentences;
        }

        public String reason() {
            return usedSentences >= totalSentences
                    ? "Text is already short: shown as written"
                    : usedSentences + " of " + totalSentences + " sentences with the most frequent key terms";
        }
    }

    private ExtractiveSummarizer() {
    }

    public static Summary summarize(String text, int maxSentences) {
        List<String> sentences = TextAnalyzer.sentences(text);
        if (sentences.size() <= maxSentences) {
            return new Summary(clip(String.join(" ", sentences)), sentences.size(), sentences.size());
        }
        Map<String, Integer> freq = new HashMap<>();
        for (String t : TextAnalyzer.terms(text)) freq.merge(t, 1, Integer::sum);

        double[] score = new double[sentences.size()];
        for (int i = 0; i < sentences.size(); i++) {
            List<String> terms = TextAnalyzer.terms(sentences.get(i));
            double s = 0;
            for (String t : terms) s += freq.get(t);
            score[i] = terms.isEmpty() ? 0 : s / Math.sqrt(terms.size());
            if (i == 0) score[i] *= 1.15;   // the opening sentence usually states the problem
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < sentences.size(); i++) order.add(i);
        order.sort((a, b) -> {
            int c = Double.compare(score[b], score[a]);
            return c != 0 ? c : Integer.compare(a, b);
        });
        List<Integer> chosen = new ArrayList<>(order.subList(0, maxSentences));
        chosen.sort(Integer::compare);
        StringBuilder sb = new StringBuilder();
        for (int i : chosen) sb.append(sb.length() == 0 ? "" : " ").append(sentences.get(i));
        return new Summary(clip(sb.toString()), maxSentences, sentences.size());
    }

    private static String clip(String s) {
        return s.length() <= MAX_CHARS ? s : s.substring(0, MAX_CHARS - 1).trim() + "…";
    }
}
