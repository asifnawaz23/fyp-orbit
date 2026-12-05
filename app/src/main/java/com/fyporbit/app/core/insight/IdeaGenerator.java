package com.fyporbit.app.core.insight;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Project ideas from a small local catalogue of fictional problem statements, ranked by how well
 * they fit the student's skills and checked against the archive so a near copy of a past project
 * is never suggested. Labelled as a template, not as AI output.
 */
public final class IdeaGenerator {

    /** One catalogue entry. */
    static final class Template {
        final String domain;
        final String title;
        final String problem;
        final List<String> stack;

        Template(String domain, String title, String problem, String... stack) {
            this.domain = domain;
            this.title = title;
            this.problem = problem;
            this.stack = Arrays.asList(stack);
        }
    }

    /** A suggested idea with its evidence. */
    public static final class Idea {
        public final String title;
        public final String domain;
        public final String problem;
        public final List<String> stack;
        public final List<String> matchedSkills;
        public final int closestArchivePercent;

        Idea(Template t, List<String> matchedSkills, int closestArchivePercent) {
            this.title = t.title;
            this.domain = t.domain;
            this.problem = t.problem;
            this.stack = Collections.unmodifiableList(t.stack);
            this.matchedSkills = Collections.unmodifiableList(matchedSkills);
            this.closestArchivePercent = closestArchivePercent;
        }

        public String reason() {
            String fit = matchedSkills.isEmpty() ? "new skills to learn" : "you know " + String.join(", ", matchedSkills);
            return fit + " · closest archived project " + closestArchivePercent + "% similar";
        }
    }

    static final List<Template> CATALOGUE = Collections.unmodifiableList(Arrays.asList(
            new Template("Mobile Applications", "Campus lost & found with photo matching",
                    "Students lose cards and devices on campus and there is no shared place to report or find them.",
                    "Java", "Android", "Firebase"),
            new Template("Mobile Applications", "Offline-first field survey collector",
                    "Volunteers collect surveys where the internet is weak and lose answers before upload.",
                    "Kotlin", "Android", "SQLite"),
            new Template("Artificial Intelligence", "Course feedback sentiment analyser",
                    "Departments receive hundreds of free-text feedback forms and cannot read them all.",
                    "Python", "scikit-learn", "Flask"),
            new Template("Computer Vision", "Crop leaf disease detector",
                    "Small farmers notice leaf diseases too late to save the harvest.",
                    "Python", "TensorFlow Lite", "Android"),
            new Template("Web Development", "Alumni mentorship portal",
                    "Final-year students struggle to find alumni mentors working in their field.",
                    "JavaScript", "React", "Node.js"),
            new Template("Internet of Things", "Hostel water tank level monitor",
                    "Hostels run out of water because tank levels are checked by hand.",
                    "C++", "Arduino", "MQTT"),
            new Template("Cyber Security", "Phishing link checker for campus email",
                    "Students click phishing links that imitate university notices.",
                    "Python", "Flask", "Chrome extension"),
            new Template("Data Science", "Course dropout early-warning dashboard",
                    "Advisors notice struggling students only after they fail.",
                    "Python", "pandas", "Power BI"),
            new Template("Education Technology", "Peer quiz battles for exam revision",
                    "Students revise alone and lose motivation before exams.",
                    "Java", "Android", "Firebase"),
            new Template("Networking & Cloud", "Computer lab network health monitor",
                    "Lab staff discover network faults only when a class cannot start.",
                    "Python", "SNMP", "Grafana"),
            new Template("Blockchain", "Tamper-proof degree verification",
                    "Employers cannot quickly confirm that a degree certificate is genuine.",
                    "Solidity", "Ethereum", "React"),
            new Template("Game Development", "Road-sign learning game for new drivers",
                    "New drivers learn road signs from booklets and forget them quickly.",
                    "C#", "Unity")));

    private IdeaGenerator() {
    }

    /**
     * @param preferredDomain null or "Any" for all domains
     * @param checker         archive similarity; ideas scoring a near match are dropped
     */
    public static List<Idea> generate(List<String> skills, @Nullable String preferredDomain,
                                      SimilarityChecker checker, int limit) {
        boolean anyDomain = preferredDomain == null || preferredDomain.isEmpty() || preferredDomain.equalsIgnoreCase("Any");
        List<Idea> out = new ArrayList<>();
        for (Template t : CATALOGUE) {
            if (!anyDomain && !t.domain.equalsIgnoreCase(preferredDomain)) continue;
            double closest = checker.maxScore(t.title + ". " + t.problem + " " + String.join(" ", t.stack));
            if (SimilarityChecker.levelOf(closest) == SimilarityChecker.Level.NEAR_MATCH) continue;
            List<String> matched = new ArrayList<>();
            for (String s : skills) {
                String k = s.trim().toLowerCase(Locale.ROOT);
                if (k.isEmpty()) continue;
                if (TechCatalog.contains(t.stack, s) || t.domain.toLowerCase(Locale.ROOT).contains(k)) matched.add(s.trim());
            }
            out.add(new Idea(t, matched, (int) Math.round(closest * 100)));
        }
        // best skill fit first; catalogue order breaks ties, so the list is stable between runs
        List<Idea> sorted = new ArrayList<>(out);
        sorted.sort((a, b) -> Integer.compare(b.matchedSkills.size(), a.matchedSkills.size()));
        return sorted.size() > limit ? new ArrayList<>(sorted.subList(0, limit)) : sorted;
    }
}
