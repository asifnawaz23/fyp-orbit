package com.fyporbit.app.ui.workspace;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.validation.TaskValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.ProgressStats;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.model.WeeklyRemark;
import com.fyporbit.app.data.repository.GroupRepository;
import com.fyporbit.app.data.repository.WorkspaceRepository;
import com.fyporbit.app.ui.common.ActionState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Live workspace of one group. Every list is a Firestore listener, so when the supervisor approves
 * a task on another phone the donut chart here updates by itself.
 */
public class WorkspaceViewModel extends AndroidViewModel {

    /** Task list filters shown as chips. */
    public enum Filter { ALL, MINE, LATE, TO_REVIEW }

    private final GroupRepository groups;
    private final WorkspaceRepository workspace;

    private final MutableLiveData<Group> group = new MutableLiveData<>(null);
    private final MutableLiveData<List<Task>> tasks = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Milestone>> milestones = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<WeeklyRemark>> remarks = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Filter> filter = new MutableLiveData<>(Filter.ALL);
    private final MediatorLiveData<ProgressStats> stats = new MediatorLiveData<>();
    private final MediatorLiveData<List<Task>> visibleTasks = new MediatorLiveData<>();
    private final MutableLiveData<String> loadError = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> noGroup = new MutableLiveData<>(false);
    private final MutableLiveData<ActionState> action = new MutableLiveData<>(ActionState.idle());

    private final List<Subscription> subs = new ArrayList<>();
    private Subscription groupSub = Subscription.NONE;
    @Nullable private String watchedGroupId;
    @Nullable private User user;

    public WorkspaceViewModel(@NonNull Application app) {
        super(app);
        ServiceLocator sl = ServiceLocator.get(app);
        groups = sl.groupRepository();
        workspace = sl.workspaceRepository();
        stats.addSource(tasks, t -> recompute());
        stats.addSource(milestones, m -> recompute());
        visibleTasks.addSource(tasks, t -> refilter());
        visibleTasks.addSource(filter, f -> refilter());
    }

    // ---------- exposed state ----------
    public LiveData<Group> getGroup() {
        return group;
    }

    /** Every task of the group (unfiltered): feeds the fair-share contribution meter. */
    public LiveData<List<Task>> getAllTasks() {
        return tasks;
    }

    public LiveData<ProgressStats> getStats() {
        return stats;
    }

    public LiveData<List<Task>> getVisibleTasks() {
        return visibleTasks;
    }

    public LiveData<List<Milestone>> getMilestones() {
        return milestones;
    }

    public LiveData<List<WeeklyRemark>> getRemarks() {
        return remarks;
    }

    public LiveData<Filter> getFilter() {
        return filter;
    }

    public LiveData<String> getLoadError() {
        return loadError;
    }

    public LiveData<Boolean> getNoGroup() {
        return noGroup;
    }

    public LiveData<ActionState> getAction() {
        return action;
    }

    public void setFilter(Filter f) {
        filter.setValue(f);
    }

    /** groupId may be null for a student: their own group is found automatically. */
    public void start(User me, @Nullable String groupId) {
        if (user != null) return;
        user = me;
        Callback<Group> onGroup = new Callback<Group>() {
            @Override
            public void onSuccess(@Nullable Group g) {
                loadError.setValue(null);
                noGroup.setValue(g == null);
                group.setValue(g);
                watch(g == null ? null : g.getId());
            }

            @Override
            public void onError(AppError e) {
                loadError.setValue(e.getMessage());
            }
        };
        if (groupId != null) {
            groupSub = groups.observeGroup(groupId, onGroup);
        } else if (me.getRole() == Role.STUDENT) {
            groupSub = groups.observeMyGroup(me.getUid(), onGroup);
        } else {
            loadError.setValue("No group was selected.");
        }
    }

    private void watch(@Nullable String gid) {
        if (gid != null && gid.equals(watchedGroupId)) return;
        for (Subscription s : subs) s.cancel();
        subs.clear();
        watchedGroupId = gid;
        if (gid == null) return;
        subs.add(workspace.observeTasks(gid, listInto(tasks)));
        subs.add(workspace.observeMilestones(gid, listInto(milestones)));
        subs.add(workspace.observeRemarks(gid, listInto(remarks)));
    }

    private <T> Callback<List<T>> listInto(MutableLiveData<List<T>> target) {
        return new Callback<List<T>>() {
            @Override
            public void onSuccess(List<T> value) {
                target.setValue(value);
            }

            @Override
            public void onError(AppError e) {
                loadError.setValue(e.getMessage());
            }
        };
    }

    private void recompute() {
        List<Task> t = tasks.getValue();
        List<Milestone> m = milestones.getValue();
        stats.setValue(ProgressStats.of(t == null ? Collections.emptyList() : t,
                m == null ? Collections.emptyList() : m, System.currentTimeMillis()));
    }

    private void refilter() {
        List<Task> all = tasks.getValue();
        Filter f = filter.getValue();
        List<Task> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        if (all != null) {
            for (Task t : all) {
                boolean keep;
                switch (f == null ? Filter.ALL : f) {
                    case MINE:
                        keep = user != null && t.isAssignedTo(user.getUid());
                        break;
                    case LATE:
                        keep = t.isLate(now);
                        break;
                    case TO_REVIEW:
                        keep = t.getStatus() == TaskStatus.SUBMITTED;
                        break;
                    default:
                        keep = true;
                }
                if (keep) out.add(t);
            }
        }
        visibleTasks.setValue(out);
    }

    // ---------- who may do what (UI only; rules enforce on the server) ----------
    public boolean isMember() {
        Group g = group.getValue();
        return g != null && user != null && g.isMember(user.getUid());
    }

    public boolean isSupervisor() {
        Group g = group.getValue();
        return g != null && user != null && user.getUid().equals(g.getSupervisorUid());
    }

    // ---------- actions ----------
    public void createTask(String title, String description, @Nullable String assigneeUid, long dueAt) {
        Group g = group.getValue();
        if (g == null || user == null || busy()) return;
        ValidationResult v = TaskValidator.validateNewTask(title, assigneeUid, dueAt, System.currentTimeMillis());
        if (!v.isValid()) {
            action.setValue(ActionState.invalid(v));
            return;
        }
        String name = g.getMemberNames().containsKey(assigneeUid) ? g.getMemberNames().get(assigneeUid) : "Member";
        action.setValue(ActionState.running("Creating task…"));
        workspace.createTask(user, g.getId(), title, description, assigneeUid, name, dueAt, done("Task created."));
    }

    public void addMilestone(String title, long dueAt) {
        Group g = group.getValue();
        if (g == null || user == null || busy()) return;
        ValidationResult v = TaskValidator.validateNewTask(title, "-", dueAt, System.currentTimeMillis());
        if (!v.isValid()) {
            action.setValue(ActionState.invalid(v));
            return;
        }
        action.setValue(ActionState.running("Adding milestone…"));
        workspace.addMilestone(user, g.getId(), title, dueAt, done("Milestone added."));
    }

    public void toggleMilestone(Milestone m) {
        Group g = group.getValue();
        if (g == null || busy()) return;
        action.setValue(ActionState.running("Saving…"));
        workspace.setMilestoneDone(g.getId(), m.getId(), !m.isDone(),
                done(m.isDone() ? "Milestone reopened." : "Milestone completed."));
    }

    public void addRemark(String text) {
        Group g = group.getValue();
        if (g == null || user == null || busy()) return;
        ValidationResult v = TaskValidator.validateText(true, text, 2000);
        if (!v.isValid()) {
            action.setValue(ActionState.invalid(v));
            return;
        }
        action.setValue(ActionState.running("Saving remark…"));
        workspace.addWeeklyRemark(user, g.getId(), text, done("Weekly remark saved."));
    }

    public void consumeAction() {
        action.setValue(ActionState.idle());
    }

    private boolean busy() {
        ActionState a = action.getValue();
        return a != null && a.isRunning();
    }

    private <T> Callback<T> done(String message) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                action.setValue(ActionState.success(message));
            }

            @Override
            public void onError(AppError e) {
                action.setValue(ActionState.error(e));
            }
        };
    }

    @Override
    protected void onCleared() {
        groupSub.cancel();
        for (Subscription s : subs) s.cancel();
    }
}
