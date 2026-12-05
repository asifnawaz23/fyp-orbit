package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * One finished project in the coordinator's archive: archive/{id}. Immutable after creation.
 * Archived live projects use the group id as document id, so a project can be archived only once.
 */
public final class ArchiveProject {

    private final String id;
    private final String title;
    private final int year;
    private final String domain;
    private final String summary;
    private final String description;
    private final List<String> technologies;
    private final List<String> languages;
    private final String supervisorUid;
    private final String supervisorName;
    private final String groupName;
    @Nullable private final String sourceGroupId;

    public ArchiveProject(String id, String title, int year, String domain, String summary, String description,
                          List<String> technologies, List<String> languages, String supervisorUid,
                          String supervisorName, String groupName, @Nullable String sourceGroupId) {
        this.id = id;
        this.title = title;
        this.year = year;
        this.domain = domain;
        this.summary = summary;
        this.description = description;
        this.technologies = technologies == null ? new ArrayList<>() : new ArrayList<>(technologies);
        this.languages = languages == null ? new ArrayList<>() : new ArrayList<>(languages);
        this.supervisorUid = supervisorUid;
        this.supervisorName = supervisorName;
        this.groupName = groupName;
        this.sourceGroupId = sourceGroupId;
    }

    public static ArchiveProject fromMap(String id, Map<String, Object> data) {
        MapReader m = new MapReader(data);
        return new ArchiveProject(id, m.string("title", ""), m.integer("year", 0),
                m.string("domain", "Other"), m.string("summary", ""), m.string("description", ""),
                m.stringList("technologies"), m.stringList("languages"),
                m.string("supervisorUid", ""), m.string("supervisorName", ""),
                m.string("groupName", ""), m.stringOrNull("sourceGroupId"));
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public int getYear() {
        return year;
    }

    public String getDomain() {
        return domain;
    }

    public String getSummary() {
        return summary;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getTechnologies() {
        return Collections.unmodifiableList(technologies);
    }

    public List<String> getLanguages() {
        return Collections.unmodifiableList(languages);
    }

    public String getSupervisorUid() {
        return supervisorUid;
    }

    public String getSupervisorName() {
        return supervisorName;
    }

    public String getGroupName() {
        return groupName;
    }

    @Nullable
    public String getSourceGroupId() {
        return sourceGroupId;
    }

    /** All the words the text analysis looks at. */
    public String searchableText() {
        return title + ". " + description + ". " + String.join(" ", technologies) + " " + String.join(" ", languages);
    }

    /** Languages and technologies together, for skill matching. */
    public List<String> stack() {
        List<String> all = new ArrayList<>(languages);
        all.addAll(technologies);
        return all;
    }
}
