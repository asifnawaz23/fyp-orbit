package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.concurrent.ChatOutbox;
import com.fyporbit.app.core.concurrent.QrPayload;
import com.fyporbit.app.data.model.Announcement;
import com.fyporbit.app.data.model.AttendanceRecord;
import com.fyporbit.app.data.model.ChatMessage;
import com.fyporbit.app.data.model.Meeting;
import com.fyporbit.app.data.model.User;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Firestore implementation. Paths: groups/{gid}/messages/{clientId}, groups/{gid}/meetings/{mid},
 * groups/{gid}/meetings/{mid}/attendance/{uid}, announcements/{id}.
 */
public class FirestoreCommunicationRepository implements CommunicationRepository {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final FirebaseFirestore db;

    public FirestoreCommunicationRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private DocumentReference group(String gid) {
        return db.collection("groups").document(gid);
    }

    private CollectionReference meetings(String gid) {
        return group(gid).collection("meetings");
    }

    // ---------------- chat ----------------

    @Override
    public Subscription observeMessages(String groupId, Callback<List<ChatMessage>> callback) {
        ListenerRegistration reg = group(groupId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING).limitToLast(200)
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<ChatMessage> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(ChatMessage.fromMap(d.getId(), d.getData()));
                    }
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    @Override
    public void sendPhoto(String groupId, User sender, byte[] jpeg, Callback<Void> callback) {
        DocumentReference file = group(groupId).collection("chatFiles").document();
        DocumentReference msg = group(groupId).collection("messages").document();
        Map<String, Object> f = new HashMap<>();
        f.put("data", com.google.firebase.firestore.Blob.fromBytes(jpeg));
        f.put("senderUid", sender.getUid());
        f.put("createdAt", FieldValue.serverTimestamp());
        Map<String, Object> m = new HashMap<>();
        m.put("senderUid", sender.getUid());
        m.put("senderName", sender.getName());
        m.put("text", "Photo");
        m.put("clientSeq", System.currentTimeMillis());
        m.put("imageId", file.getId());
        m.put("createdAt", FieldValue.serverTimestamp());
        db.batch().set(file, f).set(msg, m).commit()
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void loadPhoto(String groupId, String imageId, Callback<byte[]> callback) {
        group(groupId).collection("chatFiles").document(imageId).get()
                .addOnSuccessListener(d -> {
                    com.google.firebase.firestore.Blob b = d.getBlob("data");
                    if (b == null) callback.onError(new AppError(AppError.Kind.NOT_FOUND, "Photo not found."));
                    else callback.onSuccess(b.toBytes());
                })
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public boolean sendMessageBlocking(String groupId, User sender, ChatOutbox.Outgoing message)
            throws InterruptedException {
        DocumentReference ref = group(groupId).collection("messages").document(message.clientId);
        Map<String, Object> data = new HashMap<>();
        data.put("senderUid", sender.getUid());
        data.put("senderName", sender.getName());
        data.put("text", message.text);
        data.put("clientSeq", message.seq);
        data.put("createdAt", FieldValue.serverTimestamp());
        try {
            // Create-if-absent: a retry after a lost response finds the document and stops (no duplicate).
            Tasks.await(db.runTransaction(tx -> {
                if (!tx.get(ref).exists()) tx.set(ref, data);
                return null;
            }), 15, TimeUnit.SECONDS);
            return true;
        } catch (ExecutionException e) {
            Throwable c = e.getCause();
            if (c instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) c).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return true; // refused for good (e.g. removed from the group): drop, do not block the queue
            }
            return false;    // network / unavailable: the outbox retries with back-off
        } catch (TimeoutException e) {
            return false;
        }
    }

    // ---------------- meetings ----------------

    @Override
    public Subscription observeMeetings(String groupId, Callback<List<Meeting>> callback) {
        ListenerRegistration reg = meetings(groupId).orderBy("startsAt", Query.Direction.DESCENDING)
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<Meeting> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(Meeting.fromMap(d.getId(), groupId, d.getData()));
                    }
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    @Override
    public Subscription observeMeeting(String groupId, String meetingId, Callback<Meeting> callback) {
        ListenerRegistration reg = meetings(groupId).document(meetingId).addSnapshotListener((d, e) -> {
            if (e != null) callback.onError(FirebaseErrorMapper.map(e));
            else if (d == null || !d.exists() || d.getData() == null) {
                callback.onError(new AppError(AppError.Kind.NOT_FOUND, "This meeting no longer exists."));
            } else callback.onSuccess(Meeting.fromMap(d.getId(), groupId, d.getData()));
        });
        return reg::remove;
    }

    @Override
    public void scheduleMeeting(User supervisor, String groupId, String title, String agenda, long startsAtMillis,
                                int durationMinutes, Callback<String> callback) {
        DocumentReference ref = meetings(groupId).document();
        Map<String, Object> m = new HashMap<>();
        m.put("title", title.trim());
        m.put("agenda", agenda == null ? "" : agenda.trim());
        m.put("startsAt", new Timestamp(new Date(startsAtMillis)));
        m.put("durationMin", durationMinutes);
        m.put("hostUid", supervisor.getUid());
        m.put("hostName", supervisor.getName());
        m.put("roomId", randomRoomId());
        m.put("status", Meeting.Status.SCHEDULED.stored);
        m.put("summary", "");
        m.put("qrToken", null);
        m.put("qrExpiresAt", null);
        m.put("createdAt", FieldValue.serverTimestamp());
        m.put("updatedAt", FieldValue.serverTimestamp());
        ref.set(m).addOnSuccessListener(v -> callback.onSuccess(ref.getId()))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    /** 16 random characters: the Jitsi room cannot be guessed by outsiders. */
    static String randomRoomId() {
        String abc = "abcdefghijkmnpqrstuvwxyz23456789";
        StringBuilder sb = new StringBuilder(16);
        for (int i = 0; i < 16; i++) sb.append(abc.charAt(RANDOM.nextInt(abc.length())));
        return sb.toString();
    }

    @Override
    public void publishQrToken(String groupId, String meetingId, String token, long expiresAtMillis,
                               Callback<Void> callback) {
        Map<String, Object> u = new HashMap<>();
        u.put("status", Meeting.Status.LIVE.stored);
        u.put("qrToken", token);
        u.put("qrExpiresAt", new Timestamp(new Date(expiresAtMillis)));
        u.put("updatedAt", FieldValue.serverTimestamp());
        meetings(groupId).document(meetingId).update(u)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void endMeeting(String groupId, String meetingId, String summary, Callback<Void> callback) {
        Map<String, Object> u = new HashMap<>();
        u.put("status", Meeting.Status.ENDED.stored);
        u.put("qrToken", null);
        u.put("summary", summary == null ? "" : summary.trim());
        u.put("updatedAt", FieldValue.serverTimestamp());
        meetings(groupId).document(meetingId).update(u)
                .addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public Subscription observeAttendance(String groupId, String meetingId, Callback<List<AttendanceRecord>> callback) {
        ListenerRegistration reg = meetings(groupId).document(meetingId).collection("attendance")
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<AttendanceRecord> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(AttendanceRecord.fromMap(d.getId(), d.getData()));
                    }
                    out.sort((a, b) -> Long.compare(a.getCheckedAtMillis(), b.getCheckedAtMillis()));
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    @Override
    public void checkIn(User student, QrPayload payload, Callback<Boolean> callback) {
        DocumentReference ref = meetings(payload.groupId).document(payload.meetingId)
                .collection("attendance").document(student.getUid());
        Map<String, Object> a = new HashMap<>();
        a.put("token", payload.token);
        a.put("method", "qr");
        a.put("name", student.getName());
        a.put("checkedAt", FieldValue.serverTimestamp());
        db.runTransaction(tx -> {
            if (tx.get(ref).exists()) return false;   // repeat scan: keep the single existing record
            tx.set(ref, a);
            return true;
        }).addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(e -> {
                    AppError err = FirebaseErrorMapper.map(e);
                    if (err.getKind() == AppError.Kind.PERMISSION_DENIED) {
                        err = new AppError(AppError.Kind.PERMISSION_DENIED,
                                "This QR has expired. Scan the current one.");
                    }
                    callback.onError(err);
                });
    }

    // ---------------- announcements ----------------

    @Override
    public Subscription observeAnnouncements(User reader, Callback<List<Announcement>> callback) {
        Announcement.Audience mine = Announcement.Audience.of(reader.getRole());
        Query q = db.collection("announcements");
        // Rules are not filters: the query itself must ask only for audiences this role may read.
        if (mine != null) q = q.whereIn("audience", Arrays.asList(Announcement.Audience.ALL.stored, mine.stored));
        ListenerRegistration reg = q.addSnapshotListener((snap, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
                return;
            }
            List<Announcement> out = new ArrayList<>();
            if (snap != null) for (DocumentSnapshot d : snap.getDocuments()) {
                if (d.getData() != null) out.add(Announcement.fromMap(d.getId(), d.getData()));
            }
            out.sort((a, b) -> Long.compare(b.getCreatedAtMillis(), a.getCreatedAtMillis()));
            callback.onSuccess(out);
        });
        return reg::remove;
    }

    @Override
    public void postAnnouncement(User author, String title, String body, Announcement.Audience audience,
                                 Callback<Void> callback) {
        Map<String, Object> m = new HashMap<>();
        m.put("title", title.trim());
        m.put("body", body.trim());
        m.put("audience", audience.stored);
        m.put("authorUid", author.getUid());
        m.put("authorName", author.getName());
        m.put("authorRole", author.getRole().getStoredValue());
        m.put("createdAt", FieldValue.serverTimestamp());
        db.collection("announcements").add(m)
                .addOnSuccessListener(r -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

}
