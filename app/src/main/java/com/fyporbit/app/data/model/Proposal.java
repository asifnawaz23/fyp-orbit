package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.Map;

/**
 * Summary of a group's proposal. Firestore path: proposals/{groupId} (one proposal per group, so the
 * group id is a stable proposal id). Every version lives in proposals/{id}/revisions/{n}.
 */
public final class Proposal {

    private final String id;
    private final String groupName;
    private final String title;
    private final String domain;
    private final ProposalStatus status;
    private final int currentRevision;
    @Nullable private final String lastRemark;
    @Nullable private final String lastReviewerName;
    @Nullable private final String lastRequestId;
    private final long submittedAtMillis;

    public Proposal(String id, String groupName, String title, String domain, ProposalStatus status, int currentRevision,
                    @Nullable String lastRemark, @Nullable String lastReviewerName,
                    @Nullable String lastRequestId, long submittedAtMillis) {
        this.id = id;
        this.groupName = groupName;
        this.title = title;
        this.domain = domain;
        this.status = status;
        this.currentRevision = currentRevision;
        this.lastRemark = lastRemark;
        this.lastReviewerName = lastReviewerName;
        this.lastRequestId = lastRequestId;
        this.submittedAtMillis = submittedAtMillis;
    }

    public static Proposal fromMap(String id, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new Proposal(id, r.string("groupName", "Group"), r.string("title", ""), r.string("domain", ""),
                ProposalStatus.fromStoredValue(r.stringOrNull("status")), r.integer("currentRevision", 0),
                r.stringOrNull("lastRemark"), r.stringOrNull("lastReviewerName"),
                r.stringOrNull("lastRequestId"), r.millis("submittedAt"));
    }

    public String getId() {
        return id;
    }

    public String getGroupId() {
        return id;
    }

    public String getGroupName() {
        return groupName;
    }

    public String getTitle() {
        return title;
    }

    public String getDomain() {
        return domain;
    }

    public ProposalStatus getStatus() {
        return status;
    }

    public int getCurrentRevision() {
        return currentRevision;
    }

    @Nullable
    public String getLastRemark() {
        return lastRemark;
    }

    @Nullable
    public String getLastReviewerName() {
        return lastReviewerName;
    }

    @Nullable
    public String getLastRequestId() {
        return lastRequestId;
    }

    public long getSubmittedAtMillis() {
        return submittedAtMillis;
    }

    /** Revision number the next student submission must use. */
    public int nextRevision() {
        return currentRevision + 1;
    }
}
