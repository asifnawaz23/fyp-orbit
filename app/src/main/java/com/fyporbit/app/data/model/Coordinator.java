package com.fyporbit.app.data.model;

import androidx.annotation.NonNull;

import com.fyporbit.app.R;

import java.util.Arrays;
import java.util.List;

/** The coordinator owns the archive, academic schedule and grade publication. */
public class Coordinator extends User {

    public Coordinator(@NonNull String uid, @NonNull String name, @NonNull String email) {
        super(uid, name, email);
    }

    @Override
    public Role getRole() {
        return Role.COORDINATOR;
    }

    @Override
    public String getFocusLine() {
        return "Manage the archive, defenses and published results";
    }

    @Override
    public List<DashboardTile> getDashboardTiles() {
        return Arrays.asList(
                DashboardTile.ready(Module.STAFF_REQUESTS, "Staff Requests", "Approve teacher & faculty access", R.drawable.ic_tile_profile),
                DashboardTile.ready(Module.PIPELINE, "Proposal Pipeline", "Live status of every proposal", R.drawable.ic_tile_chart),
                DashboardTile.ready(Module.ARCHIVE, "Archive", "Filter by year, domain and tech", R.drawable.ic_tile_archive),
                DashboardTile.ready(Module.TRENDS, "Topic Trends", "Live charts across cohorts", R.drawable.ic_tile_chart),
                DashboardTile.ready(Module.SIMILARITY, "Similarity Check", "Near matches with reasons", R.drawable.ic_tile_ai),
                DashboardTile.ready(Module.DEFENSE, "Defense Schedule", "Panels with conflict checks", R.drawable.ic_tile_calendar),
                DashboardTile.ready(Module.GRADES, "Grades & Reports", "Publish and export PDF", R.drawable.ic_tile_grade),
                DashboardTile.ready(Module.WORKLOAD, "Staff Workload", "Groups and panels per teacher", R.drawable.ic_tile_chart),
                DashboardTile.ready(Module.ANNOUNCEMENTS, "Announcements", "Notify students and staff", R.drawable.ic_tile_chat));
    }
}
