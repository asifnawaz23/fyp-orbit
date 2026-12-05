package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Fields a student fills in before submitting a revision. Validated by ProposalValidator. */
public final class ProposalDraft {

    /** Department taxonomy used for the domain dropdown (and later for AI classification in P5). */
    public static final List<String> DOMAINS = Collections.unmodifiableList(Arrays.asList(
            "Artificial Intelligence", "Data Science", "Web Development", "Mobile Applications",
            "Cyber Security", "Internet of Things", "Networking & Cloud", "Game Development",
            "Blockchain", "Computer Vision", "Education Technology", "Other"));

    private final String title;
    private final String domain;
    private final String description;
    private final String objectives;
    private final List<String> technologies;

    public ProposalDraft(@Nullable String title, @Nullable String domain, @Nullable String description,
                         @Nullable String objectives, @Nullable List<String> technologies) {
        this.title = clean(title);
        this.domain = clean(domain);
        this.description = description == null ? "" : description.trim();
        this.objectives = objectives == null ? "" : objectives.trim();
        this.technologies = technologies == null ? new ArrayList<>() : new ArrayList<>(technologies);
    }

    /** Splits "Java, Firebase,  Android" into a clean, duplicate-free list. */
    public static List<String> parseTechnologies(@Nullable String text) {
        Set<String> out = new LinkedHashSet<>();
        if (text != null) {
            for (String part : text.split("[,\\n]")) {
                String t = clean(part);
                if (!t.isEmpty()) out.add(t);
            }
        }
        return new ArrayList<>(out);
    }

    private static String clean(@Nullable String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    public String getTitle() {
        return title;
    }

    public String getDomain() {
        return domain;
    }

    public String getDescription() {
        return description;
    }

    public String getObjectives() {
        return objectives;
    }

    public List<String> getTechnologies() {
        return Collections.unmodifiableList(technologies);
    }

    public String technologiesAsText() {
        return String.join(", ", technologies);
    }
}
