package com.fyporbit.app.ui.group;

import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.DialogTextBinding;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.common.Texts;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Group Finder: students without a group post "I need a team", groups with space post "We need a
 * member". Everyone sees the cards with skills and can email each other. teamPosts/{uid}.
 */
public class GroupFinderActivity extends RecordListActivity {

    private ListenerRegistration reg;
    private final Map<String, String> emails = new HashMap<>();
    private Group myGroup;
    private com.fyporbit.app.core.Subscription groupSub = com.fyporbit.app.core.Subscription.NONE;

    @Override
    protected String screenTitle() {
        return getString(R.string.finder_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.finder_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.finder_empty);
    }

    @Override
    protected void startLoading() {
        User me = currentUser();
        if (me == null) return;
        AppCompatButton post = (AppCompatButton) LayoutInflater.from(this).inflate(R.layout.header_action_button, null, false);
        post.setText(R.string.finder_post);
        post.setOnClickListener(v -> editMyCard(me));
        setHeader(post);
        groupSub = ServiceLocator.get(this).groupRepository().observeMyGroup(me.getUid(), new Callback<Group>() {
            @Override
            public void onSuccess(Group g) {
                myGroup = g;
            }

            @Override
            public void onError(AppError error) {
                myGroup = null;
            }
        });
        reg = FirebaseFirestore.getInstance().collection("teamPosts").orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(100).addSnapshotListener((q, e) -> {
                    if (e != null) {
                        showError(e.getMessage());
                        return;
                    }
                    List<RecordItem> items = new ArrayList<>();
                    emails.clear();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        String kind = d.getString("kind");
                        boolean team = "team".equals(kind);
                        Object skills = d.get("skills");
                        String skillText = skills instanceof List && !((List<?>) skills).isEmpty()
                                ? android.text.TextUtils.join(", ", (List<?>) skills) : getString(R.string.finder_no_skills);
                        String title = team ? getString(R.string.finder_team_title, String.valueOf(d.getString("groupName")))
                                : String.valueOf(d.getString("name"));
                        emails.put(d.getId(), d.getString("email"));
                        boolean mine = d.getId().equals(me.getUid());
                        items.add(new RecordItem(d.getId(), title, skillText, String.valueOf(d.getString("about")),
                                getString(team ? R.string.finder_kind_team : R.string.finder_kind_member),
                                team ? R.color.orbit_violet : R.color.orbit_cyan,
                                mine ? getString(R.string.finder_remove) : getString(R.string.finder_email), true));
                    }
                    showItems(items);
                });
    }

    private void editMyCard(User me) {
        ServiceLocator.get(this).userRepository().loadProfileFields(me.getUid(), new Callback<Map<String, Object>>() {
            @Override
            public void onSuccess(Map<String, Object> profile) {
                DialogTextBinding d = DialogTextBinding.inflate(getLayoutInflater());
                d.textLayout.setHint(getString(myGroup == null ? R.string.finder_hint_member : R.string.finder_hint_team));
                d.textLayout.setCounterMaxLength(200);
                AlertDialog dialog = new MaterialAlertDialogBuilder(GroupFinderActivity.this)
                        .setTitle(myGroup == null ? R.string.finder_dialog_member : R.string.finder_dialog_team)
                        .setMessage(R.string.finder_skills_note)
                        .setView(d.getRoot())
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.action_save, null)
                        .show();
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
                    String about = Texts.of(d.textInput.getText()).trim();
                    if (about.length() < 5 || about.length() > 200) {
                        d.textLayout.setError(getString(R.string.finder_about_error));
                        return;
                    }
                    Map<String, Object> m = new HashMap<>();
                    m.put("kind", myGroup == null ? "member" : "team");
                    m.put("name", me.getName());
                    m.put("email", me.getEmail());
                    m.put("about", about);
                    Object skills = profile.get("skills");
                    m.put("skills", skills instanceof List ? skills : new ArrayList<>());
                    m.put("groupName", myGroup == null ? null : myGroup.getName());
                    m.put("updatedAt", FieldValue.serverTimestamp());
                    FirebaseFirestore.getInstance().collection("teamPosts").document(me.getUid()).set(m)
                            .addOnSuccessListener(x -> {
                                dialog.dismiss();
                                toast(getString(R.string.finder_posted));
                            })
                            .addOnFailureListener(e -> d.textLayout.setError(e.getMessage()));
                });
            }

            @Override
            public void onError(AppError error) {
                toast(error.getMessage());
            }
        });
    }

    @Override
    public void onOpen(RecordItem item) {
        onAction(item);
    }

    @Override
    public void onAction(RecordItem item) {
        User me = currentUser();
        if (me != null && item.id.equals(me.getUid())) {
            FirebaseFirestore.getInstance().collection("teamPosts").document(item.id).delete();
            return;
        }
        String email = emails.get(item.id);
        if (email == null) return;
        try {
            startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + email))
                    .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.finder_mail_subject)));
        } catch (ActivityNotFoundException e) {
            toast(email);
        }
    }

    @Override
    protected void onDestroy() {
        if (reg != null) reg.remove();
        groupSub.cancel();
        super.onDestroy();
    }
}
