package com.fyporbit.app.ui.workspace;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.fyporbit.app.R;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.databinding.ItemTaskBinding;
import com.fyporbit.app.ui.common.DueDates;
import com.fyporbit.app.ui.common.StatusStyle;

/** Task rows: title, assignee and deadline, status pill and a LATE badge when overdue. */
public class TaskAdapter extends ListAdapter<Task, TaskAdapter.Holder> {

    public interface OnTaskClick {
        void onTask(Task task);
    }

    private final OnTaskClick listener;

    public TaskAdapter(OnTaskClick listener) {
        super(new DiffUtil.ItemCallback<Task>() {
            @Override
            public boolean areItemsTheSame(@NonNull Task a, @NonNull Task b) {
                return a.getId().equals(b.getId());
            }

            @Override
            public boolean areContentsTheSame(@NonNull Task a, @NonNull Task b) {
                return a.getStatus().equals(b.getStatus()) && a.getTitle().equals(b.getTitle())
                        && a.getUpdatedAtMillis() == b.getUpdatedAtMillis() && a.getDueAtMillis() == b.getDueAtMillis();
            }
        });
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemTaskBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Task t = getItem(position);
        ItemTaskBinding b = holder.binding;
        boolean late = t.isLate(System.currentTimeMillis());
        b.taskTitle.setText(t.getTitle());
        b.taskMeta.setText(b.getRoot().getContext().getString(R.string.task_meta, t.getAssigneeName(),
                DueDates.format(t.getDueAtMillis())));
        b.taskStatus.setText(t.getStatus().getLabel());
        b.taskStatus.setTextColor(b.getRoot().getContext().getColor(StatusStyle.color(t.getStatus())));
        b.lateBadge.setVisibility(late ? View.VISIBLE : View.GONE);
        b.getRoot().setContentDescription(t.getTitle() + ", " + t.getStatus().getLabel() + ", assigned to "
                + t.getAssigneeName() + ", due " + DueDates.format(t.getDueAtMillis()) + (late ? ", late" : ""));
        b.getRoot().setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) listener.onTask(getItem(pos));
        });
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemTaskBinding binding;

        Holder(ItemTaskBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
