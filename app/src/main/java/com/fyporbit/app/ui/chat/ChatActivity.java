package com.fyporbit.app.ui.chat;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.fyporbit.app.R;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.ChatMessage;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityChatBinding;
import com.fyporbit.app.databinding.ItemChatMessageBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.Formats;
import com.fyporbit.app.ui.common.GroupScope;
import com.fyporbit.app.ui.common.Texts;

/** Group chat between members and the assigned supervisor. */
public class ChatActivity extends SecureActivity {

    private static final String EXTRA_GROUP = "groupId";

    private ActivityChatBinding binding;
    private ChatViewModel viewModel;
    private Subscription scope = Subscription.NONE;
    private MessageAdapter adapter;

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

        adapter = new MessageAdapter(me.getUid());
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        binding.messages.setLayoutManager(lm);
        binding.messages.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        viewModel.getMessages().observe(this, list -> {
            adapter.submitList(list, () -> {
                if (!list.isEmpty()) binding.messages.scrollToPosition(list.size() - 1);
            });
            binding.empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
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
                binding.toolbar.setTitle(group.getName());
                binding.toolbar.setSubtitle(getString(R.string.chat_subtitle, group.getMemberUids().size()));
                viewModel.start(me, group.getId());
            }

            @Override
            public void onNoGroup(String message) {
                binding.error.setText(message);
                binding.error.setVisibility(View.VISIBLE);
                binding.inputBar.setVisibility(View.GONE);
            }
        });
    }

    private void send() {
        if (viewModel.send(Texts.of(binding.input.getText()))) binding.input.setText("");
    }

    @Override
    protected void onDestroy() {
        scope.cancel();
        super.onDestroy();
    }

    /** Bubbles: mine on the right in the accent colour, others on the left with the sender's name. */
    static final class MessageAdapter extends ListAdapter<ChatMessage, MessageAdapter.Holder> {
        private final String myUid;

        MessageAdapter(String myUid) {
            super(new DiffUtil.ItemCallback<ChatMessage>() {
                @Override
                public boolean areItemsTheSame(@NonNull ChatMessage a, @NonNull ChatMessage b) {
                    return a.getId().equals(b.getId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull ChatMessage a, @NonNull ChatMessage b) {
                    return a.getText().equals(b.getText()) && a.getCreatedAtMillis() == b.getCreatedAtMillis();
                }
            });
            this.myUid = myUid;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemChatMessageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            ChatMessage m = getItem(position);
            boolean mine = m.isFrom(myUid);
            h.b.sender.setVisibility(mine ? View.GONE : View.VISIBLE);
            h.b.sender.setText(m.getSenderName());
            h.b.text.setText(m.getText());
            h.b.time.setText(m.getCreatedAtMillis() == 0 ? "sending…" : Formats.dateTime(m.getCreatedAtMillis()));
            h.b.bubble.setBackgroundResource(mine ? R.drawable.bg_bubble_mine : R.drawable.bg_bubble_other);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) h.b.bubble.getLayoutParams();
            lp.gravity = mine ? Gravity.END : Gravity.START;
            h.b.bubble.setLayoutParams(lp);
            int textColor = h.b.getRoot().getContext().getColor(mine ? R.color.button_text : R.color.text_primary);
            h.b.text.setTextColor(textColor);
        }

        static final class Holder extends RecyclerView.ViewHolder {
            final ItemChatMessageBinding b;

            Holder(ItemChatMessageBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
