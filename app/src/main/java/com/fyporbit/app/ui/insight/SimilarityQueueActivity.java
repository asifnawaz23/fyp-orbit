package com.fyporbit.app.ui.insight;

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

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Committee "Similarity Check": every proposal, waiting ones first; tap for its explained insights. */
public class SimilarityQueueActivity extends RecordListActivity {

    private Subscription sub = Subscription.NONE;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COMMITTEE, Role.COORDINATOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.similarity_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.similarity_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.pipeline_empty);
    }

    @Override
    protected void startLoading() {
        sub = ServiceLocator.get(this).proposalRepository().observeAll(new Callback<List<Proposal>>() {
            @Override
            public void onSuccess(List<Proposal> list) {
                List<Proposal> sorted = new ArrayList<>(list);
                sorted.sort((a, b) -> {
                    boolean wa = a.getStatus() == ProposalStatus.SUBMITTED;
                    boolean wb = b.getStatus() == ProposalStatus.SUBMITTED;
                    if (wa != wb) return wa ? -1 : 1;
                    return Long.compare(b.getSubmittedAtMillis(), a.getSubmittedAtMillis());
                });
                List<RecordItem> items = new ArrayList<>();
                for (Proposal p : sorted) {
                    items.add(new RecordItem(p.getId(), p.getTitle(), p.getGroupName() + "  ·  " + p.getDomain(),
                            "Revision " + p.getCurrentRevision() + "  ·  " + Formats.dateTime(p.getSubmittedAtMillis()),
                            p.getStatus().getLabel(), StatusStyle.color(p.getStatus()), null, false));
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
        startActivity(ProposalInsightsActivity.intent(this, item.id));
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }
}
