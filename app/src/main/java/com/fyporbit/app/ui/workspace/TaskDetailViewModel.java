package com.fyporbit.app.ui.workspace;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.validation.TaskValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.WorkspaceRepository;
import com.fyporbit.app.ui.common.ActionState;

import java.io.File;
import java.util.UUID;

/** One task: live state, student progress actions and supervisor review, with retry-safe evidence upload. */
public class TaskDetailViewModel extends AndroidViewModel {

    private final WorkspaceRepository workspace;
    private final MutableLiveData<Task> task = new MutableLiveData<>(null);
    private final MutableLiveData<Group> group = new MutableLiveData<>(null);
    private final MutableLiveData<String> loadError = new MutableLiveData<>(null);
    private final MutableLiveData<ActionState> action = new MutableLiveData<>(ActionState.idle());
    private final MutableLiveData<WorkspaceRepository.Evidence> evidence = new MutableLiveData<>(null);
    private final MutableLiveData<File> openedFile = new MutableLiveData<>(null);

    private Subscription taskSub = Subscription.NONE;
    private Subscription groupSub = Subscription.NONE;
    private String requestId = UUID.randomUUID().toString();
    private String groupId;
    private String taskId;
    @Nullable private User user;

    public TaskDetailViewModel(@NonNull Application app) {
        super(app);
        workspace = ServiceLocator.get(app).workspaceRepository();
    }

    public LiveData<Task> getTask() {
        return task;
    }

    public LiveData<Group> getGroup() {
        return group;
    }

    public LiveData<String> getLoadError() {
        return loadError;
    }

    public LiveData<ActionState> getAction() {
        return action;
    }

    public LiveData<WorkspaceRepository.Evidence> getEvidence() {
        return evidence;
    }

    public LiveData<File> getOpenedFile() {
        return openedFile;
    }

    public void start(User me, String gid, String tid) {
        if (user != null) return;
        user = me;
        groupId = gid;
        taskId = tid;
        groupSub = ServiceLocator.get(getApplication()).groupRepository().observeGroup(gid, new Callback<Group>() {
            @Override
            public void onSuccess(Group g) {
                group.setValue(g);
            }

            @Override
            public void onError(AppError e) {
                loadError.setValue(e.getMessage());
            }
        });
        taskSub = workspace.observeTask(gid, tid, new Callback<Task>() {
            @Override
            public void onSuccess(Task t) {
                loadError.setValue(null);
                task.setValue(t);
            }

            @Override
            public void onError(AppError e) {
                loadError.setValue(e.getMessage());
            }
        });
    }

    public boolean isMember() {
        Group g = group.getValue();
        return g != null && user != null && g.isMember(user.getUid());
    }

    public boolean isSupervisor() {
        Group g = group.getValue();
        return g != null && user != null && user.getUid().equals(g.getSupervisorUid());
    }

    public void setEvidence(@Nullable WorkspaceRepository.Evidence e) {
        evidence.setValue(e);
    }

    public void rejectEvidence(String reason) {
        evidence.setValue(null);
        action.setValue(ActionState.invalid(reason));
    }

    public void startWork() {
        if (busy()) return;
        action.setValue(ActionState.running("Starting…"));
        workspace.startTask(groupId, taskId, done("Marked as in progress."));
    }

    public void submit(@Nullable String note) {
        if (busy()) return;
        WorkspaceRepository.Evidence e = evidence.getValue();
        Task t = task.getValue();
        boolean hasFile = e != null || (t != null && t.hasEvidenceFile());
        ValidationResult v = TaskValidator.validateSubmission(note, hasFile);
        if (!v.isValid()) {
            action.setValue(ActionState.invalid(v));
            return;
        }
        action.setValue(ActionState.running(e == null ? "Submitting…" : "Uploading evidence…"));
        workspace.submitTask(groupId, taskId, note, e, requestId, new Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                requestId = UUID.randomUUID().toString();
                evidence.setValue(null);
                Task done = task.getValue();
                com.fyporbit.app.ui.notice.Notify.supervisor(getApplication(), user, group.getValue(),
                        "Submitted: " + (done == null ? "a task" : done.getTitle()),
                        (user == null ? "A member" : user.getName()) + " sent work for review.");
                action.setValue(ActionState.success("Submitted for supervisor review."));
            }

            @Override
            public void onError(AppError err) {
                action.setValue(ActionState.error(err));
            }
        });
    }

    public void review(TaskStatus outcome, @Nullable String remark) {
        if (busy() || user == null) return;
        ValidationResult v = TaskValidator.validateText(outcome == TaskStatus.NEEDS_CHANGES, remark, 1000);
        if (!v.isValid()) {
            action.setValue(ActionState.invalid(v));
            return;
        }
        action.setValue(ActionState.running("Saving review…"));
        Task reviewed = task.getValue();
        Callback<Void> after = done(outcome == TaskStatus.APPROVED ? "Task approved." : "Changes requested.");
        workspace.reviewTask(user, groupId, taskId, outcome, remark == null ? "" : remark, new Callback<Void>() {
            @Override
            public void onSuccess(Void v) {
                if (reviewed != null) {
                    com.fyporbit.app.ui.notice.Notify.person(getApplication(), user, group.getValue(), reviewed.getAssigneeUid(),
                            (outcome == TaskStatus.APPROVED ? "Approved: " : "Changes requested: ") + reviewed.getTitle(),
                            remark == null || remark.trim().isEmpty() ? "By " + user.getName() : remark.trim());
                }
                after.onSuccess(v);
            }

            @Override
            public void onError(AppError e) {
                after.onError(e);
            }
        });
    }

    public void delete() {
        if (busy()) return;
        action.setValue(ActionState.running("Deleting…"));
        workspace.deleteOpenTask(groupId, taskId, done("Task deleted."));
    }

    public void openEvidence(File cacheDir) {
        Task t = task.getValue();
        if (t == null || !t.hasEvidenceFile()) return;
        String path = t.getEvidencePath();
        File target = new File(new File(cacheDir, "pdf"), path.replace('/', '_'));
        action.setValue(ActionState.running("Downloading evidence…"));
        workspace.downloadEvidence(path, target, new Callback<File>() {
            @Override
            public void onSuccess(File f) {
                action.setValue(ActionState.idle());
                openedFile.setValue(f);
            }

            @Override
            public void onError(AppError err) {
                action.setValue(ActionState.error(err));
            }
        });
    }

    public void consumeOpenedFile() {
        openedFile.setValue(null);
    }

    public void consumeAction() {
        action.setValue(ActionState.idle());
    }

    private boolean busy() {
        ActionState a = action.getValue();
        return a != null && a.isRunning();
    }

    private Callback<Void> done(String message) {
        return new Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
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
        taskSub.cancel();
        groupSub.cancel();
    }
}
