package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

/**
 * Where a student is on the 8-stage FYP journey drawn around the dashboard orbit:
 * 0 GROUP, 1 PROPOSAL, 2 REVIEW, 3 SUPERVISOR, 4 TASKS, 5 MEETINGS, 6 DEFENSE, 7 ARCHIVE.
 * Pure Java so it is unit tested.
 */
public final class JourneyStage {

    public static final int GROUP = 0;
    public static final int PROPOSAL = 1;
    public static final int REVIEW = 2;
    public static final int SUPERVISOR = 3;
    public static final int TASKS = 4;

    private JourneyStage() {
    }

    public static int of(@Nullable Group group, @Nullable Proposal proposal) {
        if (group == null) return GROUP;
        if (group.hasSupervisor()) return TASKS;
        ProposalStatus s = proposal == null ? ProposalStatus.NONE : proposal.getStatus();
        switch (s) {
            case NONE:
                return PROPOSAL;
            case SUBMITTED:
            case CHANGES_REQUESTED:
            case REJECTED:
                return REVIEW;
            case APPROVED:
            default:
                return SUPERVISOR;
        }
    }

    /** The dashboard's "Today's focus" line for a student, from where they really are. */
    public static String focus(@Nullable Group group, @Nullable Proposal proposal, String myUid) {
        if (group == null) return "Start a group, or join one with a code";
        if (group.hasSupervisor()) return "Keep tasks moving with " + group.getSupervisorName();
        ProposalStatus s = proposal == null ? ProposalStatus.NONE : proposal.getStatus();
        switch (s) {
            case NONE:
                return group.canSubmitProposal(myUid) ? "Write and submit your proposal"
                        : group.getLeaderName() + " submits the proposal";
            case SUBMITTED:
                return "Your proposal is with the committee";
            case CHANGES_REQUESTED:
                return "The committee asked for changes";
            case REJECTED:
                return "Proposal rejected. Talk to the committee";
            default:
                return "Approved. A supervisor is assigned next";
        }
    }
}
