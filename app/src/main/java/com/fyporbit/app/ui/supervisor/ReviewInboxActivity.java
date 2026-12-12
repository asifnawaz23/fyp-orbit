package com.fyporbit.app.ui.supervisor;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.analytics.ReviewInbox;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.common.DueDates;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.workspace.TaskDetailActivity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Supervisor inbox across every assigned group: "To review" (oldest first) or "Late work". */
public class ReviewInboxActivity extends RecordListActivity {

    private static final String EXTRA_MODE = "mode";

    private ReviewInbox.Mode mode = ReviewInbox.Mode.TO_REVIEW;
    private Subscription groupSub = Subscription.NONE;
    private final Map<String, Subscription> taskSubs = new HashMap<>();
    private final Map<String, List<Task>> tasksByGroup = new HashMap<>();
    private final List<Group> groups = new ArrayList<>();
    private final Map<String, String> groupOfTask = new HashMap<>();

    public static Intent intent(Context c, ReviewInbox.Mode mode) {
        return new Intent(c, ReviewInboxActivity.class).putExtra(EXTRA_MODE, mode.name());
    }

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return EnumSet.of(Role.SUPERVISOR);
    }

    private ReviewInbox.Mode mode() {
        String m = getIntent().getStringExtra(EXTRA_MODE);
        return ReviewInbox.Mode.LATE.name().equals(m) ? ReviewInbox.Mode.LATE : ReviewInbox.Mode.TO_REVIEW;
    }

    @Override
    protected String screenTitle() {
        return getString(mode() == ReviewInbox.Mode.LATE ? R.string.inbox_late_title : R.string.inbox_title);
    }

    @Override
    protected String screenIntro() {
        return getString(mode() == ReviewInbox.Mode.LATE ? R.string.inbox_late_intro : R.string.inbox_intro);
    }

    @Override
    protected String emptyText() {
        return getString(mode() == ReviewInbox.Mode.LATE ? R.string.inbox_late_empty : R.string.inbox_empty);
    }

    @Override
    protected void startLoading() {
        mode = mode();
        User me = currentUser();
        if (me == null) return;
        groupSub = ServiceLocator.get(this).groupRepository().observeSupervisedGroups(me.getUid(), new Callback<List<Group>>() {
            @Override
            public void onSuccess(List<Group> list) {
                groups.clear();
                groups.addAll(list);
                for (Group g : list) {
                    if (taskSubs.containsKey(g.getId())) continue;
                    String gid = g.getId();
                    taskSubs.put(gid, ServiceLocator.get(ReviewInboxActivity.this).workspaceRepository()
                            .observeTasks(gid, new Callback<List<Task>>() {
                                @Override
                                public void onSuccess(List<Task> tasks) {
                                    tasksByGroup.put(gid, tasks);
                                    rebuild();
                                }

                                @Override
                                public void onError(AppError error) {
                                    showError(error.getMessage());
                                }
                            }));
                }
                rebuild();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        });
    }

    private void rebuild() {
        long now = System.currentTimeMillis();
        List<RecordItem> items = new ArrayList<>();
        groupOfTask.clear();
        for (ReviewInbox.Entry e : ReviewInbox.build(groups, tasksByGroup, mode, now)) {
            groupOfTask.put(e.task.getId(), e.group.getId());
            boolean late = mode == ReviewInbox.Mode.LATE;
            String age = e.days == 0 ? getString(R.string.inbox_today)
                    : getString(late ? R.string.inbox_days_late : R.string.inbox_days_waiting, e.days);
            items.add(new RecordItem(e.task.getId(), e.task.getTitle(),
                    e.group.getName() + " · " + e.task.getAssigneeName(),
                    getString(R.string.inbox_due, DueDates.format(e.task.getDueAtMillis())), age,
                    late || e.days >= 3 ? R.color.status_error : R.color.orbit_amber,
                    getString(R.string.inbox_open), true));
        }
        showItems(items);
    }

    @Override
    public void onOpen(RecordItem item) {
        String gid = groupOfTask.get(item.id);
        if (gid != null) startActivity(TaskDetailActivity.intent(this, gid, item.id));
    }

    @Override
    public void onAction(RecordItem item) {
        onOpen(item);
    }

    @Override
    protected void onDestroy() {
        groupSub.cancel();
        for (Subscription s : taskSubs.values()) s.cancel();
        super.onDestroy();
    }
}
