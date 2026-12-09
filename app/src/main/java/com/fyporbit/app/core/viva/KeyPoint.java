package com.fyporbit.app.core.viva;

import com.fyporbit.app.core.insight.TextAnalyzer;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * One thing a good answer should mention, e.g. "Firebase" or "a reason". It matches when the answer
 * contains any of its words (stemmed, so "tested" matches "test"; a shared 5-letter prefix also counts).
 */
public final class KeyPoint {

    public final String label;
    private final Set<String> words;

    public KeyPoint(String label, String... words) {
        this.label = label;
        Set<String> w = new HashSet<>();
        for (String x : words) {
            String low = x.toLowerCase(Locale.ROOT).trim();
            if (low.isEmpty()) continue;
            w.add(low);
            for (String t : TextAnalyzer.terms(low)) w.add(t);
        }
        this.words = Collections.unmodifiableSet(w);
    }

    /** A key point named after a project term: matches that term. */
    public static KeyPoint term(String term) {
        return new KeyPoint(term, term);
    }

    public Set<String> words() {
        return words;
    }

    /** answerWords: raw lower-case words plus their stems (see AnswerCoach.wordsOf). */
    public boolean isIn(Set<String> answerWords) {
        for (String w : words) {
            if (answerWords.contains(w)) return true;
            if (w.contains(" ")) continue;
            if (w.length() >= 5) {
                String prefix = w.substring(0, 5);
                for (String a : answerWords) if (a.length() >= 5 && a.startsWith(prefix)) return true;
            }
        }
        return false;
    }

    static Set<String> set(String... xs) {
        return new HashSet<>(Arrays.asList(xs));
    }
}
