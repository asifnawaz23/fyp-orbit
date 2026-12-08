package com.fyporbit.app.ui.insight;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.insight.ArchiveFilter;
import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.HeaderArchiveBinding;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Archive of finished projects with search and five filters. Everyone active can browse; the
 * coordinator also archives approved projects (each one only once, enforced by the rules).
 */
public class ArchiveActivity extends RecordListActivity {

    private Subscription sub = Subscription.NONE;
    private HeaderArchiveBinding header;
    private final List<ArchiveProject> all = new ArrayList<>();
    private final Map<ArchiveFilter.Dimension, Chip> chips = new EnumMap<>(ArchiveFilter.Dimension.class);
    private ArchiveFilter filter = ArchiveFilter.NONE;
    private boolean archiving;

    @Override
    protected String screenTitle() {
        return getString(R.string.archive_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.archive_intro);
    }

    @Override
    protected String emptyText() {
        return filter.isEmpty() ? getString(R.string.archive_empty) : getString(R.string.archive_no_match);
    }

    @Override
    protected void startLoading() {
        header = HeaderArchiveBinding.inflate(LayoutInflater.from(this));
        setHeader(header.getRoot());
        for (ArchiveFilter.Dimension d : ArchiveFilter.Dimension.values()) {
            Chip chip = new Chip(this);
            chip.setCheckable(false);
            chip.setOnClickListener(v -> chooseValue(d));
            chip.setOnCloseIconClickListener(v -> {
                filter = filter.with(d, null);
                render();
            });
            chips.put(d, chip);
            header.filterChips.addView(chip);
        }
        header.searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filter = filter.withQuery(s.toString());
                render();
            }
        });
        User me = currentUser();
        if (me != null && me.getRole() == Role.COORDINATOR) {
            header.archiveButton.setVisibility(View.VISIBLE);
            header.archiveButton.setOnClickListener(v -> pickProjectToArchive(me));
        }
        sub = ServiceLocator.get(this).archiveRepository().observeArchive(new Callback<List<ArchiveProject>>() {
            @Override
            public void onSuccess(List<ArchiveProject> list) {
                all.clear();
                all.addAll(list);
                render();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        });
    }

    private void render() {
        for (Map.Entry<ArchiveFilter.Dimension, Chip> e : chips.entrySet()) {
            String v = filter.get(e.getKey());
            e.getValue().setText(v == null ? e.getKey().label : e.getKey().label + ": " + v);
            e.getValue().setCloseIconVisible(v != null);
        }
        List<RecordItem> items = new ArrayList<>();
        for (ArchiveProject p : filter.apply(all)) {
            String sub = p.getDomain() + (p.getSupervisorName().isEmpty() ? "" : "  ·  " + p.getSupervisorName());
            items.add(new RecordItem(p.getId(), p.getTitle(), sub, String.join(", ", p.stack()),
                    String.valueOf(p.getYear()), R.color.orbit_cyan, null, false));
        }
        showItems(items);
        binding.count.setText(getString(R.string.archive_count, items.size(), all.size()));
    }

    private void chooseValue(ArchiveFilter.Dimension d) {
        List<String> values = new ArrayList<>();
        values.add("Any");
        values.addAll(ArchiveFilter.options(all, d));
        String[] arr = values.toArray(new String[0]);
        String current = filter.get(d);
        int checked = current == null ? 0 : Math.max(0, values.indexOf(current));
        new MaterialAlertDialogBuilder(this)
                .setTitle(d.label)
                .setSingleChoiceItems(arr, checked, (dialog, which) -> {
                    filter = filter.with(d, arr[which]);
                    render();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** Coordinator: choose one approved, not yet archived project. */
    private void pickProjectToArchive(User me) {
        if (archiving) return;
        header.archiveButton.setEnabled(false);
        final Subscription[] once = {Subscription.NONE};
        once[0] = ServiceLocator.get(this).proposalRepository().observeByStatus(ProposalStatus.APPROVED,
                new Callback<List<Proposal>>() {
                    @Override
                    public void onSuccess(List<Proposal> approved) {
                        once[0].cancel();
                        header.archiveButton.setEnabled(true);
                        Set<String> done = new HashSet<>();
                        for (ArchiveProject p : all) done.add(p.getId());
                        List<Proposal> candidates = new ArrayList<>();
                        for (Proposal p : approved) if (!done.contains(p.getId())) candidates.add(p);
                        if (candidates.isEmpty()) {
                            toast(getString(R.string.archive_nothing_to_add));
                            return;
                        }
                        String[] labels = new String[candidates.size()];
                        for (int i = 0; i < labels.length; i++) {
                            labels[i] = candidates.get(i).getTitle() + "  ·  " + candidates.get(i).getGroupName();
                        }
                        new MaterialAlertDialogBuilder(ArchiveActivity.this)
                                .setTitle(R.string.action_archive_project)
                                .setItems(labels, (dialog, which) -> archive(me, candidates.get(which)))
                                .setNegativeButton(R.string.action_cancel, null)
                                .show();
                    }

                    @Override
                    public void onError(AppError error) {
                        once[0].cancel();
                        header.archiveButton.setEnabled(true);
                        toast(error.getMessage());
                    }
                });
    }

    private void archive(User me, Proposal p) {
        archiving = true;                                     // a double tap sends one request
        header.archiveButton.setEnabled(false);
        int year = Calendar.getInstance().get(Calendar.YEAR);
        ServiceLocator.get(this).archiveRepository().archiveApprovedProject(me, p.getId(), year, new Callback<Boolean>() {
            @Override
            public void onSuccess(Boolean created) {
                archiving = false;
                header.archiveButton.setEnabled(true);
                if (created) com.fyporbit.app.ui.widget.ConfettiView.celebrate(ArchiveActivity.this);
                toast(getString(created ? R.string.archive_added : R.string.archive_already, p.getTitle()));
            }

            @Override
            public void onError(AppError error) {
                archiving = false;
                header.archiveButton.setEnabled(true);
                toast(error.getMessage());
            }
        });
    }

    @Override
    public void onOpen(RecordItem item) {
        startActivity(ArchiveDetailActivity.intent(this, item.id));
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }
}
