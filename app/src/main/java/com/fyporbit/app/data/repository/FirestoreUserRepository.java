package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.data.model.PendingStaff;
import com.fyporbit.app.data.model.ProfileException;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.model.UserFactory;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Firestore implementation of {@link UserRepository}. Collection: users/{uid}. */
public class FirestoreUserRepository implements UserRepository {

    static final String USERS = "users";

    private final FirebaseFirestore db;

    public FirestoreUserRepository(FirebaseFirestore db) {
        this.db = db;
    }

    @Override
    public void loadProfile(String uid, Callback<User> callback) {
        db.collection(USERS).document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    try {
                        Map<String, Object> data = snapshot.exists() ? snapshot.getData() : null;
                        callback.onSuccess(UserFactory.fromMap(uid, data));
                    } catch (ProfileException e) {
                        callback.onError(FirebaseErrorMapper.map(e));
                    }
                })
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void createStudentProfile(String uid, String name, String email, Callback<User> callback) {
        // Exactly the fields firestore.rules allows on create. The role is fixed to "student";
        // the rules reject any other role, so a modified app still cannot become committee.
        Map<String, Object> profile = new HashMap<>();
        profile.put("role", Role.STUDENT.getStoredValue());
        profile.put("name", name);
        profile.put("email", email);
        profile.put("skills", new ArrayList<String>());
        profile.put("active", true);
        profile.put("createdAt", FieldValue.serverTimestamp());

        db.collection(USERS).document(uid).set(profile)
                .addOnSuccessListener(unused -> loadProfile(uid, callback))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void updateExpertise(String uid, java.util.List<String> expertise, boolean available, Callback<User> callback) {
        Map<String, Object> update = new HashMap<>();
        update.put("expertise", expertise);
        update.put("available", available);
        db.collection(USERS).document(uid).update(update)
                .addOnSuccessListener(unused -> loadProfile(uid, callback))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void loadProfileFields(String uid, Callback<Map<String, Object>> callback) {
        db.collection(USERS).document(uid).get()
                .addOnSuccessListener(d -> callback.onSuccess(d.getData() == null ? new HashMap<>() : d.getData()))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void updateProfile(String uid, String name, String rollNumber, String program, java.util.List<String> skills,
                              String about, Callback<Void> callback) {
        Map<String, Object> u = new HashMap<>();
        u.put("name", name.trim());
        u.put("rollNumber", rollNumber.trim());
        u.put("program", program.trim());
        u.put("skills", skills);
        u.put("about", about.trim());
        db.collection(USERS).document(uid).update(u)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void createStaffRequest(String uid, String name, String email, Role requestedRole, String department,
                                   String staffId, java.util.List<String> expertise, Callback<User> callback) {
        // Exactly the fields firestore.rules allow for a staff request. role is "pending":
        // the requested role is only granted when the coordinator approves.
        Map<String, Object> profile = new HashMap<>();
        profile.put("role", Role.PENDING.getStoredValue());
        profile.put("requestedRole", requestedRole.getStoredValue());
        profile.put("status", "pending");
        profile.put("name", name);
        profile.put("email", email);
        profile.put("department", department.trim());
        profile.put("staffId", staffId == null ? "" : staffId.trim());
        profile.put("expertise", expertise == null ? new ArrayList<String>() : expertise);
        profile.put("active", true);
        profile.put("createdAt", FieldValue.serverTimestamp());
        db.collection(USERS).document(uid).set(profile)
                .addOnSuccessListener(unused -> loadProfile(uid, callback))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public com.fyporbit.app.core.Subscription observePendingStaff(Callback<java.util.List<PendingStaff>> callback) {
        com.google.firebase.firestore.ListenerRegistration reg = db.collection(USERS)
                .whereEqualTo("role", Role.PENDING.getStoredValue())
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    java.util.List<PendingStaff> out = new ArrayList<>();
                    if (q != null) for (com.google.firebase.firestore.DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() == null || !"pending".equals(d.getString("status"))) continue;
                        try {
                            User u = UserFactory.fromMap(d.getId(), d.getData());
                            if (u instanceof PendingStaff) out.add((PendingStaff) u);
                        } catch (ProfileException ignored) {
                            // malformed request: skip it rather than break the whole list
                        }
                    }
                    out.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    @Override
    public void approveStaff(User coordinator, PendingStaff request, Callback<Void> callback) {
        com.google.firebase.firestore.WriteBatch batch = db.batch();
        Map<String, Object> update = new HashMap<>();
        update.put("role", request.getRequestedRole().getStoredValue());
        update.put("status", "approved");
        update.put("active", true);
        update.put("reviewedBy", coordinator.getUid());
        update.put("reviewedAt", FieldValue.serverTimestamp());
        batch.update(db.collection(USERS).document(request.getUid()), update);
        if (request.getRequestedRole() == Role.SUPERVISOR) {
            Map<String, Object> load = new HashMap<>();
            load.put("supervisorUid", request.getUid());
            load.put("cap", com.fyporbit.app.data.model.Supervisor.DEFAULT_MAX_GROUPS);
            load.put("assignedCount", 0);
            load.put("groupIds", new ArrayList<String>());
            load.put("createdAt", FieldValue.serverTimestamp());
            batch.set(db.collection("supervisorLoads").document(request.getUid()), load);
        }
        batch.commit().addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void rejectStaff(User coordinator, PendingStaff request, Callback<Void> callback) {
        Map<String, Object> update = new HashMap<>();
        update.put("status", "rejected");
        update.put("active", false);
        update.put("reviewedBy", coordinator.getUid());
        update.put("reviewedAt", FieldValue.serverTimestamp());
        db.collection(USERS).document(request.getUid()).update(update)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }
}
