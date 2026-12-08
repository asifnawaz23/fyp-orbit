package com.fyporbit.app.ui.common;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.fyporbit.app.databinding.ItemRecordBinding;

/** Shared adapter for every list screen (queue, allocation, assigned groups). */
public class RecordAdapter extends ListAdapter<RecordItem, RecordAdapter.Holder> {

    public interface Listener {
        void onOpen(RecordItem item);

        void onAction(RecordItem item);
    }

    private final Listener listener;

    public RecordAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<RecordItem>() {
            @Override
            public boolean areItemsTheSame(@NonNull RecordItem a, @NonNull RecordItem b) {
                return a.id.equals(b.id);
            }

            @Override
            public boolean areContentsTheSame(@NonNull RecordItem a, @NonNull RecordItem b) {
                return a.title.equals(b.title) && a.subtitle.equals(b.subtitle) && a.meta.equals(b.meta)
                        && a.status.equals(b.status) && a.actionEnabled == b.actionEnabled;
            }
        });
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRecordBinding b = ItemRecordBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        com.fyporbit.app.ui.widget.Motion.makePressable(b.getRoot());   // springy row action buttons
        return new Holder(b);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        RecordItem item = getItem(position);
        ItemRecordBinding b = holder.binding;
        b.recordTitle.setText(item.title);
        b.recordSubtitle.setText(item.subtitle);
        b.recordMeta.setText(item.meta);
        b.recordMeta.setVisibility(item.meta.isEmpty() ? View.GONE : View.VISIBLE);
        b.recordStatus.setText(item.status);
        int color = b.getRoot().getContext().getColor(item.statusColor);
        b.recordStatus.setTextColor(color);
        b.getRoot().setContentDescription(item.title + ", " + item.status + ". " + item.subtitle);
        b.getRoot().setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) listener.onOpen(getItem(pos));
        });
        if (item.actionLabel == null) {
            b.recordAction.setVisibility(View.GONE);
        } else {
            b.recordAction.setVisibility(View.VISIBLE);
            b.recordAction.setText(item.actionLabel);
            b.recordAction.setEnabled(item.actionEnabled);
            b.recordAction.setOnClickListener(v -> {
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) listener.onAction(getItem(pos));
            });
        }
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemRecordBinding binding;

        Holder(ItemRecordBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
