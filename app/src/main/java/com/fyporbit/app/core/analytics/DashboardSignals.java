package com.fyporbit.app.core.analytics;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.support.SupportPolicy;
import com.fyporbit.app.data.model.Module;
import com.fyporbit.app.data.model.SupportItem;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What each dashboard tile should say right now: a count ("2 late", "3 new"), or a lock with the
 * reason when the module cannot work yet. Pure Java, unit tested; the tile grid only draws it.
 */
public final class DashboardSignals {

    public static final class Signal {
        public final String text;
        public final boolean locked;
        /** Needs attention (late, to fix): drawn in a warning colour. */
        public final boolean alert;

        Signal(String text, boolean locked, boolean alert) {
            this.text = text;
            this.locked = locked;
            this.alert = alert;
        }
    }

    public static final String NEEDS_GROUP = "Join a group first";

    /** Student modules that need a group before they can do anything. */
    static final Module[] GROUP_ONLY = {Module.WORKSPACE, Module.CHAT, Module.MEETINGS, Module.HELP_DESK,
            Module.PLANNER, Module.RESULTS};

    private DashboardSignals() {
    }

    public static Map<Module, Signal> forStudent(boolean hasGroup, String myUid, @Nullable List<Task> tasks,
                                                 @Nullable List<SupportItem> support, int unreadChat, long now) {
        Map<Module, Signal> out = new EnumMap<>(Module.class);
        if (!hasGroup) {
            for (Module m : GROUP_ONLY) out.put(m, new Signal(NEEDS_GROUP, true, false));
            return out;
        }
        List<Task> t = tasks == null ? Collections.emptyList() : tasks;
        int late = 0;
        int todo = 0;
        for (Task x : t) {
            if (!x.isAssignedTo(myUid)) continue;
            if (x.isLate(now)) late++;
            else if (x.getStatus() == TaskStatus.OPEN || x.getStatus() == TaskStatus.IN_PROGRESS
                    || x.getStatus() == TaskStatus.NEEDS_CHANGES) todo++;
        }
        int fix = support == null ? 0 : SupportPolicy.openTodos(support);
        if (late > 0) out.put(Module.WORKSPACE, new Signal(late + " late", false, true));
        else if (fix > 0) out.put(Module.WORKSPACE, new Signal(fix + " to fix", false, true));
        else if (todo > 0) out.put(Module.WORKSPACE, new Signal(todo + " to do", false, false));
        if (unreadChat > 0) out.put(Module.CHAT, new Signal(unreadChat > 99 ? "99+ new" : unreadChat + " new", false, false));
        if (fix > 0) out.put(Module.HELP_DESK, new Signal(fix + " to fix", false, true));
        return out;
    }

    /** Staff counts: what is waiting for this person right now. Null/negative counts are skipped. */
    public static Map<Module, Signal> forStaff(int waitingProposals, int unassignedApproved, int pendingStaff,
                                               int defensesThisWeek, int toReview, int late) {
        Map<Module, Signal> out = new EnumMap<>(Module.class);
        if (waitingProposals > 0) {
            out.put(Module.REVIEW_QUEUE, new Signal(waitingProposals + " waiting", false, true));
            out.put(Module.PIPELINE, new Signal(waitingProposals + " waiting", false, false));
        }
        if (unassignedApproved > 0) out.put(Module.ALLOCATION, new Signal(unassignedApproved + " to assign", false, true));
        if (pendingStaff > 0) out.put(Module.STAFF_REQUESTS, new Signal(pendingStaff + " waiting", false, true));
        if (defensesThisWeek > 0) out.put(Module.DEFENSE, new Signal(defensesThisWeek + " this week", false, false));
        if (toReview > 0) out.put(Module.TASKS, new Signal(toReview + " to review", false, true));
        if (late > 0) out.put(Module.LATE_WORK, new Signal(late + " late", false, true));
        return out;
    }

    /** The staff "Today's focus" line: the most urgent count, or a calm default. */
    public static String staffFocus(Map<Module, Signal> s, String calm) {
        Module[] order = {Module.TASKS, Module.STAFF_REQUESTS, Module.REVIEW_QUEUE, Module.ALLOCATION,
                Module.LATE_WORK, Module.DEFENSE};
        String[] label = {"Work to review: ", "Staff requests: ", "Proposals to review: ", "Groups to assign: ",
                "Late work: ", "Defenses this week: "};
        for (int i = 0; i < order.length; i++) {
            Signal x = s.get(order[i]);
            if (x != null) return label[i] + x.text.split(" ")[0];
        }
        return calm;
    }

    /** Messages from others newer than the last time this person opened the chat. */
    public static int unread(@Nullable List<com.fyporbit.app.data.model.ChatMessage> messages, String myUid,
                             long lastSeenMillis) {
        if (messages == null) return 0;
        int n = 0;
        for (com.fyporbit.app.data.model.ChatMessage m : messages) {
            if (!myUid.equals(m.getSenderUid()) && m.getCreatedAtMillis() > lastSeenMillis) n++;
        }
        return n;
    }
}
