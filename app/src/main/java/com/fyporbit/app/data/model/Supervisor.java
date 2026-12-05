package com.fyporbit.app.data.model;

import androidx.annotation.NonNull;

import com.fyporbit.app.R;

import java.util.Arrays;
import java.util.List;

/** A supervisor guides the groups the committee assigned, up to a configurable cap. */
public class Supervisor extends User {

    public static final int DEFAULT_MAX_GROUPS = 3;

    private final int maxGroups;

    public Supervisor(@NonNull String uid, @NonNull String name, @NonNull String email, int maxGroups) {
        super(uid, name, email);
        this.maxGroups = maxGroups > 0 ? maxGroups : DEFAULT_MAX_GROUPS;
    }

    public int getMaxGroups() {
        return maxGroups;
    }

    @Override
    public Role getRole() {
        return Role.SUPERVISOR;
    }

    @Override
    public String getFocusLine() {
        return "Guide up to " + maxGroups + " groups and review their work";
    }

    @Override
    public List<DashboardTile> getDashboardTiles() {
        return Arrays.asList(
                new DashboardTile("Assigned Groups", "Compare progress side by side", R.drawable.ic_tile_group, "P2"),
                new DashboardTile("Task Reviews", "Approve work or request changes", R.drawable.ic_tile_tasks, "P3"),
                new DashboardTile("Late Work", "Overdue tasks and milestones", R.drawable.ic_tile_calendar, "P3"),
                new DashboardTile("Meetings", "Host calls and take attendance", R.drawable.ic_tile_meeting, "P4"),
                new DashboardTile("Analytics", "Live charts per group", R.drawable.ic_tile_chart, "P3"));
    }
}
