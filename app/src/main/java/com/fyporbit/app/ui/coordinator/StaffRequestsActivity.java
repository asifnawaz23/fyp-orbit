package com.fyporbit.app.ui.coordinator;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.PendingStaff;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Coordinator's staff portal: live list of teacher / faculty access requests. Approve gives the
 * requested role (and, for supervisors, a capacity record with the default cap of 3); Reject closes
 * the request. firestore.rules allow only the coordinator to do this, and only to the requested role.
 */
public class StaffRequestsActivity extends RecordListActivity {

    private Subscription sub = Subscription.NONE;
    private final Map<String, PendingStaff> byId = new HashMap<>();
    private boolean busy;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COORDINATOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.staff_requests_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.staff_requests_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.staff_requests_empty);
    }

    @Override
    protected void startLoading() {
        sub = ServiceLocator.get(this).userRepository().observePendingStaff(new Callback<List<PendingStaff>>() {
            @Override
            public void onSuccess(List<PendingStaff> list) {
                byId.clear();
                List<RecordItem> items = new ArrayList<>();
                for (PendingStaff p : list) {
                    byId.put(p.getUid(), p);
                    String id = p.getStaffId().isEmpty() ? "no staff ID" : "ID " + p.getStaffId();
                    String exp = p.getExpertise().isEmpty() ? "" : "  ·  " + String.join(", ", p.getExpertise());
                    items.add(new RecordItem(p.getUid(), p.getName(),
                            p.getEmail() + "\n" + p.getDepartment() + "  ·  " + id,
                            "Requested: " + p.getRequestedRole().getDisplayName() + exp,
                            p.getRequestedRole().getDisplayName(), R.color.orbit_cyan,
                            getString(R.string.action_review_request), !busy));
                }
                showItems(items);
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        });
    }

    @Override
    public void onOpen(RecordItem item) {
        onAction(item);
    }

    @Override
    public void onAction(RecordItem item) {
        PendingStaff p = byId.get(item.id);
        User me = currentUser();
        if (p == null || me == null || busy) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(p.getName())
                .setMessage(getString(R.string.staff_review_message, p.getRequestedRole().getDisplayName(),
                        p.getDepartment(), p.getEmail()))
                .setNeutralButton(R.string.action_cancel, null)
                .setNegativeButton(R.string.action_reject, (d, w) -> decide(me, p, false))
                .setPositiveButton(getString(R.string.action_approve_as, p.getRequestedRole().getDisplayName()),
                        (d, w) -> decide(me, p, true))
                .show();
    }

    private void decide(User me, PendingStaff p, boolean approve) {
        busy = true;
        Callback<Void> done = new Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                busy = false;
                if (approve) com.fyporbit.app.ui.widget.ConfettiView.celebrate(StaffRequestsActivity.this);
                toast(getString(approve ? R.string.staff_approved : R.string.staff_rejected, p.getName()));
            }

            @Override
            public void onError(AppError error) {
                busy = false;
                toast(error.getMessage());
            }
        };
        if (approve) ServiceLocator.get(this).userRepository().approveStaff(me, p, done);
        else ServiceLocator.get(this).userRepository().rejectStaff(me, p, done);
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }
}
