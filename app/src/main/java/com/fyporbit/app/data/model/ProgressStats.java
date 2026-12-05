package com.fyporbit.app.data.model;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Computed numbers behind every chart. Pure Java so the acceptance example
 * "2 approved of 5 tasks = 40% approved tasks" is a unit test, not a hope.
 * Task progress (approved / total) and milestone progress are kept separate on purpose.
 */
public final class ProgressStats {

    private final int totalTasks;
    private final Map<TaskStatus, Integer> byStatus;
    private final int lateTasks;
    private final int totalMilestones;
    private final int doneMilestones;
    private final int lateMilestones;

    private ProgressStats(int totalTasks, Map<TaskStatus, Integer> byStatus, int lateTasks,
                          int totalMilestones, int doneMilestones, int lateMilestones) {
        this.totalTasks = totalTasks;
        this.byStatus = byStatus;
        this.lateTasks = lateTasks;
        this.totalMilestones = totalMilestones;
        this.doneMilestones = doneMilestones;
        this.lateMilestones = lateMilestones;
    }

    public static ProgressStats of(List<Task> tasks, List<Milestone> milestones, long nowMillis) {
        Map<TaskStatus, Integer> counts = new EnumMap<>(TaskStatus.class);
        for (TaskStatus s : TaskStatus.values()) counts.put(s, 0);
        int late = 0;
        for (Task t : tasks) {
            counts.put(t.getStatus(), counts.get(t.getStatus()) + 1);
            if (t.isLate(nowMillis)) late++;
        }
        int done = 0;
        int lateM = 0;
        for (Milestone m : milestones) {
            if (m.isDone()) done++;
            if (m.isLate(nowMillis)) lateM++;
        }
        return new ProgressStats(tasks.size(), counts, late, milestones.size(), done, lateM);
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public int count(TaskStatus status) {
        Integer v = byStatus.get(status);
        return v == null ? 0 : v;
    }

    public int getApprovedTasks() {
        return count(TaskStatus.APPROVED);
    }

    public int getLateTasks() {
        return lateTasks;
    }

    public boolean hasTasks() {
        return totalTasks > 0;
    }

    /** Whole-number percentage of approved tasks, rounded half up. 0 when there are no tasks. */
    public int approvedPercent() {
        if (totalTasks == 0) return 0;
        return (int) Math.round(getApprovedTasks() * 100.0 / totalTasks);
    }

    /** Text used under the donut, e.g. "40% approved tasks" or "No tasks yet". */
    public String approvedLabel() {
        return hasTasks() ? approvedPercent() + "% approved tasks" : "No tasks yet";
    }

    public int getTotalMilestones() {
        return totalMilestones;
    }

    public int getDoneMilestones() {
        return doneMilestones;
    }

    public int getLateMilestones() {
        return lateMilestones;
    }

    public String milestoneLabel() {
        return totalMilestones == 0 ? "No milestones yet"
                : doneMilestones + " of " + totalMilestones + " milestones done";
    }
}
