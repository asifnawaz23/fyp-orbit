package com.fyporbit.app.core.analytics;

import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * One list for a supervisor across ALL their groups: work waiting for a decision (oldest first) or
 * late work (most overdue first). Pure Java, unit tested.
 */
public final class ReviewInbox {

    public enum Mode { TO_REVIEW, LATE }

    public static final class Entry {
        public final Group group;
        public final Task task;
        /** Days waiting (TO_REVIEW) or days overdue (LATE). */
        public final int days;

        Entry(Group group, Task task, int days) {
            this.group = group;
            this.task = task;
            this.days = days;
        }
    }

    private ReviewInbox() {
    }

    public static List<Entry> build(List<Group> groups, Map<String, List<Task>> tasksByGroup, Mode mode, long now) {
        List<Entry> out = new ArrayList<>();
        for (Group g : groups) {
            List<Task> tasks = tasksByGroup.get(g.getId());
            if (tasks == null) continue;
            for (Task t : tasks) {
                if (mode == Mode.TO_REVIEW && t.getStatus() == TaskStatus.SUBMITTED) {
                    out.add(new Entry(g, t, days(now - t.getUpdatedAtMillis())));
                } else if (mode == Mode.LATE && t.isLate(now)) {
                    out.add(new Entry(g, t, days(now - t.getDueAtMillis())));
                }
            }
        }
        Collections.sort(out, (a, b) -> b.days != a.days ? b.days - a.days
                : a.task.getTitle().compareToIgnoreCase(b.task.getTitle()));
        return out;
    }

    static int days(long ms) {
        return ms <= 0 ? 0 : (int) (ms / 86_400_000L);
    }
}
