package com.fyporbit.app.ui.notice;

import android.content.Context;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small helpers that turn an action into notices for the right people. Never blocks the action. */
public final class Notify {

    private Notify() {
    }

    public static void members(Context c, @Nullable User sender, @Nullable Group g, String title, String body) {
        if (sender == null || g == null) return;
        ServiceLocator.get(c).noticeRepository().send(sender, g, g.getMemberUids(), title, body);
    }

    public static void supervisor(Context c, @Nullable User sender, @Nullable Group g, String title, String body) {
        if (sender == null || g == null || !g.hasSupervisor()) return;
        ServiceLocator.get(c).noticeRepository().send(sender, g, Collections.singletonList(g.getSupervisorUid()),
                title, body);
    }

    public static void person(Context c, @Nullable User sender, @Nullable Group g, @Nullable String uid, String title,
                              String body) {
        if (sender == null || g == null || uid == null) return;
        ServiceLocator.get(c).noticeRepository().send(sender, g, Collections.singletonList(uid), title, body);
    }

    /** When only the group id is known: read the group once, then notify its members. */
    public static void membersOf(Context c, @Nullable User sender, String groupId, String title, String body) {
        if (sender == null) return;
        Context app = c.getApplicationContext();
        final Subscription[] sub = new Subscription[1];
        sub[0] = ServiceLocator.get(app).groupRepository().observeGroup(groupId, new Callback<Group>() {
            @Override
            public void onSuccess(Group g) {
                if (sub[0] != null) sub[0].cancel();
                members(app, sender, g, title, body);
            }

            @Override
            public void onError(AppError error) {
                if (sub[0] != null) sub[0].cancel();
            }
        });
    }

    static List<String> list(String... uids) {
        List<String> out = new ArrayList<>();
        Collections.addAll(out, uids);
        return out;
    }
}
