package com.fyporbit.app.ui.committee;

import android.view.LayoutInflater;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.databinding.HeaderDonutBinding;
import com.fyporbit.app.ui.chart.ChartSegment;
import com.fyporbit.app.ui.common.Formats;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.common.StatusStyle;
import com.fyporbit.app.ui.proposal.ProposalDetailActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Committee / coordinator: live donut of proposal statuses across the cohort, with counts and the list. */
public class PipelineActivity extends RecordListActivity {

    private Subscription sub = Subscription.NONE;
    private HeaderDonutBinding header;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COMMITTEE, Role.COORDINATOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.pipeline_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.pipeline_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.pipeline_empty);
    }

    @Override
    protected void startLoading() {
        header = HeaderDonutBinding.inflate(LayoutInflater.from(this));
        setHeader(header.getRoot());
        sub = ServiceLocator.get(this).proposalRepository().observeAll(new Callback<List<Proposal>>() {
            @Override
            public void onSuccess(List<Proposal> list) {
                render(list);
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        });
    }

    private void render(List<Proposal> list) {
        Map<ProposalStatus, Integer> counts = new EnumMap<>(ProposalStatus.class);
        for (Proposal p : list) counts.merge(p.getStatus(), 1, Integer::sum);
        List<ChartSegment> segs = new ArrayList<>();
        StringBuilder legend = new StringBuilder();
        for (ProposalStatus s : new ProposalStatus[]{ProposalStatus.APPROVED, ProposalStatus.SUBMITTED,
                ProposalStatus.CHANGES_REQUESTED, ProposalStatus.REJECTED}) {
            int n = counts.containsKey(s) ? counts.get(s) : 0;
            segs.add(new ChartSegment(s.getLabel(), n, getColor(StatusStyle.color(s)), String.valueOf(n)));
            if (legend.length() > 0) legend.append("   ");
            legend.append("● ").append(s.getLabel()).append(' ').append(n);
        }
        int approved = counts.containsKey(ProposalStatus.APPROVED) ? counts.get(ProposalStatus.APPROVED) : 0;
        header.donut.setData(segs, String.valueOf(list.size()),
                getString(R.string.pipeline_sub, approved));
        header.legend.setText(legend);

        List<Proposal> sorted = new ArrayList<>(list);
        sorted.sort((a, b) -> Long.compare(b.getSubmittedAtMillis(), a.getSubmittedAtMillis()));
        List<RecordItem> items = new ArrayList<>();
        for (Proposal p : sorted) {
            items.add(new RecordItem(p.getId(), p.getTitle(), p.getGroupName() + "  ·  " + p.getDomain(),
                    "Revision " + p.getCurrentRevision() + "  ·  " + Formats.dateTime(p.getSubmittedAtMillis()),
                    p.getStatus().getLabel(), StatusStyle.color(p.getStatus()), null, false));
        }
        showItems(items);
    }

    @Override
    public void onOpen(RecordItem item) {
        startActivity(ProposalDetailActivity.intent(this, item.id));
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }
}
