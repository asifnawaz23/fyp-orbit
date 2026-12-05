package com.fyporbit.app.ui.proposal;

import androidx.annotation.ColorRes;

import com.fyporbit.app.R;
import com.fyporbit.app.data.model.ProposalReview;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.ui.common.Formats;
import com.fyporbit.app.ui.common.StatusStyle;

import java.util.ArrayList;
import java.util.List;

/** One row of the proposal history: either a submitted revision or a committee review. */
public final class TimelineEntry {

    public final String key;
    public final String heading;
    public final String body;
    public final String meta;
    @ColorRes public final int dotColor;

    private TimelineEntry(String key, String heading, String body, String meta, @ColorRes int dotColor) {
        this.key = key;
        this.heading = heading;
        this.body = body;
        this.meta = meta;
        this.dotColor = dotColor;
    }

    static TimelineEntry of(ProposalRevision r) {
        String pdf = r.hasPdf() ? "  ·  PDF: " + r.getFileName() : "  ·  no PDF";
        return new TimelineEntry("rev-" + r.getNumber(), "Revision " + r.getNumber() + " submitted",
                r.getTitle(), r.getAuthorName() + "  ·  " + Formats.dateTime(r.getCreatedAtMillis()) + pdf,
                R.color.orbit_cyan);
    }

    static TimelineEntry of(ProposalReview v) {
        String outcome = v.getOutcome() == null ? "Reviewed" : ProposalStatus.after(v.getOutcome()).getLabel();
        int color = v.getOutcome() == null ? R.color.text_muted : StatusStyle.color(v.getOutcome());
        String body = v.getRemark().isEmpty() ? "No remark." : "“" + v.getRemark() + "”";
        return new TimelineEntry("review-" + v.getId(), outcome + " — revision " + v.getRevision(), body,
                v.getReviewerName() + "  ·  " + Formats.dateTime(v.getCreatedAtMillis()), color);
    }

    /** Newest first; each revision is followed by nothing newer than its own reviews. */
    static List<TimelineEntry> merge(List<ProposalRevision> revisions, List<ProposalReview> reviews) {
        List<TimelineEntry> out = new ArrayList<>();
        for (ProposalRevision r : revisions) {
            for (ProposalReview v : reviews) {
                if (v.getRevision() == r.getNumber()) out.add(of(v));
            }
            out.add(of(r));
        }
        return out;
    }
}
