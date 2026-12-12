package com.fyporbit.app.ui.grading;

import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.concurrent.AppExecutors;
import com.fyporbit.app.core.grading.GradeCalculator;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.PublishedResult;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.databinding.HeaderBarChartBinding;
import com.fyporbit.app.ui.chart.ChartSegment;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;
import com.fyporbit.app.ui.report.ReportPdf;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Coordinator: every scheduled group with its grading state, a live grade-distribution chart of the
 * published results, and the results PDF. Open a group to check its marks and publish.
 */
public class GradesActivity extends RecordListActivity {

    private final List<Subscription> subs = new ArrayList<>();
    private final List<Defense> defenses = new ArrayList<>();
    private final Map<String, PublishedResult> results = new HashMap<>();
    private HeaderBarChartBinding chart;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.COORDINATOR, Role.COMMITTEE));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.grades_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.grades_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.defense_empty);
    }

    @Override
    protected void startLoading() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        chart = HeaderBarChartBinding.inflate(LayoutInflater.from(this), header, true);
        AppCompatButton pdf = (AppCompatButton) LayoutInflater.from(this).inflate(R.layout.header_action_button, header, false);
        pdf.setText(R.string.action_results_pdf);
        pdf.setOnClickListener(v -> exportPdf());
        header.addView(pdf);
        AppCompatButton csv = (AppCompatButton) LayoutInflater.from(this).inflate(R.layout.header_action_button, header, false);
        csv.setText(R.string.action_results_csv);
        csv.setOnClickListener(v -> exportCsv());
        header.addView(csv);
        setHeader(header);
        ServiceLocator sl = ServiceLocator.get(this);
        subs.add(sl.defenseRepository().observeAllDefenses(new Callback<List<Defense>>() {
            @Override
            public void onSuccess(List<Defense> list) {
                defenses.clear();
                defenses.addAll(list);
                render();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
        subs.add(sl.defenseRepository().observeAllResults(new Callback<List<PublishedResult>>() {
            @Override
            public void onSuccess(List<PublishedResult> list) {
                results.clear();
                for (PublishedResult r : list) results.put(r.getGroupId(), r);
                render();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        }));
    }

    private void render() {
        Map<String, Integer> bands = new LinkedHashMap<>();
        for (String b : Arrays.asList("A", "B", "C", "D", "F")) bands.put(b, 0);
        for (PublishedResult r : results.values()) bands.merge(GradeCalculator.band(r.getLetter()), 1, Integer::sum);
        int total = results.size();
        int[] colors = {R.color.status_success, R.color.orbit_violet, R.color.orbit_amber, R.color.orbit_cyan, R.color.status_error};
        List<ChartSegment> bars = new ArrayList<>();
        int i = 0;
        for (Map.Entry<String, Integer> e : bands.entrySet()) {
            float pct = total == 0 ? 0 : e.getValue() * 100f / total;
            bars.add(new ChartSegment(getString(R.string.grade_band, e.getKey()), pct, getColor(colors[i++]), String.valueOf(e.getValue())));
        }
        chart.chartTitle.setText(getString(R.string.grades_chart_title, total));
        chart.barChart.setData(bars, getString(R.string.grades_none));

        List<RecordItem> items = new ArrayList<>();
        for (Defense d : defenses) {
            PublishedResult r = results.get(d.getGroupId());
            items.add(new RecordItem(d.getGroupId(), d.getGroupName(), d.getProjectTitle(),
                    r == null ? getString(R.string.grades_draft_hint) : getString(R.string.grade_published, r.summary()),
                    r == null ? getString(R.string.grades_status_draft) : r.getLetter(),
                    r == null ? R.color.orbit_amber : R.color.status_success, null, false));
        }
        showItems(items);
    }

    @Override
    public void onOpen(RecordItem item) {
        startActivity(GradeSheetActivity.intent(this, item.id));
    }

    /** Results as a CSV file, shared to Sheets / Excel / email. */
    private void exportCsv() {
        List<PublishedResult> copy = new ArrayList<>(results.values());
        copy.sort((a, b) -> a.getGroupName().compareTo(b.getGroupName()));
        try {
            File dir = new File(getCacheDir(), "pdf");
            if (!dir.exists() && !dir.mkdirs()) throw new java.io.IOException("no folder");
            File f = new File(dir, "fyp-results.csv");
            try (java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(f),
                    java.nio.charset.StandardCharsets.UTF_8)) {
                w.write(com.fyporbit.app.core.grading.CsvExport.results(copy));
            }
            android.net.Uri uri = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".files", f);
            startActivity(android.content.Intent.createChooser(new android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType("text/csv").putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), f.getName()));
        } catch (java.io.IOException e) {
            toast(getString(R.string.pdf_failed));
        }
    }

    private void exportPdf() {
        List<PublishedResult> copy = new ArrayList<>(results.values());
        copy.sort((a, b) -> a.getGroupName().compareTo(b.getGroupName()));
        AppExecutors.get().io().execute(() -> {
            File f;
            try {
                f = ReportPdf.resultsSummary(getApplicationContext(), copy);
            } catch (java.io.IOException e) {
                f = null;
            }
            final File file = f;
            AppExecutors.get().main().execute(() -> {
                if (isFinishing()) return;
                if (file == null) toast(getString(R.string.pdf_failed));
                else ReportPdf.open(this, file);
            });
        });
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
