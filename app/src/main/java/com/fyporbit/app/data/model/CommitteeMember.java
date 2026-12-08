package com.fyporbit.app.data.model;

import androidx.annotation.NonNull;

import com.fyporbit.app.R;

import java.util.Arrays;
import java.util.List;

/** Committee members review proposals and assign supervisors within capacity. */
public class CommitteeMember extends User {

    public CommitteeMember(@NonNull String uid, @NonNull String name, @NonNull String email) {
        super(uid, name, email);
    }

    @Override
    public Role getRole() {
        return Role.COMMITTEE;
    }

    @Override
    public String getFocusLine() {
        return "Review pending proposals and allocate supervisors";
    }

    @Override
    public List<DashboardTile> getDashboardTiles() {
        return Arrays.asList(
                DashboardTile.ready(Module.REVIEW_QUEUE, "Review Queue", "Submitted proposals, oldest first", R.drawable.ic_tile_proposal),
                DashboardTile.ready(Module.ALLOCATION, "Allocation", "Assign supervisors within capacity", R.drawable.ic_tile_group),
                DashboardTile.ready(Module.SIMILARITY, "Similarity Check", "Near matches with reasons", R.drawable.ic_tile_ai),
                DashboardTile.ready(Module.MATCHING, "Advisory Matching", "Gale-Shapley supervisor suggestions", R.drawable.ic_tile_group),
                DashboardTile.ready(Module.TRENDS, "Topic Trends", "Domains across the years", R.drawable.ic_tile_chart),
                DashboardTile.ready(Module.ARCHIVE, "Project Archive", "Past projects with filters", R.drawable.ic_tile_archive),
                DashboardTile.ready(Module.PIPELINE, "Pipeline Charts", "Live proposal status counts", R.drawable.ic_tile_chart),
                DashboardTile.ready(Module.PANELS, "Defense Panels", "Enter rubric marks", R.drawable.ic_tile_grade),
                DashboardTile.ready(Module.GRADES, "Grades & Reports", "Results and grade charts", R.drawable.ic_tile_chart),
                DashboardTile.ready(Module.ANNOUNCEMENTS, "Announcements", "Post notices to students or staff", R.drawable.ic_tile_chat));
    }
}
