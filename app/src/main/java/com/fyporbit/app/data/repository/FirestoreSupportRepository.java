package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.DomainException;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.support.SupportPolicy;
import com.fyporbit.app.data.model.SupportItem;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.User;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FirestoreSupportRepository implements SupportRepository {

    private final FirebaseFirestore db;

    public FirestoreSupportRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private CollectionReference support(String gid) {
        return db.collection("groups").document(gid).collection("support");
    }

    @Override
    public Subscription observe(String groupId, Callback<List<SupportItem>> callback) {
        ListenerRegistration reg = support(groupId).orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<SupportItem> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(SupportItem.fromMap(d.getId(), d.getData()));
                    }
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    private Map<String, Object> base(User author, SupportItem.Kind kind, String text) {
        Map<String, Object> m = new HashMap<>();
        m.put("kind", kind.stored);
        m.put("status", SupportItem.Status.OPEN.stored);
        m.put("text", text.trim());
        m.put("createdBy", author.getUid());
        m.put("createdByName", author.getName());
        m.put("createdAt", FieldValue.serverTimestamp());
        m.put("updatedAt", FieldValue.serverTimestamp());
        return m;
    }

    private void create(String gid, Map<String, Object> data, Callback<Void> cb) {
        support(gid).add(data).addOnSuccessListener(r -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void raiseStuck(User student, String groupId, String text, Callback<Void> callback) {
        String bad = SupportPolicy.checkText(text);
        if (bad != null) {
            callback.onError(new AppError(AppError.Kind.VALIDATION, bad));
            return;
        }
        create(groupId, base(student, SupportItem.Kind.STUCK, text), callback);
    }

    @Override
    public void requestExtension(User student, String groupId, Task task, long requestedDueMillis, String reason,
                                 Callback<Void> callback) {
        String bad = SupportPolicy.checkText(reason);
        if (bad == null) bad = SupportPolicy.checkExtension(task.getDueAtMillis(), requestedDueMillis,
                System.currentTimeMillis());
        if (bad != null) {
            callback.onError(new AppError(AppError.Kind.VALIDATION, bad));
            return;
        }
        Map<String, Object> m = base(student, SupportItem.Kind.EXTENSION, reason);
        m.put("taskId", task.getId());
        m.put("taskTitle", task.getTitle());
        m.put("currentDue", new Timestamp(new Date(task.getDueAtMillis())));
        m.put("requestedDue", new Timestamp(new Date(requestedDueMillis)));
        create(groupId, m, callback);
    }

    @Override
    public void addTodo(User supervisor, String groupId, String text, Callback<Void> callback) {
        String bad = SupportPolicy.checkText(text);
        if (bad != null) {
            callback.onError(new AppError(AppError.Kind.VALIDATION, bad));
            return;
        }
        create(groupId, base(supervisor, SupportItem.Kind.TODO, text), callback);
    }

    @Override
    public void act(User actor, String groupId, String itemId, SupportPolicy.Action action, String note,
                    Callback<Void> callback) {
        String n = note == null ? "" : note.trim();
        if (action.needsNote && SupportPolicy.checkText(n) != null) {
            callback.onError(new AppError(AppError.Kind.VALIDATION, "Write a short note (" + SupportPolicy.TEXT_MIN
                    + "+ characters)"));
            return;
        }
        DocumentReference ref = support(groupId).document(itemId);
        DocumentReference groupRef = db.collection("groups").document(groupId);
        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(ref);
            DocumentSnapshot g = tx.get(groupRef);
            if (!snap.exists() || snap.getData() == null) {
                throw new DomainException(AppError.Kind.NOT_FOUND, "This item was removed.");
            }
            SupportItem item = SupportItem.fromMap(itemId, snap.getData());
            if (item.status == action.result) return null; // a retry of what already happened
            List<?> members = g.get("memberUids") instanceof List ? (List<?>) g.get("memberUids") : new ArrayList<>();
            boolean member = members.contains(actor.getUid());
            boolean supervisor = actor.getUid().equals(g.getString("supervisorUid"));
            if (!SupportPolicy.allowed(item, action, actor.getUid(), member, supervisor)) {
                throw new DomainException(AppError.Kind.CONFLICT, "This is now \"" + item.status.label
                        + "\". Refresh and try again.");
            }
            Map<String, Object> u = new HashMap<>();
            u.put("status", action.result.stored);
            u.put("updatedAt", FieldValue.serverTimestamp());
            if (action == SupportPolicy.Action.MARK_FIXED) {
                u.put("fixNote", n);
            } else if (supervisor) {
                u.put("reply", n);
                u.put("replyByName", actor.getName());
            }
            if (action.result.isClosed()) u.put("resolvedAt", FieldValue.serverTimestamp());
            if (action == SupportPolicy.Action.APPROVE && item.taskId != null) {
                DocumentReference task = groupRef.collection("tasks").document(item.taskId);
                DocumentSnapshot t = tx.get(task);
                if (!t.exists()) throw new DomainException(AppError.Kind.NOT_FOUND, "That task was removed.");
                Map<String, Object> tu = new HashMap<>();
                tu.put("dueAt", new Timestamp(new Date(item.requestedDueMillis)));
                tu.put("extensionId", itemId);
                tu.put("updatedAt", FieldValue.serverTimestamp());
                tx.update(task, tu);
            }
            tx.update(ref, u);
            return null;
        }).addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }
}
