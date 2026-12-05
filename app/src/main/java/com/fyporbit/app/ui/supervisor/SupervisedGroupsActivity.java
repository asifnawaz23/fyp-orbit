package com.fyporbit.app.ui.supervisor;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.proposal.ProposalDetailActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Supervisor: live list of groups assigned to me. A reassigned group disappears immediately. */
public class SupervisedGroupsActivity extends RecordListActivity {

    private Subscription sub = Subscription.NONE;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.SUPERVISOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.supervised_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.supervised_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.supervised_empty);
    }

    @Override
    protected void startLoading() {
        User me = currentUser();
        if (me == null) return;
        sub = ServiceLocator.get(this).groupRepository().observeSupervisedGroups(me.getUid(), new Callback<List<Group>>() {
            @Override
            public void onSuccess(List<Group> list) {
                List<RecordItem> items = new ArrayList<>();
                for (Group g : list) {
                    items.add(new RecordItem(g.getId(), g.getName(), String.join(", ", g.describeMembers()),
                            g.getMemberUids().size() + " of " + g.getMaxMembers() + " members",
                            "Assigned", R.color.status_success, getString(R.string.action_open_proposal), true));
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
        startActivity(ProposalDetailActivity.intent(this, item.id));
    }

    @Override
    public void onAction(RecordItem item) {
        onOpen(item);
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }
}
