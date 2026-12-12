package com.fyporbit.app.ui.notice;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Notice;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.common.Formats;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;

import java.util.ArrayList;
import java.util.List;

/** Updates: everything that happened to me (reviews, decisions, replies, meetings), newest first. */
public class NoticesActivity extends RecordListActivity {

    private Subscription sub = Subscription.NONE;

    @Override
    protected String screenTitle() {
        return getString(R.string.notices_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.notices_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.notices_empty);
    }

    @Override
    protected void startLoading() {
        User me = currentUser();
        if (me == null) return;
        // department notices live here too, so there is one place for news
        androidx.appcompat.widget.AppCompatButton notices = (androidx.appcompat.widget.AppCompatButton)
                android.view.LayoutInflater.from(this).inflate(R.layout.header_action_button, null, false);
        notices.setText(R.string.action_announcements);
        notices.setOnClickListener(v -> startActivity(new android.content.Intent(this,
                com.fyporbit.app.ui.announcements.AnnouncementsActivity.class)));
        setHeader(notices);
        sub = ServiceLocator.get(this).noticeRepository().observe(me.getUid(), new Callback<List<Notice>>() {
            @Override
            public void onSuccess(List<Notice> list) {
                List<RecordItem> items = new ArrayList<>();
                for (Notice n : list) {
                    items.add(new RecordItem(n.id, n.title, n.body,
                            n.senderName + " · " + Formats.dateTime(n.createdAtMillis),
                            n.read ? getString(R.string.notice_seen) : getString(R.string.notice_new),
                            n.read ? R.color.text_muted : R.color.orbit_cyan, null, false));
                }
                showItems(items);
                ServiceLocator.get(NoticesActivity.this).noticeRepository().markAllRead(me.getUid(), list);
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        });
    }

    @Override
    public void onOpen(RecordItem item) {
        // the list itself is the content
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }
}
