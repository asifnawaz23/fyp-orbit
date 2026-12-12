package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.concurrent.ChatOutbox;
import com.fyporbit.app.core.concurrent.QrPayload;
import com.fyporbit.app.data.model.Announcement;
import com.fyporbit.app.data.model.AttendanceRecord;
import com.fyporbit.app.data.model.ChatMessage;
import com.fyporbit.app.data.model.Meeting;
import com.fyporbit.app.data.model.User;

import java.util.List;

/** P4: group chat, meetings with QR attendance, and announcements. */
public interface CommunicationRepository {

    // ---- chat ----
    Subscription observeMessages(String groupId, Callback<List<ChatMessage>> callback);

    /**
     * BLOCKING send, called on the ChatOutbox thread (never the UI thread).
     * @return true when delivered (or permanently refused), false to retry later (e.g. no internet).
     */
    /**
     * Photo in chat without paid Storage: the compressed JPEG (≤ 250 KB) is kept in Firestore at
     * groups/{gid}/chatFiles/{id} and the message points to it. One batch, so both appear together.
     */
    void sendPhoto(String groupId, User sender, byte[] jpeg, Callback<Void> callback);

    void loadPhoto(String groupId, String imageId, Callback<byte[]> callback);

    boolean sendMessageBlocking(String groupId, User sender, ChatOutbox.Outgoing message) throws InterruptedException;

    // ---- meetings ----
    Subscription observeMeetings(String groupId, Callback<List<Meeting>> callback);

    Subscription observeMeeting(String groupId, String meetingId, Callback<Meeting> callback);

    void scheduleMeeting(User supervisor, String groupId, String title, String agenda, long startsAtMillis,
                         int durationMinutes, Callback<String> callback);

    /** Host opens / refreshes QR attendance with a short-lived token. */
    void publishQrToken(String groupId, String meetingId, String token, long expiresAtMillis, Callback<Void> callback);

    void endMeeting(String groupId, String meetingId, String summary, Callback<Void> callback);

    Subscription observeAttendance(String groupId, String meetingId, Callback<List<AttendanceRecord>> callback);

    /** Student check-in from a scanned QR. Delivers true if newly recorded, false if already checked in. */
    void checkIn(User student, QrPayload payload, Callback<Boolean> callback);

    // ---- announcements ----
    Subscription observeAnnouncements(User reader, Callback<List<Announcement>> callback);

    void postAnnouncement(User author, String title, String body, Announcement.Audience audience, Callback<Void> callback);
}
