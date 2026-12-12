package com.fyporbit.app.data.repository;

import android.net.Uri;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.model.WeeklyRemark;

import java.io.File;
import java.util.List;

/** P3 group workspace: tasks with evidence, supervisor milestones and weekly remarks. */
public interface WorkspaceRepository {

    /** An evidence file chosen by the student, already checked against TaskValidator.checkEvidence. */
    final class Evidence {
        public final Uri uri;
        public final String fileName;
        public final String mimeType;
        public final long sizeBytes;

        public Evidence(Uri uri, String fileName, String mimeType, long sizeBytes) {
            this.uri = uri;
            this.fileName = fileName;
            this.mimeType = mimeType;
            this.sizeBytes = sizeBytes;
        }
    }

    Subscription observeTasks(String groupId, Callback<List<Task>> callback);

    Subscription observeTask(String groupId, String taskId, Callback<Task> callback);

    Subscription observeMilestones(String groupId, Callback<List<Milestone>> callback);

    Subscription observeRemarks(String groupId, Callback<List<WeeklyRemark>> callback);

    void createTask(User creator, String groupId, String title, String description, String assigneeUid,
                    String assigneeName, long dueAtMillis, Callback<String> callback);

    /** Student: OPEN/NEEDS_CHANGES → IN_PROGRESS. Refused if the task changed meanwhile. */
    void startTask(String groupId, String taskId, Callback<Void> callback);

    /** Student: upload optional evidence, then move to SUBMITTED in a transaction. */
    void submitTask(String groupId, String taskId, @Nullable String note, @Nullable Evidence evidence,
                    String requestId, Callback<Void> callback);

    /** Supervisor: SUBMITTED → APPROVED or NEEDS_CHANGES. */
    void reviewTask(User supervisor, String groupId, String taskId, TaskStatus outcome, String remark,
                    Callback<Void> callback);

    /** Creator or supervisor fixes title, description or assignee (deadlines move via extensions). */
    void editTask(String groupId, String taskId, String title, String description, String assigneeUid,
                  String assigneeName, Callback<Void> callback);

    void deleteOpenTask(String groupId, String taskId, Callback<Void> callback);

    void addMilestone(User supervisor, String groupId, String title, long dueAtMillis, Callback<Void> callback);

    void setMilestoneDone(String groupId, String milestoneId, boolean done, Callback<Void> callback);

    void addWeeklyRemark(User supervisor, String groupId, String text, Callback<Void> callback);

    void downloadEvidence(String storagePath, File target, Callback<File> callback);
}
