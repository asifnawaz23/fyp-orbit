package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** One immutable submitted version: proposals/{pid}/revisions/{number}. Never edited after creation. */
public final class ProposalRevision {

    private final int number;
    private final String title;
    private final String domain;
    private final String description;
    private final String objectives;
    private final List<String> technologies;
    @Nullable private final String storagePath;
    @Nullable private final String fileName;
    private final long fileSize;
    private final String authorName;
    private final long createdAtMillis;

    public ProposalRevision(int number, String title, String domain, String description, String objectives,
                            List<String> technologies, @Nullable String storagePath, @Nullable String fileName,
                            long fileSize, String authorName, long createdAtMillis) {
        this.number = number;
        this.title = title;
        this.domain = domain;
        this.description = description;
        this.objectives = objectives;
        this.technologies = new ArrayList<>(technologies);
        this.storagePath = storagePath;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.authorName = authorName;
        this.createdAtMillis = createdAtMillis;
    }

    public static ProposalRevision fromMap(Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new ProposalRevision(r.integer("revision", 0), r.string("title", ""), r.string("domain", ""),
                r.string("description", ""), r.string("objectives", ""), r.stringList("technologies"),
                r.stringOrNull("storagePath"), r.stringOrNull("fileName"), r.longValue("fileSize", 0),
                r.string("authorName", ""), r.millis("createdAt"));
    }

    public int getNumber() {
        return number;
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

    @Nullable
    public String getStoragePath() {
        return storagePath;
    }

    @Nullable
    public String getFileName() {
        return fileName;
    }

    public long getFileSize() {
        return fileSize;
    }

    public String getAuthorName() {
        return authorName;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public boolean hasPdf() {
        return storagePath != null && !storagePath.isEmpty();
    }

    /** Converts back to an editable draft, used when the student revises. */
    public ProposalDraft toDraft() {
        return new ProposalDraft(title, domain, description, objectives, technologies);
    }
}
