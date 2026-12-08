package com.fyporbit.app.data.model;

import androidx.annotation.NonNull;

import com.fyporbit.app.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** A supervisor guides the groups the committee assigned, up to a configurable cap. */
public class Supervisor extends User {

    public static final int DEFAULT_MAX_GROUPS = 3;

    private final int maxGroups;
    private final List<String> expertise;
    private final boolean available;

    public Supervisor(@NonNull String uid, @NonNull String name, @NonNull String email, int maxGroups) {
        this(uid, name, email, maxGroups, new ArrayList<>(), true);
    }

    public Supervisor(@NonNull String uid, @NonNull String name, @NonNull String email, int maxGroups,
                      List<String> expertise, boolean available) {
        super(uid, name, email);
        this.maxGroups = maxGroups > 0 ? maxGroups : DEFAULT_MAX_GROUPS;
        this.expertise = expertise == null ? new ArrayList<>() : new ArrayList<>(expertise);
        this.available = available;
    }

    public List<String> getExpertise() {
        return Collections.unmodifiableList(expertise);
    }

    public boolean isAvailable() {
        return available;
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
                DashboardTile.ready(Module.ASSIGNED_GROUPS, "Assigned Groups", "Your groups and their proposals", R.drawable.ic_tile_group),
                DashboardTile.ready(Module.FACULTY_PROFILE, "Expertise", "Domains and availability", R.drawable.ic_tile_profile),
                DashboardTile.ready(Module.TASKS, "Task Reviews", "Approve work or request changes", R.drawable.ic_tile_tasks),
                DashboardTile.ready(Module.LATE_WORK, "Late Work", "Overdue tasks and milestones", R.drawable.ic_tile_calendar),
                DashboardTile.ready(Module.SUPERVISOR_MEETINGS, "Meetings & Chat", "Open a group to host calls, QR attendance and chat", R.drawable.ic_tile_meeting),
                DashboardTile.ready(Module.ANNOUNCEMENTS, "Announcements", "Notices from the department", R.drawable.ic_tile_chat),
                DashboardTile.ready(Module.CHARTS, "Analytics", "Live charts per group", R.drawable.ic_tile_chart),
                DashboardTile.ready(Module.PANELS, "Defense Panels", "Enter rubric marks", R.drawable.ic_tile_grade),
                DashboardTile.ready(Module.WORKLOAD, "Workload", "Groups and panels", R.drawable.ic_tile_calendar),
                DashboardTile.ready(Module.ARCHIVE, "Project Archive", "Past projects you and others guided", R.drawable.ic_tile_archive));
    }
}
