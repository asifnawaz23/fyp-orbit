package com.fyporbit.app.ui.insight;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.concurrent.AppExecutors;
import com.fyporbit.app.core.insight.InsightSource;
import com.fyporbit.app.databinding.ActivityInsightsBinding;
import com.fyporbit.app.databinding.ItemInsightCardBinding;
import com.fyporbit.app.ui.base.SecureActivity;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Template Method base for every P5 screen: optional form on top, then explained insight cards.
 * Text analysis is CPU work, so {@link #compute} runs it on the AppExecutors pool and posts the
 * result back to the UI thread. A generation counter (AtomicInteger) drops results that were
 * overtaken by newer data, e.g. when a live listener fires twice quickly.
 */
public abstract class InsightScreenActivity extends SecureActivity {

    protected ActivityInsightsBinding binding;
    private final AtomicInteger generation = new AtomicInteger();

    protected abstract String screenTitle();

    protected abstract String screenIntro();

    /** Start listeners / build the form. Called once, only when a user is signed in. */
    protected abstract void startLoading();

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityInsightsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setTitle(screenTitle());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.intro.setText(screenIntro());
        if (currentUser() != null) startLoading();
    }

    protected void setTop(View view) {
        binding.topSlot.removeAllViews();
        binding.topSlot.addView(view);
        binding.topSlot.setVisibility(View.VISIBLE);
        com.fyporbit.app.ui.widget.Motion.makePressable(view);
    }

    protected void clearCards() {
        binding.cards.removeAllViews();
    }

    protected void addCard(String label, String title, CharSequence body, @Nullable InsightSource source,
                           @Nullable String extraSourceLine) {
        ItemInsightCardBinding c = ItemInsightCardBinding.inflate(LayoutInflater.from(this), binding.cards, false);
        c.label.setText(label);
        c.title.setText(title);
        c.body.setText(body);
        c.body.setVisibility(body.length() == 0 ? View.GONE : View.VISIBLE);
        String src = source == null ? "" : source.label;
        if (extraSourceLine != null && !extraSourceLine.isEmpty()) src = src.isEmpty() ? extraSourceLine : src + "\n" + extraSourceLine;
        c.source.setText(src);
        c.source.setVisibility(src.isEmpty() ? View.GONE : View.VISIBLE);
        binding.cards.addView(c.getRoot());
        com.fyporbit.app.ui.widget.Motion.riseIn(c.getRoot(), binding.cards.getChildCount() - 1);
    }

    protected void showBusy(boolean busy) {
        binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    protected void showError(@Nullable String message) {
        binding.error.setText(message);
        binding.error.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    /**
     * Runs {@code work} on a background thread and hands the result to {@code done} on the UI thread,
     * unless the screen closed or a newer computation started meanwhile.
     */
    protected <T> void compute(Supplier<T> work, Consumer<T> done) {
        final int mine = generation.incrementAndGet();
        showBusy(true);
        AppExecutors ex = AppExecutors.get();
        ex.io().execute(() -> {
            T result;
            try {
                result = work.get();
            } catch (RuntimeException e) {
                ex.main().execute(() -> {
                    if (isFinishing() || isDestroyed() || mine != generation.get()) return;
                    showBusy(false);
                    showError("Analysis failed on this phone. Manual review is not affected.");
                });
                return;
            }
            ex.main().execute(() -> {
                if (isFinishing() || isDestroyed() || mine != generation.get()) return;   // stale or closed
                showBusy(false);
                done.accept(result);
            });
        });
    }

    /** One bullet line per entry. */
    protected static String bullets(Iterable<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String l : lines) sb.append(sb.length() == 0 ? "" : "\n").append("•  ").append(l);
        return sb.toString();
    }
}
