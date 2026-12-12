package com.fyporbit.app.ui.committee;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.SupervisorOption;
import com.fyporbit.app.data.repository.AllocationRepository;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.proposal.ProposalDetailActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Committee: approved groups and their supervisor. "Assign" opens the supervisors with live load
 * (e.g. "2/3 (1 free)"); full or unavailable supervisors cannot be chosen. The final word on the
 * cap is the transaction + firestore.rules, so two committee members can never overfill a slot.
 */
public class AllocationActivity extends RecordListActivity {

    private final List<Subscription> subs = new ArrayList<>();
    private final Map<String, Group> groups = new HashMap<>();
    private final List<Proposal> approved = new ArrayList<>();
    private final List<SupervisorOption> supervisors = new ArrayList<>();
    private boolean busy;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COMMITTEE));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.allocation_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.allocation_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.allocation_empty);
    }

    @Override
    protected void startLoading() {
        ServiceLocator locator = ServiceLocator.get(this);
        subs.add(locator.proposalRepository().observeByStatus(ProposalStatus.APPROVED, new Callback<List<Proposal>>() {
            @Override
            public void onSuccess(List<Proposal> list) {
                approved.clear();
                approved.addAll(list);
                rebuild();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
        subs.add(locator.groupRepository().observeAllGroups(new Callback<List<Group>>() {
            @Override
            public void onSuccess(List<Group> list) {
                groups.clear();
                for (Group g : list) groups.put(g.getId(), g);
                rebuild();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
        subs.add(locator.allocationRepository().observeSupervisorOptions(new Callback<List<SupervisorOption>>() {
            @Override
            public void onSuccess(List<SupervisorOption> list) {
                supervisors.clear();
                supervisors.addAll(list);
                rebuild();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
    }

    private void rebuild() {
        List<RecordItem> items = new ArrayList<>();
        for (Proposal p : approved) {
            Group g = groups.get(p.getId());
            if (g == null) continue;
            boolean assigned = g.hasSupervisor();
            items.add(new RecordItem(g.getId(), g.getName(), p.getTitle() + "  ·  " + p.getDomain(),
                    assigned ? "Supervisor: " + g.getSupervisorName() : "No supervisor yet",
                    assigned ? "Assigned" : "Needs supervisor",
                    assigned ? R.color.status_success : R.color.status_warning,
                    assigned ? getString(R.string.action_reassign) : getString(R.string.action_assign), !busy));
        }
        showItems(items);
    }

    @Override
    public void onOpen(RecordItem item) {
        startActivity(ProposalDetailActivity.intent(this, item.id));
    }

    @Override
    public void onAction(RecordItem item) {
        Group g = groups.get(item.id);
        if (g == null || busy) return;
        List<SupervisorOption> choices = new ArrayList<>();
        for (SupervisorOption o : supervisors) if (!o.getUid().equals(g.getSupervisorUid())) choices.add(o);
        if (choices.isEmpty()) {
            toast(getString(R.string.allocation_no_supervisors));
            return;
        }
        String[] labels = new String[choices.size()];
        for (int i = 0; i < choices.size(); i++) labels[i] = choices.get(i).describe();
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.allocation_choose, g.getName()))
                .setItems(labels, (d, which) -> {
                    SupervisorOption o = choices.get(which);
                    if (!o.canTakeGroup()) {
                        toast(getString(R.string.allocation_full, o.getName()));
                        return;
                    }
                    assign(g, o);
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void assign(Group g, SupervisorOption o) {
        busy = true;
        rebuild();
        AllocationRepository repo = ServiceLocator.get(this).allocationRepository();
        repo.assign(g.getId(), o.getUid(), o.getName(), new Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                busy = false;
                rebuild();
                com.fyporbit.app.ui.widget.ConfettiView.celebrate(AllocationActivity.this);
                com.fyporbit.app.ui.notice.Notify.members(AllocationActivity.this, currentUser(), g, "Supervisor assigned",
                        o.getName() + " now guides your group.");
                toast(getString(R.string.allocation_done, o.getName(), g.getName()));
            }

            @Override
            public void onError(AppError error) {
                busy = false;
                rebuild();
                toast(error.getMessage());
            }
        });
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
