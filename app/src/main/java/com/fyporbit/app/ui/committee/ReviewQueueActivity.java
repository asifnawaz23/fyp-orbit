package com.fyporbit.app.ui.committee;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.ui.common.Formats;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.common.StatusStyle;
import com.fyporbit.app.ui.proposal.ProposalDetailActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Committee: live queue of submitted proposals, oldest first. Tap to open and decide. */
public class ReviewQueueActivity extends RecordListActivity {

    private Subscription sub = Subscription.NONE;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COMMITTEE, Role.COORDINATOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.queue_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.queue_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.queue_empty);
    }

    @Override
    protected void startLoading() {
        sub = ServiceLocator.get(this).proposalRepository().observeByStatus(ProposalStatus.SUBMITTED,
                new Callback<List<Proposal>>() {
                    @Override
                    public void onSuccess(List<Proposal> list) {
                        List<RecordItem> items = new ArrayList<>();
                        for (Proposal p : list) {
                            items.add(new RecordItem(p.getId(), p.getTitle(),
                                    p.getGroupName() + "  ·  " + p.getDomain(),
                                    "Revision " + p.getCurrentRevision() + "  ·  submitted " + Formats.dateTime(p.getSubmittedAtMillis()),
                                    p.getCurrentRevision() > 1 ? "Resubmitted" : "New",
                                    StatusStyle.color(p.getStatus()), getString(R.string.action_open_review), true));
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
