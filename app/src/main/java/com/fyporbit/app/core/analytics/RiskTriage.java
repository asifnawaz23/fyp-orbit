package com.fyporbit.app.core.analytics;

import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Early-warning score for a supervisor's groups: which group needs attention first, and why.
 * Score = 3 × late tasks + 2 × late milestones + 1 × work waiting for review + 2 if quiet for 7+ days
 * + 2 if under 30% of tasks are approved (with 3+ tasks). High ≥ 6, Medium ≥ 3.
 */
public final class RiskTriage {

    public static final long QUIET_DAYS = 7;

    public enum Level {
        HIGH("High risk"), MEDIUM("Watch"), LOW("On track");

        public final String label;

        Level(String label) {
            this.label = label;
        }
    }

    /** A group's score, level and the reasons behind it. */
    public static final class Assessment {
        public final int score;
        public final Level level;
        public final List<String> reasons;

        Assessment(int score, List<String> reasons) {
            this.score = score;
            this.level = score >= 6 ? Level.HIGH : score >= 3 ? Level.MEDIUM : Level.LOW;
            this.reasons = Collections.unmodifiableList(reasons);
        }

        public String reason() {
            return reasons.isEmpty() ? "Nothing urgent" : String.join(" · ", reasons);
        }
    }

    private RiskTriage() {
    }

    public static Assessment assess(List<Task> tasks, List<Milestone> milestones, long now) {
        int late = 0;
        int waiting = 0;
        int approved = 0;
        long lastActivity = 0;
        for (Task t : tasks) {
            if (t.isLate(now)) late++;
            if (t.getStatus() == TaskStatus.SUBMITTED) waiting++;
            if (t.getStatus() == TaskStatus.APPROVED) approved++;
            lastActivity = Math.max(lastActivity, t.getUpdatedAtMillis());
        }
        int lateMs = 0;
        for (Milestone m : milestones) if (m.isLate(now)) lateMs++;

        int score = 0;
        List<String> reasons = new ArrayList<>();
        if (late > 0) {
            score += 3 * late;
            reasons.add(late + " late task" + (late == 1 ? "" : "s"));
        }
        if (lateMs > 0) {
            score += 2 * lateMs;
            reasons.add(lateMs + " late milestone" + (lateMs == 1 ? "" : "s"));
        }
        if (waiting > 0) {
            score += waiting;
            reasons.add(waiting + " waiting for your review");
        }
        if (!tasks.isEmpty() && lastActivity > 0 && now - lastActivity >= QUIET_DAYS * 86_400_000L) {
            score += 2;
            reasons.add("quiet for " + (now - lastActivity) / 86_400_000L + " days");
        }
        if (tasks.size() >= 3 && approved * 100 < 30 * tasks.size()) {
            score += 2;
            reasons.add("under 30% approved");
        }
        if (tasks.isEmpty()) reasons.add("no tasks planned yet");
        return new Assessment(score, reasons);
    }
}
