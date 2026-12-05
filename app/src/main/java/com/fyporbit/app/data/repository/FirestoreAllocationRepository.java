package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.DomainException;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.SupervisorLoad;
import com.fyporbit.app.data.model.SupervisorOption;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/** Firestore implementation. Paths: users (role == supervisor), supervisorLoads/{uid}, groups/{gid}. */
public class FirestoreAllocationRepository implements AllocationRepository {

    private final FirebaseFirestore db;

    public FirestoreAllocationRepository(FirebaseFirestore db) {
        this.db = db;
    }

    @Override
    public Subscription observeSupervisorOptions(Callback<List<SupervisorOption>> callback) {
        // Two live queries combined in memory: supervisor profiles + their load counters.
        final AtomicReference<List<DocumentSnapshot>> people = new AtomicReference<>(null);
        final Map<String, SupervisorLoad> loads = new HashMap<>();
        final boolean[] loadsReady = {false};

        Runnable publish = () -> {
            if (people.get() == null || !loadsReady[0]) return;
            List<SupervisorOption> out = new ArrayList<>();
            for (DocumentSnapshot d : people.get()) {
                SupervisorLoad load = loads.get(d.getId());
                if (load == null) continue; // no load document = not provisioned for supervision
                @SuppressWarnings("unchecked")
                List<String> expertise = d.get("expertise") instanceof List ? (List<String>) d.get("expertise") : new ArrayList<>();
                boolean available = !Boolean.FALSE.equals(d.getBoolean("available"));
                String name = d.getString("name") == null ? "Supervisor" : d.getString("name");
                out.add(new SupervisorOption(d.getId(), name, expertise, available, load));
            }
            out.sort((a, b) -> Integer.compare(b.getLoad().freeSlots(), a.getLoad().freeSlots()));
            callback.onSuccess(out);
        };

        ListenerRegistration peopleReg = db.collection("users").whereEqualTo("role", "supervisor")
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    people.set(q == null ? new ArrayList<>() : q.getDocuments());
                    publish.run();
                });
        ListenerRegistration loadReg = db.collection("supervisorLoads")
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    loads.clear();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) loads.put(d.getId(), SupervisorLoad.fromMap(d.getId(), d.getData()));
                    }
                    loadsReady[0] = true;
                    publish.run();
                });
        return () -> {
            peopleReg.remove();
            loadReg.remove();
        };
    }

    @Override
    public void assign(String groupId, String supervisorUid, String supervisorName, Callback<Void> callback) {
        DocumentReference groupRef = db.collection("groups").document(groupId);
        DocumentReference proposalRef = db.collection("proposals").document(groupId);
        DocumentReference newLoadRef = db.collection("supervisorLoads").document(supervisorUid);

        db.runTransaction(tx -> {
            // All reads first (Firestore transaction rule).
            DocumentSnapshot g = tx.get(groupRef);
            DocumentSnapshot p = tx.get(proposalRef);
            DocumentSnapshot nl = tx.get(newLoadRef);
            if (!g.exists() || g.getData() == null) throw new DomainException(AppError.Kind.NOT_FOUND, "Group not found.");
            if (!nl.exists() || nl.getData() == null) {
                throw new DomainException(AppError.Kind.NOT_FOUND, "This supervisor has no capacity record. Ask the coordinator.");
            }
            Group group = Group.fromMap(g.getId(), g.getData());
            if (ProposalStatus.fromStoredValue(p.getString("status")) != ProposalStatus.APPROVED) {
                throw new DomainException(AppError.Kind.CONFLICT, "Only groups with an approved proposal can be assigned.");
            }
            if (supervisorUid.equals(group.getSupervisorUid())) return null; // retry / already done

            String oldUid = group.getSupervisorUid();
            DocumentReference oldLoadRef = oldUid == null ? null : db.collection("supervisorLoads").document(oldUid);
            DocumentSnapshot ol = oldLoadRef == null ? null : tx.get(oldLoadRef);

            SupervisorLoad before = SupervisorLoad.fromMap(supervisorUid, nl.getData());
            SupervisorLoad newLoad;
            try {
                newLoad = before.assign(groupId);
            } catch (SupervisorLoad.CapacityFullException full) {
                throw new DomainException(AppError.Kind.CAPACITY, supervisorName + " already has "
                        + before.describe() + " groups. The last slot was just taken; choose another supervisor.");
            }

            Map<String, Object> groupUpdate = new HashMap<>();
            groupUpdate.put("supervisorUid", supervisorUid);
            groupUpdate.put("supervisorName", supervisorName);
            groupUpdate.put("stage", "assigned");
            groupUpdate.put("updatedAt", FieldValue.serverTimestamp());
            tx.update(groupRef, groupUpdate);
            tx.update(newLoadRef, loadUpdate(newLoad, groupId));

            if (ol != null && ol.exists() && ol.getData() != null) {
                SupervisorLoad released = SupervisorLoad.fromMap(oldUid, ol.getData()).release(groupId);
                tx.update(oldLoadRef, loadUpdate(released, groupId));
            }
            return null;
        }).addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    private static Map<String, Object> loadUpdate(SupervisorLoad load, String groupId) {
        Map<String, Object> m = new HashMap<>();
        m.put("groupIds", load.getGroupIds());
        m.put("assignedCount", load.getAssignedCount());
        m.put("lastGroupId", groupId);
        m.put("updatedAt", FieldValue.serverTimestamp());
        return m;
    }
}
