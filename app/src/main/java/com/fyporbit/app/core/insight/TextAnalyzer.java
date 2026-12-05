package com.fyporbit.app.core.insight;

import androidx.annotation.Nullable;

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
 * Turns free text into comparable terms: lower case, stop words removed, simple suffix stemming
 * ("students" → "student", "tracking" → "track"). Pure Java and deterministic, so every result
 * the app shows can be reproduced in a unit test. Stateless: safe to share between threads.
 */
public final class TextAnalyzer {

    private static final Pattern WORD = Pattern.compile("[a-z0-9+#]+");
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+");

    /** Short words that still carry meaning in this domain. */
    private static final Set<String> SHORT_KEEP = new HashSet<>(Arrays.asList(
            "ai", "ml", "ar", "vr", "iot", "ui", "ux", "qr", "gps", "api", "nlp", "c#", "c++", "sql", "r"));

    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "the", "and", "for", "with", "that", "this", "from", "into", "are", "was", "were", "will", "can",
            "has", "have", "had", "not", "but", "you", "your", "our", "their", "they", "them", "its", "also",
            "use", "using", "used", "based", "which", "who", "what", "when", "where", "how", "all", "any",
            "each", "more", "most", "other", "such", "than", "then", "there", "these", "those", "through",
            "about", "over", "under", "between", "within", "without", "via", "per", "may", "should", "would",
            "could", "make", "made", "many", "much", "one", "two", "new", "help", "helps", "system", "app",
            "application", "project", "students", "student", "university", "provide", "provides", "allow",
            "allows", "user", "users", "easy", "easily", "able", "both", "while", "because", "very", "get"));

    private TextAnalyzer() {
    }

    /** Meaningful, stemmed terms in reading order (duplicates kept, so frequency counts work). */
    public static List<String> terms(@Nullable String text) {
        if (text == null || text.isEmpty()) return Collections.emptyList();
        List<String> out = new ArrayList<>();
        Matcher m = WORD.matcher(text.toLowerCase(Locale.ROOT));
        while (m.find()) {
            String w = m.group();
            if (STOP.contains(w)) continue;
            if (w.length() < 3 && !SHORT_KEEP.contains(w)) continue;
            if (w.chars().allMatch(Character::isDigit)) continue;
            String s = stem(w);
            if (!STOP.contains(s)) out.add(s);
        }
        return out;
    }

    /** Distinct terms. */
    public static Set<String> termSet(@Nullable String text) {
        return new HashSet<>(terms(text));
    }

    /** Very small suffix stemmer: enough to match plural / -ing / -ed forms of the same word. */
    static String stem(String w) {
        if (w.length() > 4 && w.endsWith("ies")) return w.substring(0, w.length() - 3) + "y";
        if (w.length() > 4 && (w.endsWith("sses") || w.endsWith("uses") || w.endsWith("xes")
                || w.endsWith("ches") || w.endsWith("shes"))) {
            return w.substring(0, w.length() - 2);                  // buses → bus, classes → class
        }
        if (w.length() > 5 && w.endsWith("ing")) return w.substring(0, w.length() - 3);
        if (w.length() > 4 && w.endsWith("ed") && !w.endsWith("eed")) return w.substring(0, w.length() - 2);
        if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is")) {
            return w.substring(0, w.length() - 1);
        }
        return w;
    }

    /** Splits text into sentences on . ! ? followed by space. */
    public static List<String> sentences(@Nullable String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String s : SENTENCE_END.split(text.trim().replaceAll("\\s+", " "))) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }
}
