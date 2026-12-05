package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.Map;

/** One committee decision, saved against the revision it judged: proposals/{pid}/reviews/{id}. */
public final class ProposalReview {

    private final String id;
    private final int revision;
    private final String reviewerName;
    @Nullable private final ReviewOutcome outcome;
    private final String remark;
    private final long createdAtMillis;

    public ProposalReview(String id, int revision, String reviewerName, @Nullable ReviewOutcome outcome,
                          String remark, long createdAtMillis) {
        this.id = id;
        this.revision = revision;
        this.reviewerName = reviewerName;
        this.outcome = outcome;
        this.remark = remark;
        this.createdAtMillis = createdAtMillis;
    }

    public static ProposalReview fromMap(String id, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new ProposalReview(id, r.integer("revision", 0), r.string("reviewerName", "Committee"),
                ReviewOutcome.fromStoredValue(r.stringOrNull("outcome")), r.string("remark", ""),
                r.millis("createdAt"));
    }

    public String getId() {
        return id;
    }

    public int getRevision() {
        return revision;
    }

    public String getReviewerName() {
        return reviewerName;
    }

    @Nullable
    public ReviewOutcome getOutcome() {
        return outcome;
    }

    public String getRemark() {
        return remark;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }
}
