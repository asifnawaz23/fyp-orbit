package com.fyporbit.app.core.analytics;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Achievement badges that reward good FYP habits (submitting early, finishing tasks, clean milestones).
 * Earned from real records only; locked badges show progress so students know what to aim for.
 */
public final class BadgeEngine {

    public static final int FINISHER_TASKS = 5;
    public static final int EARLY_BIRD_TASKS = 3;

    /** One badge, earned or with its progress. */
    public static final class Badge {
        public final String id;
        public final String emoji;
        public final String title;
        public final String description;
        public final boolean earned;
        public final String progress;

        Badge(String id, String emoji, String title, String description, boolean earned, String progress) {
            this.id = id;
            this.emoji = emoji;
            this.title = title;
            this.description = description;
            this.earned = earned;
            this.progress = progress;
        }
    }

    private BadgeEngine() {
    }

    public static List<Badge> evaluate(String myUid, @Nullable Proposal proposal, List<Task> tasks,
                                       List<Milestone> milestones, int readinessPercent, @Nullable String publishedLetter,
                                       long now) {
        List<Badge> out = new ArrayList<>();
        boolean submitted = proposal != null;
        out.add(new Badge("launch", "🚀", "Launch", "Submitted your first proposal", submitted,
                submitted ? "Done" : "Submit a proposal"));

        boolean approved = proposal != null && proposal.getStatus() == ProposalStatus.APPROVED;
        boolean firstTry = approved && proposal.getCurrentRevision() == 1;
        out.add(new Badge("first_try", "🎯", "First-try approval", "Proposal approved at revision 1", firstTry,
                firstTry ? "Done" : approved ? "Approved after revisions" : "Not approved yet"));
        boolean comeback = approved && proposal.getCurrentRevision() > 1;
        out.add(new Badge("comeback", "💪", "Comeback", "Approved after acting on remarks", comeback,
                comeback ? "Done" : firstTry ? "Not needed: approved first time" : "After a revised proposal is approved"));

        int mineApproved = 0;
        int early = 0;
        int late = 0;
        for (Task t : tasks) {
            if (t.isLate(now)) late++;
            if (!t.isAssignedTo(myUid)) continue;
            if (t.getStatus() == TaskStatus.APPROVED) mineApproved++;
            boolean handedIn = t.getStatus() == TaskStatus.APPROVED || t.getStatus() == TaskStatus.SUBMITTED;
            if (handedIn && t.getDueAtMillis() > 0 && t.getUpdatedAtMillis() > 0 && t.getUpdatedAtMillis() <= t.getDueAtMillis()) {
                early++;
            }
        }
        out.add(new Badge("finisher", "✅", "Task finisher", FINISHER_TASKS + " of your tasks approved",
                mineApproved >= FINISHER_TASKS, Math.min(mineApproved, FINISHER_TASKS) + "/" + FINISHER_TASKS));
        out.add(new Badge("early_bird", "🐦", "Early bird", EARLY_BIRD_TASKS + " tasks handed in before the deadline",
                early >= EARLY_BIRD_TASKS, Math.min(early, EARLY_BIRD_TASKS) + "/" + EARLY_BIRD_TASKS));
        boolean onTrack = !tasks.isEmpty() && late == 0;
        out.add(new Badge("on_track", "🧭", "On track", "Your group has no late tasks", onTrack,
                tasks.isEmpty() ? "No tasks yet" : late + " late now"));

        int done = 0;
        for (Milestone m : milestones) if (m.isDone()) done++;
        boolean allMs = !milestones.isEmpty() && done == milestones.size();
        out.add(new Badge("milestones", "🏁", "Milestone master", "Every milestone completed", allMs,
                done + "/" + milestones.size()));
        out.add(new Badge("ready", "🛡️", "Defense ready", "Readiness checklist at 100%", readinessPercent == 100,
                readinessPercent + "%"));
        boolean distinction = publishedLetter != null && publishedLetter.startsWith("A");
        out.add(new Badge("distinction", "🏆", "Distinction", "Final grade A or A-", distinction,
                publishedLetter == null ? "After results are published" : "Grade " + publishedLetter));
        return out;
    }

    public static int earnedCount(List<Badge> badges) {
        int n = 0;
        for (Badge b : badges) if (b.earned) n++;
        return n;
    }
}
