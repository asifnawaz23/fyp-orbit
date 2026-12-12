package com.fyporbit.app.data.repository;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.DomainException;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.validation.TaskValidator;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.model.WeeklyRemark;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageMetadata;

import java.io.File;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Firestore + Storage implementation.
 * Paths: groups/{gid}/tasks/{tid}, groups/{gid}/milestones/{mid}, groups/{gid}/remarks/{rid},
 * evidence bytes at groups/{gid}/tasks/{tid}/{requestId}.{pdf|png|jpg}.
 */
public class FirestoreWorkspaceRepository implements WorkspaceRepository {

    private final FirebaseFirestore db;
    private final FirebaseStorage storage;

    public FirestoreWorkspaceRepository(FirebaseFirestore db, FirebaseStorage storage) {
        this.db = db;
        this.storage = storage;
    }

    private CollectionReference tasks(String gid) {
        return db.collection("groups").document(gid).collection("tasks");
    }

    // ---------------- live reads ----------------

    @Override
    public Subscription observeTasks(String groupId, Callback<List<Task>> callback) {
        ListenerRegistration reg = tasks(groupId).orderBy("dueAt", Query.Direction.ASCENDING)
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<Task> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(Task.fromMap(d.getId(), d.getData()));
                    }
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    @Override
    public Subscription observeTask(String groupId, String taskId, Callback<Task> callback) {
        ListenerRegistration reg = tasks(groupId).document(taskId).addSnapshotListener((d, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
            } else if (d == null || !d.exists() || d.getData() == null) {
                callback.onError(new AppError(AppError.Kind.NOT_FOUND, "This task was removed."));
            } else {
                callback.onSuccess(Task.fromMap(d.getId(), d.getData()));
            }
        });
        return reg::remove;
    }

    @Override
    public Subscription observeMilestones(String groupId, Callback<List<Milestone>> callback) {
        ListenerRegistration reg = db.collection("groups").document(groupId).collection("milestones")
                .orderBy("dueAt", Query.Direction.ASCENDING)
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<Milestone> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(Milestone.fromMap(d.getId(), d.getData()));
                    }
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    @Override
    public Subscription observeRemarks(String groupId, Callback<List<WeeklyRemark>> callback) {
        ListenerRegistration reg = db.collection("groups").document(groupId).collection("remarks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<WeeklyRemark> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(WeeklyRemark.fromMap(d.getId(), d.getData()));
                    }
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    // ---------------- tasks ----------------

    @Override
    public void createTask(User creator, String groupId, String title, String description, String assigneeUid,
                           String assigneeName, long dueAtMillis, Callback<String> callback) {
        DocumentReference ref = tasks(groupId).document();
        Map<String, Object> t = new HashMap<>();
        t.put("title", title.trim());
        t.put("description", description == null ? "" : description.trim());
        t.put("assigneeUid", assigneeUid);
        t.put("assigneeName", assigneeName);
        t.put("dueAt", new Timestamp(new Date(dueAtMillis)));
        t.put("status", TaskStatus.OPEN.getStoredValue());
        t.put("evidencePath", null);
        t.put("evidenceName", null);
        t.put("evidenceNote", null);
        t.put("createdBy", creator.getUid());
        t.put("createdByName", creator.getName());
        t.put("reviewedBy", null);
        t.put("reviewerName", null);
        t.put("reviewRemark", null);
        t.put("reviewedAt", null);
        t.put("createdAt", FieldValue.serverTimestamp());
        t.put("updatedAt", FieldValue.serverTimestamp());
        ref.set(t).addOnSuccessListener(u -> callback.onSuccess(ref.getId()))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void startTask(String groupId, String taskId, Callback<Void> callback) {
        moveTask(groupId, taskId, TaskStatus.IN_PROGRESS, null, null, null, callback);
    }

    @Override
    public void submitTask(String groupId, String taskId, @Nullable String note, @Nullable Evidence evidence,
                           String requestId, Callback<Void> callback) {
        String cleanNote = note == null || note.trim().isEmpty() ? null : note.trim();
        if (evidence == null) {
            moveTask(groupId, taskId, TaskStatus.SUBMITTED, cleanNote, null, null, callback);
            return;
        }
        // Upload first; if it fails nothing in Firestore points at a missing file. Same requestId on retry.
        String path = "groups/" + groupId + "/tasks/" + taskId + "/" + requestId + "."
                + TaskValidator.extensionFor(evidence.mimeType);
        StorageMetadata meta = new StorageMetadata.Builder().setContentType(evidence.mimeType).build();
        storage.getReference(path).putFile(evidence.uri, meta)
                .addOnSuccessListener(s -> moveTask(groupId, taskId, TaskStatus.SUBMITTED, cleanNote, path,
                        evidence.fileName, callback))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    /** Student-side status change inside a transaction, so a stale screen cannot skip a state. */
    private void moveTask(String gid, String tid, TaskStatus next, @Nullable String note,
                          @Nullable String evidencePath, @Nullable String evidenceName, Callback<Void> callback) {
        DocumentReference ref = tasks(gid).document(tid);
        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(ref);
            if (!snap.exists() || snap.getData() == null) {
                throw new DomainException(AppError.Kind.NOT_FOUND, "This task was removed.");
            }
            Task current = Task.fromMap(tid, snap.getData());
            if (current.getStatus() == next) return null; // retry of a change that already happened
            if (!current.getStatus().studentCanMoveTo(next)) {
                throw new DomainException(AppError.Kind.CONFLICT, "This task is now \""
                        + current.getStatus().getLabel() + "\" and cannot move to \"" + next.getLabel() + "\".");
            }
            Map<String, Object> u = new HashMap<>();
            u.put("status", next.getStoredValue());
            u.put("updatedAt", FieldValue.serverTimestamp());
            if (next == TaskStatus.SUBMITTED) {
                u.put("evidenceNote", note);
                if (evidencePath != null) {
                    u.put("evidencePath", evidencePath);
                    u.put("evidenceName", evidenceName);
                }
            }
            tx.update(ref, u);
            return null;
        }).addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void reviewTask(User supervisor, String groupId, String taskId, TaskStatus outcome, String remark,
                           Callback<Void> callback) {
        if (outcome != TaskStatus.APPROVED && outcome != TaskStatus.NEEDS_CHANGES) {
            callback.onError(new AppError(AppError.Kind.VALIDATION, "A review either approves or asks for changes."));
            return;
        }
        DocumentReference ref = tasks(groupId).document(taskId);
        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(ref);
            if (!snap.exists() || snap.getData() == null) {
                throw new DomainException(AppError.Kind.NOT_FOUND, "This task was removed.");
            }
            Task current = Task.fromMap(taskId, snap.getData());
            if (current.getStatus() == outcome) return null; // retry
            if (!current.getStatus().supervisorCanReview()) {
                throw new DomainException(AppError.Kind.CONFLICT,
                        "Only submitted work can be reviewed. It is now \"" + current.getStatus().getLabel() + "\".");
            }
            Map<String, Object> u = new HashMap<>();
            u.put("status", outcome.getStoredValue());
            u.put("reviewedBy", supervisor.getUid());
            u.put("reviewerName", supervisor.getName());
            u.put("reviewRemark", remark == null ? "" : remark.trim());
            u.put("reviewedAt", FieldValue.serverTimestamp());
            u.put("updatedAt", FieldValue.serverTimestamp());
            tx.update(ref, u);
            return null;
        }).addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void editTask(String groupId, String taskId, String title, String description, String assigneeUid,
                         String assigneeName, Callback<Void> callback) {
        Map<String, Object> u = new HashMap<>();
        u.put("title", title.trim());
        u.put("description", description.trim());
        u.put("assigneeUid", assigneeUid);
        u.put("assigneeName", assigneeName);
        u.put("updatedAt", FieldValue.serverTimestamp());
        tasks(groupId).document(taskId).update(u)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void deleteOpenTask(String groupId, String taskId, Callback<Void> callback) {
        tasks(groupId).document(taskId).delete()
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    // ---------------- milestones and remarks ----------------

    @Override
    public void addMilestone(User supervisor, String groupId, String title, long dueAtMillis, Callback<Void> callback) {
        Map<String, Object> m = new HashMap<>();
        m.put("title", title.trim());
        m.put("dueAt", new Timestamp(new Date(dueAtMillis)));
        m.put("status", "pending");
        m.put("completedAt", null);
        m.put("createdBy", supervisor.getUid());
        m.put("createdAt", FieldValue.serverTimestamp());
        db.collection("groups").document(groupId).collection("milestones").add(m)
                .addOnSuccessListener(r -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void setMilestoneDone(String groupId, String milestoneId, boolean done, Callback<Void> callback) {
        Map<String, Object> u = new HashMap<>();
        u.put("status", done ? "done" : "pending");
        u.put("completedAt", done ? FieldValue.serverTimestamp() : null);
        db.collection("groups").document(groupId).collection("milestones").document(milestoneId).update(u)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void addWeeklyRemark(User supervisor, String groupId, String text, Callback<Void> callback) {
        Map<String, Object> r = new HashMap<>();
        r.put("week", WeeklyRemark.weekLabel(System.currentTimeMillis()));
        r.put("text", text.trim());
        r.put("authorUid", supervisor.getUid());
        r.put("authorName", supervisor.getName());
        r.put("createdAt", FieldValue.serverTimestamp());
        db.collection("groups").document(groupId).collection("remarks").add(r)
                .addOnSuccessListener(x -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void downloadEvidence(String storagePath, File target, Callback<File> callback) {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            callback.onError(new AppError(AppError.Kind.UNKNOWN, "Could not prepare a place to open the file."));
            return;
        }
        storage.getReference(storagePath).getFile(target)
                .addOnSuccessListener(t -> callback.onSuccess(target))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }
}
