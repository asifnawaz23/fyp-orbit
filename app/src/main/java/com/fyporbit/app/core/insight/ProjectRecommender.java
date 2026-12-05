package com.fyporbit.app.core.insight;

import com.fyporbit.app.data.model.ArchiveProject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Suggests archived projects a student can learn from, using the skills on their profile. */
public final class ProjectRecommender {

    /** One suggested project and the skills that matched. */
    public static final class Suggestion {
        public final ArchiveProject project;
        public final List<String> matchedSkills;
        public final double score;

        Suggestion(ArchiveProject project, List<String> matchedSkills, double score) {
            this.project = project;
            this.matchedSkills = Collections.unmodifiableList(matchedSkills);
            this.score = score;
        }

        public String reason() {
            return "Uses your skills: " + String.join(", ", matchedSkills) + " · " + project.getYear()
                    + " · " + project.getDomain();
        }
    }

    private ProjectRecommender() {
    }

    /**
     * A skill matches when it is in the project's stack, or its words appear in the project text
     * ("ML" matches a project that mentions ML). Score = matched skills / all skills.
     */
    public static List<Suggestion> forSkills(List<String> skills, List<ArchiveProject> archive, int limit) {
        List<Suggestion> out = new ArrayList<>();
        if (skills.isEmpty()) return out;
        for (ArchiveProject p : archive) {
            Set<String> text = TextAnalyzer.termSet(p.searchableText());
            List<String> matched = new ArrayList<>();
            for (String skill : skills) {
                if (skill.trim().isEmpty()) continue;
                if (TechCatalog.contains(p.stack(), skill)) {
                    matched.add(skill.trim());
                    continue;
                }
                List<String> st = TextAnalyzer.terms(skill);
                if (!st.isEmpty() && text.containsAll(st)) matched.add(skill.trim());
            }
            if (!matched.isEmpty()) out.add(new Suggestion(p, matched, matched.size() / (double) skills.size()));
        }
        out.sort((a, b) -> {
            int c = Double.compare(b.score, a.score);
            if (c != 0) return c;
            c = Integer.compare(b.project.getYear(), a.project.getYear());
            return c != 0 ? c : a.project.getTitle().compareTo(b.project.getTitle());
        });
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }
}
