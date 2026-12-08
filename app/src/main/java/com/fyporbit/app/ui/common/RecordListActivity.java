package com.fyporbit.app.ui.common;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fyporbit.app.R;
import com.fyporbit.app.databinding.ActivityRecordListBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Template Method pattern: one list screen (loading, empty, error, live rows) reused by the
 * committee queue, allocation and the supervisor's groups. Subclasses only fill in the blanks.
 */
public abstract class RecordListActivity extends SecureActivity implements RecordAdapter.Listener {

    protected ActivityRecordListBinding binding;
    protected RecordAdapter adapter;

    protected abstract String screenTitle();

    protected abstract String screenIntro();

    protected abstract String emptyText();

    /** Start live loading; call {@link #showItems} / {@link #showError} when data arrives. */
    protected abstract void startLoading();

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRecordListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setTitle(screenTitle());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.intro.setText(screenIntro());
        adapter = new RecordAdapter(this);
        binding.list.setLayoutManager(new LinearLayoutManager(this));
        binding.list.setAdapter(adapter);
        binding.list.setLayoutAnimation(android.view.animation.AnimationUtils.loadLayoutAnimation(this, R.anim.layout_rise_in));
        binding.progress.setVisibility(View.VISIBLE);
        if (currentUser() != null) startLoading();
    }

    /** Puts a chart or summary above the list. */
    protected void setHeader(View header) {
        binding.headerSlot.removeAllViews();
        binding.headerSlot.addView(header);
        binding.headerSlot.setVisibility(View.VISIBLE);
        com.fyporbit.app.ui.widget.Motion.makePressable(header);
        com.fyporbit.app.ui.widget.Motion.riseIn(header, 0);
    }

    protected void showItems(List<RecordItem> items) {
        binding.progress.setVisibility(View.GONE);
        binding.errorText.setVisibility(View.GONE);
        binding.emptyText.setText(emptyText());
        binding.emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        binding.count.setText(items.size() == 1 ? "1 record" : items.size() + " records");
        boolean firstFill = adapter.getItemCount() == 0 && !items.isEmpty();
        adapter.submitList(items);
        if (firstFill && com.fyporbit.app.ui.widget.MotionPrefs.animationsEnabled(this)) {
            binding.list.scheduleLayoutAnimation();   // rows rise in one after another
        }
    }

    protected void showError(String message) {
        binding.progress.setVisibility(View.GONE);
        binding.errorText.setText(message);
        binding.errorText.setVisibility(View.VISIBLE);
    }

    protected void toast(String message) {
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
    }

    @Override
    public void onAction(RecordItem item) {
        // Optional for subclasses.
    }
}
