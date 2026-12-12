package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Notice;
import com.fyporbit.app.data.model.User;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FirestoreNoticeRepository implements NoticeRepository {

    private static final int KEEP = 50;
    private final FirebaseFirestore db;

    public FirestoreNoticeRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private CollectionReference inbox(String uid) {
        return db.collection("users").document(uid).collection("notices");
    }

    @Override
    public Subscription observe(String uid, Callback<List<Notice>> callback) {
        ListenerRegistration reg = inbox(uid).orderBy("createdAt", Query.Direction.DESCENDING).limit(KEEP)
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    callback.onSuccess(read(q == null ? null : q.getDocuments()));
                });
        return reg::remove;
    }

    @Override
    public void fetchUnread(String uid, long afterMillis, Callback<List<Notice>> callback) {
        inbox(uid).whereEqualTo("read", false).whereGreaterThan("createdAt", new Timestamp(new Date(afterMillis)))
                .orderBy("createdAt", Query.Direction.DESCENDING).limit(10).get()
                .addOnSuccessListener(q -> callback.onSuccess(read(q.getDocuments())))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    private static List<Notice> read(List<DocumentSnapshot> docs) {
        List<Notice> out = new ArrayList<>();
        if (docs != null) for (DocumentSnapshot d : docs) {
            if (d.getData() != null) out.add(Notice.fromMap(d.getId(), d.getData()));
        }
        return out;
    }

    @Override
    public void markAllRead(String uid, List<Notice> notices) {
        WriteBatch b = db.batch();
        int n = 0;
        for (Notice x : notices) {
            if (x.read) continue;
            b.update(inbox(uid).document(x.id), "read", true);
            if (++n == 400) break;
        }
        if (n > 0) b.commit();
    }

    @Override
    public void send(User sender, Group group, Collection<String> recipientUids, String title, String body) {
        WriteBatch b = db.batch();
        int n = 0;
        for (String to : recipientUids) {
            if (to == null || to.isEmpty() || to.equals(sender.getUid())) continue;
            Map<String, Object> m = new HashMap<>();
            m.put("title", title.length() > 80 ? title.substring(0, 80) : title);
            m.put("body", body.length() > 200 ? body.substring(0, 200) : body);
            m.put("groupId", group.getId());
            m.put("senderUid", sender.getUid());
            m.put("senderName", sender.getName());
            m.put("read", false);
            m.put("createdAt", FieldValue.serverTimestamp());
            b.set(inbox(to).document(), m);
            n++;
        }
        if (n > 0) b.commit();   // best effort: the action itself already succeeded
    }
}
