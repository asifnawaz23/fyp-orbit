package com.fyporbit.app.ui.supervisor;

import android.view.LayoutInflater;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.ProgressStats;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.HeaderBarChartBinding;
import com.fyporbit.app.ui.chart.ChartSegment;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.proposal.ProposalDetailActivity;
import com.fyporbit.app.ui.workspace.WorkspaceActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Supervisor overview: live bar chart comparing "% approved tasks" across assigned groups, and one row
 * per group with late work and items waiting for review. Tap a group to open its workspace.
 */
public class SupervisedGroupsActivity extends RecordListActivity {

    private Subscription groupSub = Subscription.NONE;
    private final Map<String, Subscription> taskSubs = new HashMap<>();
    private final Map<String, List<Task>> tasksByGroup = new HashMap<>();
    private final List<Group> groups = new ArrayList<>();
    private HeaderBarChartBinding header;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.SUPERVISOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.supervised_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.supervised_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.supervised_empty);
    }

    @Override
    protected void startLoading() {
        User me = currentUser();
        if (me == null) return;
        header = HeaderBarChartBinding.inflate(LayoutInflater.from(this));
        header.chartTitle.setText(R.string.compare_title);
        setHeader(header.getRoot());

        groupSub = ServiceLocator.get(this).groupRepository().observeSupervisedGroups(me.getUid(), new Callback<List<Group>>() {
            @Override
            public void onSuccess(List<Group> list) {
                groups.clear();
                groups.addAll(list);
                syncTaskListeners();
                rebuild();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        });
    }

    /** One live task listener per assigned group; removed when a group is reassigned away. */
    private void syncTaskListeners() {
        List<String> ids = new ArrayList<>();
        for (Group g : groups) ids.add(g.getId());
        for (String old : new ArrayList<>(taskSubs.keySet())) {
            if (!ids.contains(old)) {
                taskSubs.remove(old).cancel();
                tasksByGroup.remove(old);
            }
        }
        for (String gid : ids) {
            if (taskSubs.containsKey(gid)) continue;
            taskSubs.put(gid, ServiceLocator.get(this).workspaceRepository().observeTasks(gid, new Callback<List<Task>>() {
                @Override
                public void onSuccess(List<Task> list) {
                    tasksByGroup.put(gid, list);
                    rebuild();
                }

                @Override
                public void onError(AppError error) {
                    showError(error.getMessage());
                }
            }));
        }
    }

    private void rebuild() {
        long now = System.currentTimeMillis();
        List<RecordItem> items = new ArrayList<>();
        List<ChartSegment> bars = new ArrayList<>();
        for (Group g : groups) {
            List<Task> t = tasksByGroup.containsKey(g.getId()) ? tasksByGroup.get(g.getId()) : new ArrayList<>();
            ProgressStats s = ProgressStats.of(t, Collections.emptyList(), now);
            int toReview = s.count(TaskStatus.SUBMITTED);
            String barText = s.hasTasks() ? s.approvedPercent() + "%  ·  " + s.getLateTasks() + " late" : "No tasks yet";
            bars.add(new ChartSegment(g.getName(), s.approvedPercent(), getColor(R.color.orbit_cyan), barText));
            String meta = s.hasTasks()
                    ? s.getApprovedTasks() + " of " + s.getTotalTasks() + " tasks approved  ·  "
                      + getResources().getQuantityString(R.plurals.late_tasks, s.getLateTasks(), s.getLateTasks())
                    : "No tasks yet";
            String status = !s.hasTasks() ? "Not started" : toReview > 0 ? toReview + " to review"
                    : s.getLateTasks() > 0 ? "Late work" : "On track";
            int color = !s.hasTasks() ? R.color.text_muted : toReview > 0 ? R.color.orbit_cyan
                    : s.getLateTasks() > 0 ? R.color.status_error : R.color.status_success;
            items.add(new RecordItem(g.getId(), g.getName(), String.join(", ", g.describeMembers()), meta, status,
                    color, getString(R.string.action_open_proposal), true));
        }
        if (header != null) header.barChart.setData(bars, getString(R.string.supervised_empty));
        showItems(items);
    }

    @Override
    public void onOpen(RecordItem item) {
        startActivity(WorkspaceActivity.intent(this, item.id));
    }

    @Override
    public void onAction(RecordItem item) {
        startActivity(ProposalDetailActivity.intent(this, item.id));
    }

    @Override
    protected void onDestroy() {
        groupSub.cancel();
        for (Subscription s : taskSubs.values()) s.cancel();
        super.onDestroy();
    }
}
