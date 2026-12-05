package com.fyporbit.app.ui.insight;

import android.view.LayoutInflater;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.insight.TopicTrends;
import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.databinding.HeaderBarChartBinding;
import com.fyporbit.app.ui.chart.ChartSegment;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Topic trends: archived projects plus this year's live proposals, counted per domain (bar chart)
 * and per year (list). A live proposal that is already archived is counted once.
 */
public class TrendsActivity extends RecordListActivity {

    private final List<Subscription> subs = new ArrayList<>();
    private HeaderBarChartBinding header;
    @Nullable private List<ArchiveProject> archive;
    @Nullable private List<Proposal> proposals;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COMMITTEE, Role.COORDINATOR));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.trends_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.trends_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.archive_empty);
    }

    @Override
    protected void startLoading() {
        header = HeaderBarChartBinding.inflate(LayoutInflater.from(this));
        setHeader(header.getRoot());
        ServiceLocator sl = ServiceLocator.get(this);
        subs.add(sl.archiveRepository().observeArchive(new Callback<List<ArchiveProject>>() {
            @Override
            public void onSuccess(List<ArchiveProject> list) {
                archive = list;
                render();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
        subs.add(sl.proposalRepository().observeAll(new Callback<List<Proposal>>() {
            @Override
            public void onSuccess(List<Proposal> list) {
                proposals = list;
                render();
            }

            @Override
            public void onError(AppError error) {
                proposals = Collections.emptyList();       // trends still work from the archive alone
                render();
            }
        }));
    }

    private void render() {
        if (archive == null || proposals == null) return;
        List<TopicTrends.Item> items = new ArrayList<>();
        Set<String> archived = new HashSet<>();
        for (ArchiveProject p : archive) {
            archived.add(p.getId());
            items.add(new TopicTrends.Item(p.getYear(), p.getDomain()));
        }
        Map<Integer, Integer> liveByYear = new LinkedHashMap<>();
        Calendar cal = Calendar.getInstance();
        for (Proposal p : proposals) {
            if (archived.contains(p.getId()) || p.getSubmittedAtMillis() == 0) continue;
            cal.setTimeInMillis(p.getSubmittedAtMillis());
            int year = cal.get(Calendar.YEAR);
            items.add(new TopicTrends.Item(year, p.getDomain()));
            liveByYear.merge(year, 1, Integer::sum);
        }
        TopicTrends t = new TopicTrends(items);

        int[] palette = {R.color.orbit_cyan, R.color.orbit_violet, R.color.orbit_amber, R.color.status_success};
        List<ChartSegment> bars = new ArrayList<>();
        int i = 0;
        for (TopicTrends.DomainTrend d : t.getDomains()) {
            String change = d.change > 0 ? "  +" + d.change : d.change < 0 ? "  " + d.change : "";
            bars.add(new ChartSegment(d.domain, t.percentOf(d), getColor(palette[i++ % palette.length]),
                    d.total + change));
        }
        List<Integer> years = t.getYears();
        String range = years.isEmpty() ? "" : years.get(0) + "-" + years.get(years.size() - 1);
        header.chartTitle.setText(getString(R.string.trends_chart_title, t.getTotalProjects(), range));
        header.barChart.setData(bars, getString(R.string.archive_empty));

        TopicTrends.DomainTrend rising = t.rising();
        binding.intro.setText(rising == null ? getString(R.string.trends_intro)
                : getString(R.string.trends_rising, rising.domain, rising.change,
                years.get(years.size() - 1), years.get(years.size() - 2)));

        List<RecordItem> rows = new ArrayList<>();
        for (int y = years.size() - 1; y >= 0; y--) {
            int year = years.get(y);
            List<String> parts = new ArrayList<>();
            int total = 0;
            for (TopicTrends.DomainTrend d : t.getDomains()) {
                Integer n = d.byYear.get(year);
                if (n != null) {
                    parts.add(d.domain + " " + n);
                    total += n;
                }
            }
            Integer live = liveByYear.get(year);
            rows.add(new RecordItem(String.valueOf(year), String.valueOf(year), String.join("  ·  ", parts),
                    live == null ? "Archived projects" : "Includes " + live + " live proposal" + (live == 1 ? "" : "s"),
                    total + (total == 1 ? " project" : " projects"), R.color.orbit_cyan, null, false));
        }
        showItems(rows);
    }

    @Override
    public void onOpen(RecordItem item) {
        startActivity(new android.content.Intent(this, ArchiveActivity.class));
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
