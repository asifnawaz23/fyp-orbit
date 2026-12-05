package com.fyporbit.app.ui.announcements;

import android.content.DialogInterface;
import android.view.LayoutInflater;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.validation.MeetingValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Announcement;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.DialogAnnouncementBinding;
import com.fyporbit.app.ui.common.Formats;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.common.Texts;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Department notices, newest first. Coordinator and committee can post to Everyone / Students / Staff. */
public class AnnouncementsActivity extends RecordListActivity {

    private Subscription sub = Subscription.NONE;
    private final Map<String, Announcement> byId = new HashMap<>();

    @Override
    protected String screenTitle() {
        return getString(R.string.announcements_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.announcements_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.announcements_empty);
    }

    @Override
    protected void startLoading() {
        User me = currentUser();
        if (me == null) return;
        if (me.getRole() == Role.COORDINATOR || me.getRole() == Role.COMMITTEE) {
            AppCompatButton b = (AppCompatButton) LayoutInflater.from(this).inflate(R.layout.header_action_button, binding.headerSlot, false);
            b.setText(R.string.action_post_announcement);
            b.setOnClickListener(v -> compose(me));
            setHeader(b);
        }
        sub = ServiceLocator.get(this).communicationRepository().observeAnnouncements(me, new Callback<List<Announcement>>() {
            @Override
            public void onSuccess(List<Announcement> list) {
                byId.clear();
                List<RecordItem> items = new ArrayList<>();
                for (Announcement a : list) {
                    byId.put(a.getId(), a);
                    items.add(new RecordItem(a.getId(), a.getTitle(), a.getBody(),
                            a.getAuthorName() + "  ·  " + Formats.dateTime(a.getCreatedAtMillis()),
                            a.getAudience().label, R.color.orbit_cyan, null, false));
                }
                showItems(items);
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        });
    }

    @Override
    public void onOpen(RecordItem item) {
        Announcement a = byId.get(item.id);
        if (a == null) return;
        new MaterialAlertDialogBuilder(this).setTitle(a.getTitle())
                .setMessage(a.getBody() + "\n\n— " + a.getAuthorName() + ", " + Formats.dateTime(a.getCreatedAtMillis()))
                .setPositiveButton(R.string.action_ok, null).show();
    }

    private void compose(User me) {
        DialogAnnouncementBinding d = DialogAnnouncementBinding.inflate(getLayoutInflater());
        Announcement.Audience[] options = Announcement.Audience.values();
        String[] labels = new String[options.length];
        for (int i = 0; i < options.length; i++) labels[i] = options[i].label;
        final Announcement.Audience[] chosen = {Announcement.Audience.ALL};
        d.audienceInput.setSimpleItems(labels);
        d.audienceInput.setText(labels[0], false);
        d.audienceInput.setOnItemClickListener((p, v, pos, id) -> chosen[0] = options[pos]);
        Texts.clearErrorOnEdit(d.titleLayout);
        Texts.clearErrorOnEdit(d.bodyLayout);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_post_announcement)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_post, null)
                .show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = Texts.of(d.titleInput.getText());
            String body = Texts.of(d.bodyInput.getText());
            ValidationResult r = MeetingValidator.validateAnnouncement(title, body);
            d.titleLayout.setError(r.errorFor(MeetingValidator.TITLE));
            d.bodyLayout.setError(r.errorFor(MeetingValidator.BODY));
            if (!r.isValid()) return;
            v.setEnabled(false);
            ServiceLocator.get(this).communicationRepository().postAnnouncement(me, title, body, chosen[0],
                    new Callback<Void>() {
                        @Override
                        public void onSuccess(Void unused) {
                            dialog.dismiss();
                            toast(getString(R.string.announcement_posted));
                        }

                        @Override
                        public void onError(AppError error) {
                            v.setEnabled(true);
                            toast(error.getMessage());
                        }
                    });
        });
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }

    @Nullable
    @Override
    protected java.util.Set<Role> allowedRoles() {
        return java.util.Collections.unmodifiableSet(java.util.EnumSet.of(Role.STUDENT, Role.SUPERVISOR,
                Role.FACULTY, Role.COMMITTEE, Role.COORDINATOR));
    }
}
