package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Notice;
import com.fyporbit.app.data.model.User;

import java.util.Collection;
import java.util.List;

/**
 * Free notifications: no server. The person who acts writes a notice into each recipient's inbox;
 * the recipient's app shows it in Updates and as a phone notification (NoticeWorker).
 */
public interface NoticeRepository {

    Subscription observe(String uid, Callback<List<Notice>> callback);

    void markAllRead(String uid, List<Notice> notices);

    /** Best effort: a failed notice never blocks the action that caused it. */
    void send(User sender, Group group, Collection<String> recipientUids, String title, String body);

    /** One-shot read for the background worker: unread notices newer than {@code afterMillis}. */
    void fetchUnread(String uid, long afterMillis, Callback<List<Notice>> callback);
}
