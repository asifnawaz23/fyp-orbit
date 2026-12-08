package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.grading.GradeCalculator;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.PublishedResult;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Firestore implementation. Paths: defenses/{gid}, bookings/{slotKey}, gradeSheets/{gid}, results/{gid},
 * groups/{gid}/milestones/{mid}.score.
 */
public class FirestoreDefenseRepository implements DefenseRepository {

    private final FirebaseFirestore db;

    public FirestoreDefenseRepository(FirebaseFirestore db) {
        this.db = db;
    }

    // ---------------- schedule ----------------

    @Override
    public Subscription observeAllDefenses(Callback<List<Defense>> callback) {
        return listen(db.collection("defenses").orderBy("startsAt"), callback);
    }

    @Override
    public Subscription observeMyPanels(String uid, Callback<List<Defense>> callback) {
        return listen(db.collection("defenses").whereArrayContains("panelUids", uid), callback);
    }

    private Subscription listen(Query q, Callback<List<Defense>> callback) {
        ListenerRegistration reg = q.addSnapshotListener((snap, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
                return;
            }
            List<Defense> out = new ArrayList<>();
            if (snap != null) for (DocumentSnapshot d : snap.getDocuments()) {
                if (d.getData() != null) out.add(Defense.fromMap(d.getId(), d.getData()));
            }
            out.sort((a, b) -> Long.compare(a.getStartsAtMillis(), b.getStartsAtMillis()));
            callback.onSuccess(out);
        });
        return reg::remove;
    }

    @Override
    public Subscription observeDefense(String groupId, Callback<Defense> callback) {
        ListenerRegistration reg = db.collection("defenses").document(groupId).addSnapshotListener((d, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
                return;
            }
            callback.onSuccess(d == null || d.getData() == null ? null : Defense.fromMap(d.getId(), d.getData()));
        });
        return reg::remove;
    }

    @Override
    public void schedule(User coordinator, Defense d, Callback<Void> callback) {
        DocumentReference defenseRef = db.collection("defenses").document(d.getGroupId());
        List<DocumentReference> slots = new ArrayList<>();
        for (String key : d.getSlotKeys()) slots.add(db.collection("bookings").document(key));
        db.runTransaction(tx -> {
            if (tx.get(defenseRef).exists()) {
                throw new FirebaseFirestoreException(d.getGroupName() + " already has a defense. Cancel it first to reschedule.",
                        FirebaseFirestoreException.Code.ALREADY_EXISTS);
            }
            for (DocumentReference slot : slots) {
                if (tx.get(slot).exists()) throw new FirebaseFirestoreException(describeTaken(slot.getId(), d),
                        FirebaseFirestoreException.Code.ALREADY_EXISTS);
            }
            Map<String, Object> m = new HashMap<>();
            m.put("groupName", d.getGroupName());
            m.put("projectTitle", d.getProjectTitle());
            m.put("supervisorUid", d.getSupervisorUid().isEmpty() ? null : d.getSupervisorUid());
            m.put("startsAt", new Timestamp(new Date(d.getStartsAtMillis())));
            m.put("durationMinutes", d.getDurationMinutes());
            m.put("room", d.getRoom());
            m.put("panelUids", d.getPanelUids());
            m.put("panelNames", d.getPanelNames());
            m.put("slotKeys", d.getSlotKeys());
            m.put("createdBy", coordinator.getUid());
            m.put("createdAt", FieldValue.serverTimestamp());
            tx.set(defenseRef, m);
            for (DocumentReference slot : slots) {
                Map<String, Object> b = new HashMap<>();
                b.put("defenseId", d.getGroupId());
                b.put("createdAt", FieldValue.serverTimestamp());
                tx.set(slot, b);
            }
            return null;
        }).addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(conflictOr(e)));
    }

    /** "Dr. Usman Tariq is already on another panel at that time" / "Room Lab 2 is already booked…". */
    static String describeTaken(String key, Defense d) {
        if (key.startsWith("room_")) return "Room " + d.getRoom() + " is already booked at that time. Pick another room or time.";
        String rest = key.substring("staff_".length());
        String uid = rest.substring(0, rest.lastIndexOf('_'));
        return d.panelName(uid) + " is already on another panel at that time. Pick another member or time.";
    }

    private static AppError conflictOr(Exception e) {
        if (e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode() == FirebaseFirestoreException.Code.ALREADY_EXISTS) {
            return new AppError(AppError.Kind.CONFLICT, String.valueOf(e.getMessage()));
        }
        return FirebaseErrorMapper.map(e);
    }

    @Override
    public void cancel(Defense d, Callback<Void> callback) {
        WriteBatch b = db.batch();
        b.delete(db.collection("defenses").document(d.getGroupId()));
        for (String key : d.getSlotKeys()) b.delete(db.collection("bookings").document(key));
        b.commit().addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    // ---------------- marks ----------------

    @Override
    public Subscription observeGradeSheet(String groupId, Callback<Map<String, Map<String, Integer>>> callback) {
        ListenerRegistration reg = db.collection("gradeSheets").document(groupId).addSnapshotListener((d, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
                return;
            }
            Map<String, Map<String, Integer>> out = new HashMap<>();
            Object panel = d == null ? null : d.get("panel");
            if (panel instanceof Map) {
                for (Map.Entry<?, ?> member : ((Map<?, ?>) panel).entrySet()) {
                    if (!(member.getValue() instanceof Map)) continue;
                    Map<String, Integer> marks = new HashMap<>();
                    for (Map.Entry<?, ?> mark : ((Map<?, ?>) member.getValue()).entrySet()) {
                        if (mark.getValue() instanceof Number) marks.put(String.valueOf(mark.getKey()), ((Number) mark.getValue()).intValue());
                    }
                    out.put(String.valueOf(member.getKey()), marks);
                }
            }
            callback.onSuccess(out);
        });
        return reg::remove;
    }

    @Override
    public void savePanelMarks(String groupId, String panelUid, Map<String, Integer> marks, Callback<Void> callback) {
        Map<String, Object> panel = new HashMap<>();
        panel.put(panelUid, new HashMap<>(marks));
        Map<String, Object> data = new HashMap<>();
        data.put("panel", panel);
        data.put("updatedAt", FieldValue.serverTimestamp());
        // merge: only this member's entry changes; the rules check that too
        db.collection("gradeSheets").document(groupId).set(data, SetOptions.merge())
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void gradeMilestone(String groupId, String milestoneId, int score, Callback<Void> callback) {
        Map<String, Object> m = new HashMap<>();
        m.put("score", score);
        m.put("scoredAt", FieldValue.serverTimestamp());
        db.collection("groups").document(groupId).collection("milestones").document(milestoneId).update(m)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    // ---------------- results ----------------

    @Override
    public Subscription observeResult(String groupId, Callback<PublishedResult> callback) {
        ListenerRegistration reg = db.collection("results").document(groupId).addSnapshotListener((d, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
                return;
            }
            callback.onSuccess(d == null || d.getData() == null ? null : PublishedResult.fromMap(d.getId(), d.getData()));
        });
        return reg::remove;
    }

    @Override
    public Subscription observeAllResults(Callback<List<PublishedResult>> callback) {
        ListenerRegistration reg = db.collection("results").addSnapshotListener((snap, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
                return;
            }
            List<PublishedResult> out = new ArrayList<>();
            if (snap != null) for (DocumentSnapshot d : snap.getDocuments()) {
                if (d.getData() != null) out.add(PublishedResult.fromMap(d.getId(), d.getData()));
            }
            callback.onSuccess(out);
        });
        return reg::remove;
    }

    @Override
    public void publish(User coordinator, Defense defense, GradeCalculator.Breakdown b, Map<String, String> milestoneLines,
                        Callback<Void> callback) {
        Map<String, Object> m = new HashMap<>();
        m.put("groupName", defense.getGroupName());
        m.put("projectTitle", defense.getProjectTitle());
        m.put("points", b.total.points);
        m.put("max", b.total.max);
        m.put("percent", Math.round(b.total.percent() * 10) / 10.0);
        m.put("letter", b.letter);
        m.put("rubric", new LinkedHashMap<>(GradeCalculator.rubricLines(b)));
        m.put("milestones", new LinkedHashMap<>(milestoneLines));
        m.put("publishedBy", coordinator.getUid());
        m.put("publishedByName", coordinator.getName());
        m.put("publishedAt", FieldValue.serverTimestamp());
        db.collection("results").document(defense.getGroupId()).set(m)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void unpublish(String groupId, Callback<Void> callback) {
        db.collection("results").document(groupId).delete()
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public Subscription observeStaff(Callback<Map<String, String>> callback) {
        ListenerRegistration reg = db.collection("users")
                .whereIn("role", Arrays.asList(Role.SUPERVISOR.getStoredValue(), Role.COMMITTEE.getStoredValue(),
                        Role.FACULTY.getStoredValue()))
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<String[]> rows = new ArrayList<>();
                    if (snap != null) for (DocumentSnapshot d : snap.getDocuments()) {
                        Role r = Role.fromStoredValue(d.getString("role"));
                        rows.add(new String[]{d.getId(), String.valueOf(d.getString("name")), r == null ? "" : r.getDisplayName()});
                    }
                    rows.sort((a, b) -> a[1].compareTo(b[1]));
                    Map<String, String> out = new LinkedHashMap<>();
                    for (String[] row : rows) out.put(row[0], row[1] + " · " + row[2]);
                    callback.onSuccess(out);
                });
        return reg::remove;
    }
}
