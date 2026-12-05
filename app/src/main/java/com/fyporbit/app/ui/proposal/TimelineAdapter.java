package com.fyporbit.app.ui.proposal;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.fyporbit.app.databinding.ItemTimelineBinding;

/** Vertical history of revisions and reviews. */
public class TimelineAdapter extends ListAdapter<TimelineEntry, TimelineAdapter.Holder> {

    public TimelineAdapter() {
        super(new DiffUtil.ItemCallback<TimelineEntry>() {
            @Override
            public boolean areItemsTheSame(@NonNull TimelineEntry a, @NonNull TimelineEntry b) {
                return a.key.equals(b.key);
            }

            @Override
            public boolean areContentsTheSame(@NonNull TimelineEntry a, @NonNull TimelineEntry b) {
                return a.heading.equals(b.heading) && a.body.equals(b.body) && a.meta.equals(b.meta);
            }
        });
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemTimelineBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        TimelineEntry e = getItem(position);
        ItemTimelineBinding b = holder.binding;
        b.heading.setText(e.heading);
        b.body.setText(e.body);
        b.meta.setText(e.meta);
        int color = b.getRoot().getContext().getColor(e.dotColor);
        b.dot.setBackgroundTintList(ColorStateList.valueOf(color));
        b.heading.setTextColor(color);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemTimelineBinding binding;

        Holder(ItemTimelineBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
