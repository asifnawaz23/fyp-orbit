package com.fyporbit.app.core.viva;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** What the question bank knows about the student's project (latest proposal revision + workspace). */
public final class VivaProject {

    public final String title;
    public final String domain;
    public final String description;
    public final String objectives;
    public final List<String> technologies;
    public final List<String> taskTitles;
    public final List<String> milestoneTitles;

    public VivaProject(@Nullable String title, @Nullable String domain, @Nullable String description,
                       @Nullable String objectives, @Nullable List<String> technologies,
                       @Nullable List<String> taskTitles, @Nullable List<String> milestoneTitles) {
        this.title = title == null || title.trim().isEmpty() ? "your project" : title.trim();
        this.domain = domain == null ? "" : domain.trim();
        this.description = description == null ? "" : description;
        this.objectives = objectives == null ? "" : objectives;
        this.technologies = technologies == null ? Collections.emptyList() : new ArrayList<>(technologies);
        this.taskTitles = taskTitles == null ? Collections.emptyList() : new ArrayList<>(taskTitles);
        this.milestoneTitles = milestoneTitles == null ? Collections.emptyList() : new ArrayList<>(milestoneTitles);
    }

    /** True when there is no proposal yet: questions fall back to general FYP ones. */
    public boolean isGeneric() {
        return description.trim().isEmpty() && technologies.isEmpty();
    }
}
