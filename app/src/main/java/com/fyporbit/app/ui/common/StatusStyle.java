package com.fyporbit.app.ui.common;

import androidx.annotation.ColorRes;

import com.fyporbit.app.R;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.ReviewOutcome;

/** One place that maps a status to a colour. Colour is always shown together with the status text. */
public final class StatusStyle {

    private StatusStyle() {
    }

    @ColorRes
    public static int color(ProposalStatus status) {
        switch (status) {
            case APPROVED:
                return R.color.status_success;
            case CHANGES_REQUESTED:
                return R.color.status_warning;
            case REJECTED:
                return R.color.status_error;
            case SUBMITTED:
                return R.color.orbit_cyan;
            case NONE:
            default:
                return R.color.text_muted;
        }
    }

    @ColorRes
    public static int color(ReviewOutcome outcome) {
        return color(ProposalStatus.after(outcome));
    }
}
