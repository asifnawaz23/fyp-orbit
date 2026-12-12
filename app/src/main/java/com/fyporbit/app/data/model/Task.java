package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.Map;

/** One unit of group work: groups/{gid}/tasks/{tid}. Immutable snapshot. */
public final class Task {

    private final String id;
    private final String title;
    private final String description;
    private final String assigneeUid;
    private final String assigneeName;
    private final long dueAtMillis;
    private final TaskStatus status;
    @Nullable private final String evidencePath;
    @Nullable private final String evidenceName;
    @Nullable private final String evidenceNote;
    @Nullable private final String reviewRemark;
    @Nullable private final String reviewerName;
    private final long updatedAtMillis;
    private final String createdBy;

    public Task(String id, String title, String description, String assigneeUid, String assigneeName,
                long dueAtMillis, TaskStatus status, @Nullable String evidencePath, @Nullable String evidenceName,
                @Nullable String evidenceNote, @Nullable String reviewRemark, @Nullable String reviewerName,
                long updatedAtMillis) {
        this(id, title, description, assigneeUid, assigneeName, dueAtMillis, status, evidencePath, evidenceName,
                evidenceNote, reviewRemark, reviewerName, updatedAtMillis, "");
    }

    public Task(String id, String title, String description, String assigneeUid, String assigneeName,
                long dueAtMillis, TaskStatus status, @Nullable String evidencePath, @Nullable String evidenceName,
                @Nullable String evidenceNote, @Nullable String reviewRemark, @Nullable String reviewerName,
                long updatedAtMillis, String createdBy) {
        this.createdBy = createdBy == null ? "" : createdBy;
        this.id = id;
        this.title = title;
        this.description = description;
        this.assigneeUid = assigneeUid;
        this.assigneeName = assigneeName;
        this.dueAtMillis = dueAtMillis;
        this.status = status;
        this.evidencePath = evidencePath;
        this.evidenceName = evidenceName;
        this.evidenceNote = evidenceNote;
        this.reviewRemark = reviewRemark;
        this.reviewerName = reviewerName;
        this.updatedAtMillis = updatedAtMillis;
    }

    public static Task fromMap(String id, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new Task(id, r.string("title", ""), r.string("description", ""), r.string("assigneeUid", ""),
                r.string("assigneeName", "Unassigned"), r.millis("dueAt"),
                TaskStatus.fromStoredValue(r.stringOrNull("status")), r.stringOrNull("evidencePath"),
                r.stringOrNull("evidenceName"), r.stringOrNull("evidenceNote"), r.stringOrNull("reviewRemark"),
                r.stringOrNull("reviewerName"), r.millis("updatedAt"), r.string("createdBy", ""));
    }

    /** Late = past its deadline and not yet approved. */
    public boolean isLate(long nowMillis) {
        return dueAtMillis > 0 && nowMillis > dueAtMillis && !status.isDone();
    }

    public boolean isAssignedTo(String uid) {
        return assigneeUid.equals(uid);
    }

    public boolean hasEvidenceFile() {
        return evidencePath != null && !evidencePath.isEmpty();
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getAssigneeUid() {
        return assigneeUid;
    }

    public String getAssigneeName() {
        return assigneeName;
    }

    public long getDueAtMillis() {
        return dueAtMillis;
    }

    public TaskStatus getStatus() {
        return status;
    }

    @Nullable
    public String getEvidencePath() {
        return evidencePath;
    }

    @Nullable
    public String getEvidenceName() {
        return evidenceName;
    }

    @Nullable
    public String getEvidenceNote() {
        return evidenceNote;
    }

    @Nullable
    public String getReviewRemark() {
        return reviewRemark;
    }

    @Nullable
    public String getReviewerName() {
        return reviewerName;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public long getUpdatedAtMillis() {
        return updatedAtMillis;
    }
}
