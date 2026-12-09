package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.support.SupportPolicy;
import com.fyporbit.app.data.model.SupportItem;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.User;

import java.util.List;

/** Help Desk: groups/{gid}/support/{sid} (stuck, extension requests, remark to-dos). */
public interface SupportRepository {

    Subscription observe(String groupId, Callback<List<SupportItem>> callback);

    /** Student: "I'm stuck". */
    void raiseStuck(User student, String groupId, String text, Callback<Void> callback);

    /** Student: ask for more time on one task. */
    void requestExtension(User student, String groupId, Task task, long requestedDueMillis, String reason,
                          Callback<Void> callback);

    /** Supervisor: a remark that stays on the group's to-do list until verified. */
    void addTodo(User supervisor, String groupId, String text, Callback<Void> callback);

    /**
     * Moves an item on in a transaction, so a stale screen (or a double tap) cannot act twice.
     * Approving an extension moves the task's deadline in the same transaction.
     */
    void act(User actor, String groupId, String itemId, SupportPolicy.Action action, String note,
             Callback<Void> callback);
}
