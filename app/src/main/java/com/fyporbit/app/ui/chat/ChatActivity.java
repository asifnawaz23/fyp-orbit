package com.fyporbit.app.ui.chat;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.fyporbit.app.R;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.chat.ChatTimeline;
import com.fyporbit.app.data.model.ChatMessage;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityChatBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.GroupScope;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.chip.Chip;

import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;

/**
 * Group chat between members and the assigned supervisor: day separators, grouped bubbles, delivery
 * ticks, quick replies, a "new messages" pill when you are reading older messages, and offline-safe
 * sending through the ChatOutbox thread (see ChatViewModel).
 */
public class ChatActivity extends SecureActivity {

    private static final String EXTRA_GROUP = "groupId";
    private static final List<String> STUDENT_QUICK = Arrays.asList("Salam 👋", "Task done ✅", "Uploaded the file",
            "Can we meet this week?", "Need help with this");
    private static final List<String> STAFF_QUICK = Arrays.asList("Good work 👍", "Please update your tasks",
            "Meeting at 3 pm?", "Upload the evidence please", "Well done, team");

    private ActivityChatBinding binding;
    private ChatViewModel viewModel;
    private Subscription scope = Subscription.NONE;
    private ChatRowsAdapter adapter;
    private LinearLayoutManager layout;
    private String myUid = "";
    private int lastCount;

    public static Intent intent(Context c, @Nullable String groupId) {
        Intent i = new Intent(c, ChatActivity.class);
        if (groupId != null) i.putExtra(EXTRA_GROUP, groupId);
        return i;
    }

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        User me = currentUser();
        if (me == null) return;
        myUid = me.getUid();

        adapter = new ChatRowsAdapter();
        layout = new LinearLayoutManager(this);
        layout.setStackFromEnd(true);
        binding.messages.setLayoutManager(layout);
        binding.messages.setAdapter(adapter);
        binding.messages.setItemAnimator(null);              // rows animate themselves (rise-in)
        binding.messages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (atBottom()) binding.newPill.setVisibility(View.GONE);
            }
        });
        binding.newPill.setOnClickListener(v -> scrollToEnd(true));
        Motion.pressable(binding.sendButton);
        quickReplies(me.getRole() == Role.STUDENT ? STUDENT_QUICK : STAFF_QUICK);

        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        viewModel.getMessages().observe(this, this::showMessages);
        viewModel.getPending().observe(this, n -> {
            binding.pending.setVisibility(n == null || n == 0 ? View.GONE : View.VISIBLE);
            if (n != null && n > 0) binding.pending.setText(getString(R.string.chat_sending, n));
        });
        viewModel.getStatus().observe(this, s -> {
            if (s != null) {
                binding.pending.setVisibility(View.VISIBLE);
                binding.pending.setText(s);
            }
        });
        viewModel.getError().observe(this, e -> {
            binding.error.setText(e);
            binding.error.setVisibility(e == null ? View.GONE : View.VISIBLE);
        });

        binding.sendButton.setOnClickListener(v -> send());
        binding.input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                send();
                return true;
            }
            return false;
        });

        scope = GroupScope.resolve(this, me, getIntent().getStringExtra(EXTRA_GROUP), new GroupScope.Listener() {
            @Override
            public void onGroup(Group group) {
                seenGroupId = group.getId();
                ChatSeen.markNow(ChatActivity.this, me.getUid(), group.getId());
                binding.toolbar.setTitle(group.getName());
                binding.toolbar.setSubtitle(getString(R.string.chat_subtitle, group.getMemberUids().size()));
                viewModel.start(me, group.getId());
            }

            @Override
            public void onNoGroup(String message) {
                binding.error.setText(message);
                binding.error.setVisibility(View.VISIBLE);
                binding.inputBar.setVisibility(View.GONE);
                binding.quickScroll.setVisibility(View.GONE);
            }
        });
    }

    private void showMessages(List<ChatMessage> list) {
        boolean wasAtBottom = atBottom();
        boolean grew = list.size() > lastCount;
        boolean lastIsMine = !list.isEmpty() && list.get(list.size() - 1).isFrom(myUid);
        lastCount = list.size();
        adapter.submitList(ChatTimeline.build(list, myUid, System.currentTimeMillis(), TimeZone.getDefault()), () -> {
            if (wasAtBottom || lastIsMine) scrollToEnd(lastCount > 0);
            else if (grew) {                                   // someone wrote while I read older messages
                binding.newPill.setVisibility(View.VISIBLE);
                Motion.pop(binding.newPill);
            }
        });
        binding.empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean atBottom() {
        return adapter.getItemCount() == 0
                || layout.findLastVisibleItemPosition() >= adapter.getItemCount() - 2;
    }

    private void scrollToEnd(boolean smooth) {
        int last = adapter.getItemCount() - 1;
        if (last < 0) return;
        if (smooth) binding.messages.smoothScrollToPosition(last);
        else binding.messages.scrollToPosition(last);
        binding.newPill.setVisibility(View.GONE);
    }

    /** Tapping a chip fills the box (the person still decides to send). */
    private void quickReplies(List<String> replies) {
        for (String r : replies) {
            Chip chip = new Chip(this);
            chip.setText(r);
            chip.setOnClickListener(v -> {
                binding.input.setText(r);
                binding.input.setSelection(r.length());
                binding.input.requestFocus();
            });
            binding.quickReplies.addView(chip);
        }
    }

    private void send() {
        if (viewModel.send(Texts.of(binding.input.getText()))) binding.input.setText("");
        else Motion.shake(binding.inputBar);
    }

    @Override
    protected void onDestroy() {
        scope.cancel();
        super.onDestroy();
    }

    @androidx.annotation.Nullable private String seenGroupId;

    @Override
    protected void onPause() {
        com.fyporbit.app.data.model.User u = currentUser();
        if (u != null && seenGroupId != null) ChatSeen.markNow(this, u.getUid(), seenGroupId);
        super.onPause();
    }
}
