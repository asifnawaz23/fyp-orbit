package com.fyporbit.app.core.analytics;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * "Am I ready for my defense?" Seven concrete checks built from data the group already has. Students
 * see what is missing long before the panel does; supervisors see the same list for each group.
 */
public final class ReadinessChecklist {

    public static final int TASK_TARGET_PERCENT = 80;

    /** One check with a hint telling the student what to do next. */
    public static final class Item {
        public final String label;
        public final boolean done;
        public final String hint;

        Item(String label, boolean done, String hint) {
            this.label = label;
            this.done = done;
            this.hint = hint;
        }
    }

    /** All checks and the overall percentage. */
    public static final class Report {
        public final List<Item> items;

        Report(List<Item> items) {
            this.items = Collections.unmodifiableList(items);
        }

        public int percent() {
            int done = 0;
            for (Item i : items) if (i.done) done++;
            return items.isEmpty() ? 0 : Math.round(done * 100f / items.size());
        }

        @Nullable
        public Item nextStep() {
            for (Item i : items) if (!i.done) return i;
            return null;
        }

        public String headline() {
            int p = percent();
            if (p == 100) return "Defense ready";
            if (p >= 70) return "Almost there";
            if (p >= 40) return "Getting there";
            return "Early stage";
        }
    }

    private ReadinessChecklist() {
    }

    public static Report evaluate(@Nullable Group group, @Nullable Proposal proposal, List<Task> tasks,
                                  List<Milestone> milestones, @Nullable Defense defense, long now) {
        List<Item> items = new ArrayList<>();
        items.add(new Item("Group formed", group != null, "Create a group or join one with an invite code"));
        boolean approved = proposal != null && proposal.getStatus() == ProposalStatus.APPROVED;
        items.add(new Item("Proposal approved", approved,
                proposal == null ? "Submit your proposal" : "Answer the committee's remark and resubmit"));
        items.add(new Item("Supervisor assigned", group != null && group.hasSupervisor(),
                "The committee assigns one after approval"));

        int approvedTasks = 0;
        int late = 0;
        for (Task t : tasks) {
            if (t.getStatus() == TaskStatus.APPROVED) approvedTasks++;
            if (t.isLate(now)) late++;
        }
        int taskPercent = tasks.isEmpty() ? 0 : Math.round(approvedTasks * 100f / tasks.size());
        items.add(new Item(TASK_TARGET_PERCENT + "% tasks approved (" + taskPercent + "% now)",
                !tasks.isEmpty() && taskPercent >= TASK_TARGET_PERCENT, "Submit work with evidence for review"));
        items.add(new Item("No late tasks", !tasks.isEmpty() && late == 0,
                late == 0 ? "Plan tasks with deadlines in the workspace" : late + " task" + (late == 1 ? " is" : "s are") + " late"));

        int msDone = 0;
        for (Milestone m : milestones) if (m.isDone()) msDone++;
        items.add(new Item("All milestones done (" + msDone + "/" + milestones.size() + ")",
                !milestones.isEmpty() && msDone == milestones.size(), "Ask your supervisor which milestone is next"));
        items.add(new Item("Defense scheduled", defense != null, "The coordinator schedules it near the end"));
        return new Report(items);
    }
}
