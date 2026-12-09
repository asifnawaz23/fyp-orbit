package com.fyporbit.app.core.support;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.SupportItem;
import com.fyporbit.app.data.model.SupportItem.Kind;
import com.fyporbit.app.data.model.SupportItem.Status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Who may do what on a Help Desk item, as plain Java. The same rules are enforced on the server in
 * firestore.rules (match /support/{sid}); the app uses this class to show only the buttons that
 * will work, and the unit tests prove both sides agree.
 */
public final class SupportPolicy {

    public static final int TEXT_MIN = 5;
    public static final int TEXT_MAX = 500;
    public static final int MAX_EXTENSION_DAYS = 14;
    /** A stuck student waiting this long is flagged red on the supervisor's side. */
    public static final int URGENT_DAYS = 3;

    public enum Action {
        SELF_SOLVED("I solved it", Status.RESOLVED, false),
        HELP_RESOLVE("Reply & resolve", Status.RESOLVED, true),
        APPROVE("Approve", Status.APPROVED, false),
        REJECT("Reject", Status.REJECTED, true),
        MARK_FIXED("Mark fixed", Status.FIXED, true),
        VERIFY("Verify ✓", Status.RESOLVED, false),
        REOPEN("Not yet, reopen", Status.OPEN, true);

        public final String label;
        public final Status result;
        /** The person must write a reply / note with this action. */
        public final boolean needsNote;

        Action(String label, Status result, boolean needsNote) {
            this.label = label;
            this.result = result;
            this.needsNote = needsNote;
        }
    }

    private SupportPolicy() {
    }

    public static List<Action> actionsFor(SupportItem item, String myUid, boolean isMember, boolean isSupervisor) {
        List<Action> a = new ArrayList<>();
        if (item.status.isClosed()) return Collections.emptyList();
        switch (item.kind) {
            case STUCK:
                if (item.status == Status.OPEN) {
                    if (isSupervisor) a.add(Action.HELP_RESOLVE);
                    if (isMember && item.createdBy.equals(myUid)) a.add(Action.SELF_SOLVED);
                }
                break;
            case EXTENSION:
                if (item.status == Status.OPEN && isSupervisor) {
                    a.add(Action.APPROVE);
                    a.add(Action.REJECT);
                }
                break;
            case TODO:
                if (item.status == Status.OPEN && isMember) a.add(Action.MARK_FIXED);
                if (item.status == Status.FIXED && isSupervisor) {
                    a.add(Action.VERIFY);
                    a.add(Action.REOPEN);
                }
                break;
            default:
                break;
        }
        return a;
    }

    public static boolean allowed(SupportItem item, Action action, String myUid, boolean isMember, boolean isSupervisor) {
        return actionsFor(item, myUid, isMember, isSupervisor).contains(action);
    }

    /** Null when fine, otherwise the message to show under the field. */
    @Nullable
    public static String checkText(@Nullable String text) {
        String t = text == null ? "" : text.trim();
        if (t.length() < TEXT_MIN) return "Write at least " + TEXT_MIN + " characters";
        if (t.length() > TEXT_MAX) return "Keep it under " + TEXT_MAX + " characters";
        return null;
    }

    @Nullable
    public static String checkExtension(long currentDue, long requestedDue, long now) {
        if (requestedDue <= 0) return "Pick a new date";
        if (requestedDue <= currentDue) return "Pick a date after the current deadline";
        if (requestedDue <= now) return "Pick a future date";
        if (requestedDue - currentDue > MAX_EXTENSION_DAYS * 86_400_000L) {
            return "At most " + MAX_EXTENSION_DAYS + " extra days";
        }
        return null;
    }

    /** Can a student ask for more time on this task? Only open work, and one request at a time. */
    public static boolean canRequestExtension(com.fyporbit.app.data.model.Task task, List<SupportItem> items) {
        if (task.getStatus().isDone() || task.getDueAtMillis() <= 0) return false;
        for (SupportItem s : items) {
            if (s.kind == Kind.EXTENSION && s.status == Status.OPEN && task.getId().equals(s.taskId)) return false;
        }
        return true;
    }

    /** Open items waiting on the supervisor (stuck, extension, fixed to-dos). */
    public static int waitingOnSupervisor(List<SupportItem> items) {
        int n = 0;
        for (SupportItem s : items) {
            if ((s.kind != Kind.TODO && s.status == Status.OPEN) || (s.kind == Kind.TODO && s.status == Status.FIXED)) n++;
        }
        return n;
    }

    /** Stuck items open for URGENT_DAYS or more. */
    public static int urgentStuck(List<SupportItem> items, long now) {
        int n = 0;
        for (SupportItem s : items) {
            if (s.kind == Kind.STUCK && s.status == Status.OPEN && s.daysOpen(now) >= URGENT_DAYS) n++;
        }
        return n;
    }

    /** Remark to-dos still open for the group. */
    public static int openTodos(List<SupportItem> items) {
        int n = 0;
        for (SupportItem s : items) if (s.kind == Kind.TODO && s.status == Status.OPEN) n++;
        return n;
    }
}
