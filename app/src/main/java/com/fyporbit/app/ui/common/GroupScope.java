package com.fyporbit.app.ui.common;

import android.content.Context;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;

/**
 * Screens like Chat and Meetings work on one group. Staff open them with a group id; a student opens
 * them from the dashboard without one, so their own group is looked up (live).
 */
public final class GroupScope {

    public interface Listener {
        void onGroup(Group group);

        void onNoGroup(String message);
    }

    private GroupScope() {
    }

    public static Subscription resolve(Context c, User me, @Nullable String groupId, Listener listener) {
        ServiceLocator sl = ServiceLocator.get(c);
        Callback<Group> cb = new Callback<Group>() {
            @Override
            public void onSuccess(@Nullable Group g) {
                if (g == null) listener.onNoGroup("Create or join a group first (Group & Proposal).");
                else listener.onGroup(g);
            }

            @Override
            public void onError(AppError e) {
                listener.onNoGroup(e.getMessage());
            }
        };
        if (groupId != null) return sl.groupRepository().observeGroup(groupId, cb);
        if (me.getRole() == Role.STUDENT) return sl.groupRepository().observeMyGroup(me.getUid(), cb);
        listener.onNoGroup("Open a group from Assigned groups first.");
        return Subscription.NONE;
    }
}
