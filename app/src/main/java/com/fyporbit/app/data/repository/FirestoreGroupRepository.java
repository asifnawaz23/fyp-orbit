package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.InviteCodes;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.User;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Firestore implementation. Paths: groups/{gid}, invites/{code}, users/{uid}.groupId.
 * Every multi-document change is one batch, so firestore.rules can cross-check the documents.
 */
public class FirestoreGroupRepository implements GroupRepository {

    private static final int MAX_CODE_ATTEMPTS = 3;

    private final FirebaseFirestore db;

    public FirestoreGroupRepository(FirebaseFirestore db) {
        this.db = db;
    }

    @Override
    public Subscription observeMyGroup(String studentUid, Callback<Group> callback) {
        // Watch the profile for groupId, then watch that group. Both listeners are cancelled together.
        final ListenerRegistration[] groupListener = new ListenerRegistration[1];
        final String[] currentGroupId = new String[1];
        // MetadataChanges.INCLUDE: we also get the event when the server CONFIRMS our own write.
        ListenerRegistration userListener = db.collection("users").document(studentUid)
                .addSnapshotListener(MetadataChanges.INCLUDE, (snap, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    // Ignore our own not-yet-confirmed write: the group does not exist on the server
                    // yet, so reading it (or its proposal) now would be refused by the rules.
                    if (snap != null && snap.getMetadata().hasPendingWrites()) return;
                    String gid = snap == null ? null : snap.getString("groupId");
                    if (gid != null && gid.equals(currentGroupId[0])) return;
                    if (groupListener[0] != null) groupListener[0].remove();
                    currentGroupId[0] = gid;
                    if (gid == null) {
                        callback.onSuccess(null);
                        return;
                    }
                    groupListener[0] = db.collection("groups").document(gid)
                            .addSnapshotListener((g, ge) -> {
                                // Removed from the group: clear the stale link so they can join another one.
                                if (ge != null && ge.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                    db.collection("users").document(studentUid).update("groupId", null);
                                    callback.onSuccess(null);
                                    return;
                                }
                                deliverGroup(g, ge, callback);
                            });
                });
        return () -> {
            userListener.remove();
            if (groupListener[0] != null) groupListener[0].remove();
        };
    }

    @Override
    public Subscription observeGroup(String groupId, Callback<Group> callback) {
        ListenerRegistration reg = db.collection("groups").document(groupId)
                .addSnapshotListener((g, e) -> deliverGroup(g, e, callback));
        return reg::remove;
    }

    @Override
    public Subscription observeSupervisedGroups(String supervisorUid, Callback<List<Group>> callback) {
        ListenerRegistration reg = db.collection("groups").whereEqualTo("supervisorUid", supervisorUid)
                .addSnapshotListener((q, e) -> deliverGroups(q, e, callback));
        return reg::remove;
    }

    @Override
    public Subscription observeAllGroups(Callback<List<Group>> callback) {
        ListenerRegistration reg = db.collection("groups")
                .addSnapshotListener((q, e) -> deliverGroups(q, e, callback));
        return reg::remove;
    }

    @Override
    public void createGroup(User student, String name, Callback<Group> callback) {
        createWithFreshCode(student, name.trim(), 1, callback);
    }

    private void createWithFreshCode(User student, String name, int attempt, Callback<Group> callback) {
        String code = InviteCodes.generate();
        DocumentReference groupRef = db.collection("groups").document();
        Map<String, Object> group = new HashMap<>();
        group.put("name", name);
        group.put("leaderUid", student.getUid());
        group.put("memberUids", Collections.singletonList(student.getUid()));
        Map<String, Object> names = new HashMap<>();
        names.put(student.getUid(), student.getName());
        group.put("memberNames", names);
        group.put("inviteCode", code);
        group.put("supervisorUid", null);
        group.put("supervisorName", null);
        group.put("stage", "forming");
        group.put("maxMembers", Group.MAX_MEMBERS);
        group.put("createdAt", FieldValue.serverTimestamp());
        group.put("updatedAt", FieldValue.serverTimestamp());

        Map<String, Object> invite = new HashMap<>();
        invite.put("groupId", groupRef.getId());
        invite.put("createdBy", student.getUid());
        invite.put("active", true);
        invite.put("createdAt", FieldValue.serverTimestamp());

        WriteBatch batch = db.batch();
        batch.set(groupRef, group);
        batch.set(db.collection("invites").document(code), invite);
        batch.update(db.collection("users").document(student.getUid()), "groupId", groupRef.getId());
        batch.commit()
                .addOnSuccessListener(unused -> callback.onSuccess(Group.fromMap(groupRef.getId(), group)))
                .addOnFailureListener(e -> {
                    // A taken invite code looks like PERMISSION_DENIED (create on an existing doc);
                    // try a new code a few times before reporting the error.
                    if (attempt < MAX_CODE_ATTEMPTS && isPermissionDenied(e)) {
                        alreadyInGroup(student.getUid(), inGroup -> {
                            if (inGroup) {
                                callback.onError(new AppError(AppError.Kind.CONFLICT, "You are already in a group."));
                            } else {
                                createWithFreshCode(student, name, attempt + 1, callback);
                            }
                        });
                    } else {
                        callback.onError(FirebaseErrorMapper.map(e));
                    }
                });
    }

    @Override
    public void joinGroup(User student, String rawCode, Callback<String> callback) {
        String code = InviteCodes.normalize(rawCode);
        db.collection("invites").document(code).get()
                .addOnSuccessListener(invite -> {
                    if (!invite.exists() || !Boolean.TRUE.equals(invite.getBoolean("active"))) {
                        callback.onError(new AppError(AppError.Kind.NOT_FOUND, "No active group uses this invite code."));
                        return;
                    }
                    String gid = invite.getString("groupId");
                    if (gid == null) {
                        callback.onError(new AppError(AppError.Kind.NOT_FOUND, "This invite is broken. Ask the leader for a new one."));
                        return;
                    }
                    // A non-member is not allowed to read the group, so this is a "blind" batch.
                    // arrayUnion + the rules' "exactly old list + me" check prevent duplicates and over-filling.
                    WriteBatch batch = db.batch();
                    batch.update(db.collection("groups").document(gid),
                            FieldPath.of("memberUids"), FieldValue.arrayUnion(student.getUid()),
                            FieldPath.of("memberNames", student.getUid()), student.getName(),
                            FieldPath.of("lastJoinCode"), code,
                            FieldPath.of("updatedAt"), FieldValue.serverTimestamp());
                    batch.update(db.collection("users").document(student.getUid()), "groupId", gid);
                    batch.commit()
                            .addOnSuccessListener(unused -> callback.onSuccess(gid))
                            .addOnFailureListener(e -> {
                                if (!isPermissionDenied(e)) {
                                    callback.onError(FirebaseErrorMapper.map(e));
                                    return;
                                }
                                // Retry after a lost response: we may already be in exactly this group.
                                db.collection("users").document(student.getUid()).get()
                                        .addOnSuccessListener(me -> {
                                            String current = me.getString("groupId");
                                            if (gid.equals(current)) callback.onSuccess(gid);
                                            else if (current != null) callback.onError(new AppError(
                                                    AppError.Kind.CONFLICT, "You are already in another group."));
                                            else callback.onError(new AppError(
                                                    AppError.Kind.CAPACITY, "This group is full (4 members) or the invite is no longer valid."));
                                        })
                                        .addOnFailureListener(e2 -> callback.onError(FirebaseErrorMapper.map(e2)));
                            });
                })
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    private void alreadyInGroup(String uid, java.util.function.Consumer<Boolean> result) {
        db.collection("users").document(uid).get()
                .addOnSuccessListener(me -> result.accept(me.getString("groupId") != null))
                .addOnFailureListener(e -> result.accept(false));
    }

    private static boolean isPermissionDenied(Exception e) {
        return e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED;
    }

    @Override
    public void leaveGroup(User student, String groupId, Callback<Void> callback) {
        changeMembers(groupId, student.getUid(), student, true, callback);
    }

    @Override
    public void removeMember(User leader, String groupId, String memberUid, Callback<Void> callback) {
        changeMembers(groupId, memberUid, leader, false, callback);
    }

    /** One transaction: drop exactly one member (and, when leaving, clear the leaver's groupId). */
    private void changeMembers(String gid, String goneUid, User actor, boolean self, Callback<Void> callback) {
        DocumentReference ref = db.collection("groups").document(gid);
        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(ref);
            if (!snap.exists() || snap.getData() == null) {
                throw new com.fyporbit.app.core.DomainException(AppError.Kind.NOT_FOUND, "Group not found.");
            }
            Group g = Group.fromMap(gid, snap.getData());
            if (!g.isMember(goneUid)) return null;                         // retry: already gone
            if (g.hasSupervisor()) {
                throw new com.fyporbit.app.core.DomainException(AppError.Kind.CONFLICT,
                        "Members can change only before a supervisor is assigned.");
            }
            if (self && g.isLeader(goneUid)) {
                throw new com.fyporbit.app.core.DomainException(AppError.Kind.CONFLICT,
                        "Make someone else the leader first.");
            }
            if (!self && !g.isLeader(actor.getUid())) {
                throw new com.fyporbit.app.core.DomainException(AppError.Kind.PERMISSION_DENIED,
                        "Only the leader can remove members.");
            }
            List<String> left = new ArrayList<>(g.getMemberUids());
            left.remove(goneUid);
            Map<String, Object> u = new HashMap<>();
            u.put("memberUids", left);
            u.put("memberNames." + goneUid, FieldValue.delete());
            u.put("updatedAt", FieldValue.serverTimestamp());
            tx.update(ref, u);
            if (self) tx.update(db.collection("users").document(goneUid), "groupId", null);
            return null;
        }).addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void transferLeadership(User leader, String groupId, String newLeaderUid, Callback<Void> callback) {
        Map<String, Object> u = new HashMap<>();
        u.put("leaderUid", newLeaderUid);
        u.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("groups").document(groupId).update(u)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    private static void deliverGroup(DocumentSnapshot g, FirebaseFirestoreException e, Callback<Group> cb) {
        if (e != null) {
            cb.onError(FirebaseErrorMapper.map(e));
            return;
        }
        if (g == null || !g.exists() || g.getData() == null) {
            cb.onError(new AppError(AppError.Kind.NOT_FOUND, "Group not found."));
            return;
        }
        cb.onSuccess(Group.fromMap(g.getId(), g.getData()));
    }

    private static void deliverGroups(QuerySnapshot q, FirebaseFirestoreException e, Callback<List<Group>> cb) {
        if (e != null) {
            cb.onError(FirebaseErrorMapper.map(e));
            return;
        }
        List<Group> out = new ArrayList<>();
        if (q != null) {
            for (DocumentSnapshot d : q.getDocuments()) {
                if (d.getData() != null) out.add(Group.fromMap(d.getId(), d.getData()));
            }
        }
        out.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        cb.onSuccess(out);
    }

}
