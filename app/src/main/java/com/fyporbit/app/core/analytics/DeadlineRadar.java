package com.fyporbit.app.core.analytics;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Meeting;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * "This week" for a student: late work first, then everything due in the next 7 days (tasks, milestones,
 * meetings, the defense), soonest first. One glance replaces checking four screens.
 */
public final class DeadlineRadar {

    public static final long WINDOW_MS = 7 * 86_400_000L;

    public enum Kind { TASK, MILESTONE, MEETING, DEFENSE }

    /** One upcoming or overdue item. */
    public static final class Item {
        public final Kind kind;
        public final String title;
        public final long atMillis;
        public final boolean late;
        public final boolean mine;

        Item(Kind kind, String title, long atMillis, boolean late, boolean mine) {
            this.kind = kind;
            this.title = title;
            this.atMillis = atMillis;
            this.late = late;
            this.mine = mine;
        }

        /** "late by 2 days", "today", "tomorrow", "in 3 days", "in 5 h". */
        public String when(long now) {
            long diff = atMillis - now;
            long days = Math.abs(diff) / 86_400_000L;
            if (late) return days == 0 ? "late today" : "late by " + days + " day" + (days == 1 ? "" : "s");
            if (diff < 86_400_000L) {
                long hours = Math.max(1, diff / 3_600_000L);
                return "in " + hours + " h";
            }
            if (days == 1) return "tomorrow";
            return "in " + days + " days";
        }
    }

    private DeadlineRadar() {
    }

    public static List<Item> scan(String myUid, List<Task> tasks, List<Milestone> milestones, List<Meeting> meetings,
                                  @Nullable Defense defense, long now) {
        List<Item> out = new ArrayList<>();
        long horizon = now + WINDOW_MS;
        for (Task t : tasks) {
            if (t.getStatus() == TaskStatus.APPROVED || t.getDueAtMillis() <= 0) continue;
            boolean late = t.isLate(now);
            if (late || t.getDueAtMillis() <= horizon) {
                out.add(new Item(Kind.TASK, t.getTitle(), t.getDueAtMillis(), late, t.isAssignedTo(myUid)));
            }
        }
        for (Milestone m : milestones) {
            if (m.isDone() || m.getDueAtMillis() <= 0) continue;
            boolean late = m.isLate(now);
            if (late || m.getDueAtMillis() <= horizon) out.add(new Item(Kind.MILESTONE, m.getTitle(), m.getDueAtMillis(), late, true));
        }
        for (Meeting m : meetings) {
            if (m.isUpcoming(now) && m.getStartsAtMillis() <= horizon) {
                out.add(new Item(Kind.MEETING, m.getTitle(), m.getStartsAtMillis(), false, true));
            }
        }
        if (defense != null && defense.getStartsAtMillis() > now && defense.getStartsAtMillis() <= now + 3 * WINDOW_MS) {
            out.add(new Item(Kind.DEFENSE, "Final defense · " + defense.getRoom(), defense.getStartsAtMillis(), false, true));
        }
        out.sort((a, b) -> {
            if (a.late != b.late) return a.late ? -1 : 1;                 // overdue first
            if (a.mine != b.mine) return a.mine ? -1 : 1;                 // then my own items
            return Long.compare(a.atMillis, b.atMillis);
        });
        return out;
    }
}
