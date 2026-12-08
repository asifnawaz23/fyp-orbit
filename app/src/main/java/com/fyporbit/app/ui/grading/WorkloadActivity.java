package com.fyporbit.app.ui.grading;

import android.view.LayoutInflater;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.analytics.Workload;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.SupervisorLoad;
import com.fyporbit.app.data.model.SupervisorOption;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.HeaderBarChartBinding;
import com.fyporbit.app.ui.chart.ChartSegment;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Workload. The coordinator sees every staff member (groups + upcoming panels) to share panel duty fairly;
 * a teacher sees their own load: supervised groups and the panels they sit on.
 */
public class WorkloadActivity extends RecordListActivity {

    private final List<Subscription> subs = new ArrayList<>();
    private HeaderBarChartBinding chart;
    private Map<String, String> staff = Collections.emptyMap();
    private List<SupervisorLoad> loads = new ArrayList<>();
    private List<Defense> defenses = new ArrayList<>();
    private List<Group> myGroups = new ArrayList<>();
    private boolean coordinatorView;

    @Override
    protected String screenTitle() {
        return getString(R.string.workload_title);
    }

    @Override
    protected String screenIntro() {
        User me = currentUser();
        return getString(me != null && me.getRole() == Role.COORDINATOR ? R.string.workload_intro_all : R.string.workload_intro_mine);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.workload_empty);
    }

    @Override
    protected void startLoading() {
        User me = currentUser();
        if (me == null) return;
        chart = HeaderBarChartBinding.inflate(LayoutInflater.from(this));
        setHeader(chart.getRoot());
        ServiceLocator sl = ServiceLocator.get(this);
        coordinatorView = me.getRole() == Role.COORDINATOR;
        if (coordinatorView) {
            subs.add(sl.defenseRepository().observeStaff(cb(v -> staff = v)));
            subs.add(sl.allocationRepository().observeSupervisorOptions(cb(list -> {
                loads = new ArrayList<>();
                for (SupervisorOption o : list) loads.add(o.getLoad());
            })));
            subs.add(sl.defenseRepository().observeAllDefenses(cb(list -> defenses = list)));
        } else {
            Map<String, String> self = new LinkedHashMap<>();
            self.put(me.getUid(), me.getName());
            staff = self;
            subs.add(sl.defenseRepository().observeMyPanels(me.getUid(), cb(list -> defenses = list)));
            if (me.getRole() == Role.SUPERVISOR) {
                subs.add(sl.groupRepository().observeSupervisedGroups(me.getUid(), cb(list -> {
                    myGroups = list;
                    List<String> ids = new ArrayList<>();
                    for (Group g : list) ids.add(g.getId());
                    loads = Collections.singletonList(new SupervisorLoad(me.getUid(), 3, ids));
                })));
            }
        }
    }

    private <T> Callback<T> cb(java.util.function.Consumer<T> set) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                set.accept(value);
                render();
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        };
    }

    private void render() {
        long now = System.currentTimeMillis();
        List<Workload.Entry> entries = Workload.compute(staff, loads, defenses, now);
        int max = 1;
        for (Workload.Entry e : entries) max = Math.max(max, e.points);
        List<ChartSegment> bars = new ArrayList<>();
        List<RecordItem> items = new ArrayList<>();
        for (Workload.Entry e : entries) {
            String name = e.name.split(" · ")[0];
            int color = e.points >= 8 ? R.color.status_error : e.points >= 3 ? R.color.orbit_amber : R.color.status_success;
            bars.add(new ChartSegment(name, e.points * 100f / max, getColor(color), e.points + " pts"));
            items.add(new RecordItem(e.uid, name, e.describe(), getString(R.string.workload_points, e.points),
                    e.level(), color, null, false));
        }
        for (Group g : myGroups) {
            items.add(new RecordItem("g-" + g.getId(), g.getName(), getString(R.string.workload_supervising),
                    String.join(", ", g.describeMembers()), getString(R.string.workload_group), R.color.orbit_cyan, null, false));
        }
        for (Defense d : defenses) {
            if (d.endsAtMillis() <= now || coordinatorView) continue;     // teacher view: list my upcoming panels
            items.add(new RecordItem("d-" + d.getGroupId(), d.getGroupName(),
                    com.fyporbit.app.core.schedule.DefenseScheduler.clock(d.getStartsAtMillis()) + "  ·  " + d.getRoom(),
                    d.getProjectTitle(), getString(R.string.workload_panel), R.color.orbit_violet, null, false));
        }
        chart.chartTitle.setText(getString(R.string.workload_chart_title));
        chart.barChart.setData(bars, getString(R.string.workload_empty));
        showItems(items);
    }

    @Override
    public void onOpen(RecordItem item) {
        if (item.id.startsWith("d-")) startActivity(GradeSheetActivity.intent(this, item.id.substring(2)));
    }

    @Nullable
    @Override
    protected java.util.Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(java.util.EnumSet.of(Role.COORDINATOR, Role.SUPERVISOR, Role.FACULTY, Role.COMMITTEE));
    }

    @Override
    protected void onDestroy() {
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
