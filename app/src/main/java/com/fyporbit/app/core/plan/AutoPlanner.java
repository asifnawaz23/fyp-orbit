package com.fyporbit.app.core.plan;

import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Plans backwards from the defense date: six standard FYP phases get a share of the time left,
 * and the group's real pace (approved tasks in the last 14 days) forecasts whether they will finish
 * in time. Pure Java, deterministic, unit tested.
 */
public final class AutoPlanner {

    public static final long DAY = 86_400_000L;
    /** Days kept free before the defense for rehearsal and surprises. */
    public static final int BUFFER_DAYS = 3;
    public static final int PACE_WINDOW_DAYS = 14;

    /** Standard phases and their share of the available time (sums to 100). */
    static final String[] PHASES = {"Requirements & SRS", "Design & SDS", "Core build", "Testing & fixes",
            "Report & polish", "Demo rehearsal"};
    static final String[] EMOJI = {"📋", "🏗️", "💻", "🧪", "📝", "🎤"};
    static final int[] WEIGHTS = {15, 15, 35, 15, 12, 8};

    public enum PhaseState { DONE, NOW, NEXT }

    public static final class Phase {
        public final String title;
        public final String emoji;
        public final long startMillis;
        public final long endMillis;
        public final PhaseState state;
        /** True when a milestone with the same name already exists (supervisor need not add it). */
        public final boolean alreadyMilestone;

        Phase(String title, String emoji, long start, long end, PhaseState state, boolean exists) {
            this.title = title;
            this.emoji = emoji;
            this.startMillis = start;
            this.endMillis = end;
            this.state = state;
            this.alreadyMilestone = exists;
        }

        public int days() {
            return (int) Math.max(1, Math.round((endMillis - startMillis) / (double) DAY));
        }
    }

    public enum Verdict { ON_TRACK, AT_RISK, LATE, NO_PACE, NO_TASKS, PAST }

    public static final class Forecast {
        public final Verdict verdict;
        public final int remainingTasks;
        public final double tasksPerWeek;
        /** Approved tasks per week needed to finish by the end of "Core build"+"Testing" (deadline minus buffer). */
        public final double neededPerWeek;
        public final long projectedFinishMillis;
        public final int daysLate;

        Forecast(Verdict v, int remaining, double pace, double needed, long finish, int daysLate) {
            this.verdict = v;
            this.remainingTasks = remaining;
            this.tasksPerWeek = pace;
            this.neededPerWeek = needed;
            this.projectedFinishMillis = finish;
            this.daysLate = daysLate;
        }

        public String headline() {
            switch (verdict) {
                case ON_TRACK: return "✅ On track";
                case AT_RISK: return "⚠️ Cutting it close";
                case LATE: return "🚨 ~" + weeks(daysLate) + " late at this pace";
                case NO_PACE: return "⏸️ No approved work in 2 weeks";
                case NO_TASKS: return "📝 Add tasks to get a forecast";
                default: return "⌛ The deadline has passed";
            }
        }

        public String detail() {
            switch (verdict) {
                case NO_TASKS: return "The forecast uses your task list.";
                case PAST: return "Pick a future defense date.";
                case NO_PACE: return remainingTasks + " tasks left · need " + one(neededPerWeek) + "/week";
                default: return remainingTasks + " tasks left · pace " + one(tasksPerWeek) + "/week · need "
                        + one(neededPerWeek) + "/week";
            }
        }
    }

    public static final class Plan {
        public final List<Phase> phases;
        public final Forecast forecast;
        public final int daysLeft;
        public final long defenseMillis;

        Plan(List<Phase> phases, Forecast forecast, int daysLeft, long defense) {
            this.phases = Collections.unmodifiableList(phases);
            this.forecast = forecast;
            this.daysLeft = daysLeft;
            this.defenseMillis = defense;
        }

        public Phase current() {
            for (Phase p : phases) if (p.state == PhaseState.NOW) return p;
            return phases.isEmpty() ? null : phases.get(phases.size() - 1);
        }
    }

    private AutoPlanner() {
    }

    /**
     * @param planStartMillis when the project started (first task/milestone, or now); the plan covers
     *                        planStart → defense, so past phases show as DONE
     */
    public static Plan plan(long planStartMillis, long defenseMillis, List<Task> tasks, List<Milestone> milestones,
                            long now) {
        long start = Math.min(planStartMillis, now);
        long end = defenseMillis - BUFFER_DAYS * DAY;
        List<Phase> phases = new ArrayList<>();
        if (end > start) {
            long span = end - start;
            long cursor = start;
            int acc = 0;
            for (int i = 0; i < PHASES.length; i++) {
                acc += WEIGHTS[i];
                long phaseEnd = i == PHASES.length - 1 ? defenseMillis : start + span * acc / 100;
                PhaseState st = now >= phaseEnd ? PhaseState.DONE : now >= cursor ? PhaseState.NOW : PhaseState.NEXT;
                phases.add(new Phase(PHASES[i], EMOJI[i], cursor, phaseEnd, st, hasMilestone(milestones, PHASES[i])));
                cursor = phaseEnd;
            }
        }
        int daysLeft = (int) Math.max(0, (defenseMillis - now) / DAY);
        return new Plan(phases, forecast(tasks, defenseMillis, now), daysLeft, defenseMillis);
    }

    static Forecast forecast(List<Task> tasks, long defenseMillis, long now) {
        long workDeadline = defenseMillis - BUFFER_DAYS * DAY;
        int remaining = 0;
        int recent = 0;
        for (Task t : tasks) {
            if (t.getStatus() != TaskStatus.APPROVED) remaining++;
            else if (t.getUpdatedAtMillis() >= now - PACE_WINDOW_DAYS * DAY) recent++;
        }
        double pace = recent / (PACE_WINDOW_DAYS / 7.0);
        if (defenseMillis <= now) return new Forecast(Verdict.PAST, remaining, pace, 0, 0, 0);
        if (tasks.isEmpty()) return new Forecast(Verdict.NO_TASKS, 0, 0, 0, 0, 0);
        double weeksLeft = Math.max(1.0 / 7, (workDeadline - now) / (7.0 * DAY));
        double needed = remaining / weeksLeft;
        if (remaining == 0) return new Forecast(Verdict.ON_TRACK, 0, pace, 0, now, 0);
        if (pace == 0) return new Forecast(Verdict.NO_PACE, remaining, 0, needed, 0, 0);
        long finish = now + Math.round(remaining / pace * 7 * DAY);
        int late = (int) Math.ceil((finish - workDeadline) / (double) DAY);
        Verdict v = late > 0 ? Verdict.LATE : late > -BUFFER_DAYS * 2 ? Verdict.AT_RISK : Verdict.ON_TRACK;
        return new Forecast(v, remaining, pace, needed, finish, Math.max(0, late));
    }

    /** Earliest task/milestone creation proxy: the earliest due date minus a week, else now. */
    public static long planStart(List<Task> tasks, List<Milestone> milestones, long now) {
        long first = now;
        for (Task t : tasks) if (t.getDueAtMillis() > 0) first = Math.min(first, t.getDueAtMillis() - 7 * DAY);
        for (Milestone m : milestones) if (m.getDueAtMillis() > 0) first = Math.min(first, m.getDueAtMillis() - 7 * DAY);
        return first;
    }

    static boolean hasMilestone(List<Milestone> ms, String title) {
        for (Milestone m : ms) if (m.getTitle().trim().equalsIgnoreCase(title)) return true;
        return false;
    }

    static String weeks(int days) {
        if (days < 7) return days + (days == 1 ? " day" : " days");
        int w = Math.round(days / 7f);
        return w + (w == 1 ? " week" : " weeks");
    }

    static String one(double v) {
        return String.format(Locale.ENGLISH, "%.1f", v);
    }
}
