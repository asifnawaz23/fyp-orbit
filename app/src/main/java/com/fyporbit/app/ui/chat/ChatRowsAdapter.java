package com.fyporbit.app.ui.chat;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.fyporbit.app.R;
import com.fyporbit.app.core.assistant.AssistantEngine;
import com.fyporbit.app.core.chat.ChatTimeline;
import com.fyporbit.app.databinding.ItemChatDayBinding;
import com.fyporbit.app.databinding.ItemChatMessageBinding;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.chip.Chip;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * Messenger-style rows for group chat and Orbit Assistant: day separators, grouped runs (name on the first
 * bubble, avatar on the last), gradient bubbles for my messages with a delivery tick, and optional action
 * chips under assistant answers. New rows rise in; rows already on screen are never re-animated.
 */
public class ChatRowsAdapter extends ListAdapter<ChatTimeline.Row, RecyclerView.ViewHolder> {

    /** Opens the screen behind an assistant action chip. */
    public interface ActionListener {
        void onAction(AssistantEngine.Action action);
    }

    private final Set<String> animated = new HashSet<>();
    private Map<String, List<AssistantEngine.Action>> actions = Collections.emptyMap();
    private ActionListener actionListener = a -> { };
    private boolean firstFill = true;

    /** Loads a chat photo's bytes (only the chat screen sets this). */
    public interface PhotoLoader {
        void load(String imageId, java.util.function.Consumer<android.graphics.Bitmap> done);

        void open(android.graphics.Bitmap bitmap);
    }

    @androidx.annotation.Nullable private PhotoLoader photoLoader;

    public void setPhotoLoader(@androidx.annotation.Nullable PhotoLoader loader) {
        photoLoader = loader;
    }

    public ChatRowsAdapter() {
        super(new DiffUtil.ItemCallback<ChatTimeline.Row>() {
            @Override
            public boolean areItemsTheSame(@NonNull ChatTimeline.Row a, @NonNull ChatTimeline.Row b) {
                return a.key().equals(b.key());
            }

            @Override
            public boolean areContentsTheSame(@NonNull ChatTimeline.Row a, @NonNull ChatTimeline.Row b) {
                if (a.type == ChatTimeline.Row.DAY) return a.dayLabel.equals(b.dayLabel);
                return a.message.getText().equals(b.message.getText())
                        && a.message.getCreatedAtMillis() == b.message.getCreatedAtMillis()
                        && a.firstInRun == b.firstInRun && a.lastInRun == b.lastInRun;
            }
        });
    }

    public void setActions(Map<String, List<AssistantEngine.Action>> actions, ActionListener listener) {
        this.actions = actions;
        this.actionListener = listener;
    }

    @Override
    public void submitList(List<ChatTimeline.Row> list, Runnable commit) {
        if (firstFill && list != null) {                 // history loaded at once: do not animate every old message
            for (ChatTimeline.Row r : list) animated.add(r.key());
            if (!list.isEmpty()) firstFill = false;
        }
        super.submitList(list, commit);
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == ChatTimeline.Row.DAY) return new DayHolder(ItemChatDayBinding.inflate(inf, parent, false));
        return new MessageHolder(ItemChatMessageBinding.inflate(inf, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ChatTimeline.Row row = getItem(position);
        if (holder instanceof DayHolder) {
            ((DayHolder) holder).b.day.setText(row.dayLabel);
        } else {
            bindMessage(((MessageHolder) holder).b, row);
        }
        if (animated.add(row.key())) Motion.riseIn(holder.itemView, 0);
    }

    private void bindMessage(ItemChatMessageBinding b, ChatTimeline.Row row) {
        Context c = b.getRoot().getContext();
        boolean mine = row.mine;
        float d = c.getResources().getDisplayMetrics().density;
        b.row.setGravity(mine ? Gravity.END | Gravity.BOTTOM : Gravity.START | Gravity.BOTTOM);
        b.row.setPadding(b.row.getPaddingLeft(), (int) ((row.firstInRun ? 8 : 1) * d), b.row.getPaddingRight(), (int) (1 * d));

        b.avatar.setVisibility(mine ? View.GONE : row.lastInRun ? View.VISIBLE : View.INVISIBLE);
        b.avatar.setText(initials(row.message.getSenderName()));
        b.sender.setVisibility(!mine && row.firstInRun ? View.VISIBLE : View.GONE);
        b.sender.setText(row.message.getSenderName());

        b.bubble.setBackgroundResource(mine ? R.drawable.bg_bubble_mine : R.drawable.bg_bubble_other);
        String imageId = row.message.getImageId();
        b.photo.setVisibility(imageId != null ? View.VISIBLE : View.GONE);
        b.photo.setImageDrawable(null);
        b.photo.setOnClickListener(null);
        if (imageId != null && photoLoader != null) {
            b.photo.setTag(imageId);
            photoLoader.load(imageId, bmp -> {
                if (!imageId.equals(b.photo.getTag())) return;     // the row was recycled meanwhile
                b.photo.setImageBitmap(bmp);
                b.photo.setOnClickListener(v -> photoLoader.open(bmp));
            });
        }
        b.text.setVisibility(imageId != null ? View.GONE : View.VISIBLE);
        b.text.setText(row.message.getText());
        b.text.setTextColor(c.getColor(mine ? R.color.button_text : R.color.text_primary));
        b.text.setLinkTextColor(c.getColor(mine ? R.color.button_text : R.color.orbit_cyan));
        b.text.setOnLongClickListener(v -> {
            android.content.ClipboardManager cm = c.getSystemService(android.content.ClipboardManager.class);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("message", row.message.getText()));
            android.widget.Toast.makeText(c, R.string.chat_copied, android.widget.Toast.LENGTH_SHORT).show();
            return true;
        });
        boolean pending = row.message.getCreatedAtMillis() == 0;
        String time = pending ? c.getString(R.string.chat_time_sending)
                : ChatTimeline.clock(row.message.getCreatedAtMillis(), TimeZone.getDefault());
        b.time.setText(mine ? time + (pending ? "  🕓" : "  ✓") : time);
        b.time.setTextColor(mine ? 0xCCFFFFFF : c.getColor(R.color.text_muted));

        List<AssistantEngine.Action> acts = actions.get(row.message.getId());
        b.actions.removeAllViews();
        b.actions.setVisibility(acts == null || acts.isEmpty() ? View.GONE : View.VISIBLE);
        if (acts != null) {
            for (AssistantEngine.Action a : acts) {
                Chip chip = new Chip(c);
                chip.setText(c.getString(R.string.assistant_action, a.label));
                chip.setOnClickListener(v -> actionListener.onAction(a));
                b.actions.addView(chip);
            }
        }
    }

    static String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.replace("Dr.", "").replace("Ms.", "").replace("Mr.", "").trim().split("\\s+");
        String a = parts[0].isEmpty() ? "" : parts[0].substring(0, 1);
        String b = parts.length > 1 && !parts[parts.length - 1].isEmpty() ? parts[parts.length - 1].substring(0, 1) : "";
        return (a + b).toUpperCase(java.util.Locale.ROOT);
    }

    static final class DayHolder extends RecyclerView.ViewHolder {
        final ItemChatDayBinding b;

        DayHolder(ItemChatDayBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    static final class MessageHolder extends RecyclerView.ViewHolder {
        final ItemChatMessageBinding b;

        MessageHolder(ItemChatMessageBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
