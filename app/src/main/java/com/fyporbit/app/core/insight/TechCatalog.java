package com.fyporbit.app.core.insight;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Splits a technology list into programming languages and other tools, for the archive filters. */
public final class TechCatalog {

    private static final Set<String> LANGUAGES = new HashSet<>(Arrays.asList(
            "java", "kotlin", "python", "javascript", "typescript", "dart", "c#", "c++", "c", "php", "swift",
            "go", "solidity", "r", "sql", "ruby", "rust", "matlab"));

    private TechCatalog() {
    }

    public static boolean isLanguage(String tech) {
        return tech != null && LANGUAGES.contains(tech.trim().toLowerCase(Locale.ROOT));
    }

    public static List<String> languagesOf(List<String> technologies) {
        List<String> out = new ArrayList<>();
        for (String t : technologies) if (isLanguage(t)) out.add(t.trim());
        return out;
    }

    public static List<String> toolsOf(List<String> technologies) {
        List<String> out = new ArrayList<>();
        for (String t : technologies) if (!isLanguage(t)) out.add(t.trim());
        return out;
    }

    /** Case-insensitive check that a skill appears in a stack. */
    static boolean contains(List<String> stack, String skill) {
        for (String s : stack) if (s.equalsIgnoreCase(skill.trim())) return true;
        return false;
    }
}
