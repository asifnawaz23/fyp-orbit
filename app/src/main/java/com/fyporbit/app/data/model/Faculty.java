package com.fyporbit.app.data.model;

import androidx.annotation.NonNull;

import com.fyporbit.app.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Faculty maintain their expertise and availability so the committee can assign fairly. */
public class Faculty extends User {

    private final List<String> expertise;
    private final boolean available;

    public Faculty(@NonNull String uid, @NonNull String name, @NonNull String email,
                   List<String> expertise, boolean available) {
        super(uid, name, email);
        this.expertise = expertise == null ? new ArrayList<>() : new ArrayList<>(expertise);
        this.available = available;
    }

    public List<String> getExpertise() {
        return Collections.unmodifiableList(expertise);
    }

    public boolean isAvailable() {
        return available;
    }

    @Override
    public Role getRole() {
        return Role.FACULTY;
    }

    @Override
    public String getFocusLine() {
        return available ? "You are open for supervision" : "You are marked unavailable";
    }

    @Override
    public List<DashboardTile> getDashboardTiles() {
        return Arrays.asList(
                DashboardTile.ready(Module.FACULTY_PROFILE, "Expertise & Availability", "Domains you can supervise", R.drawable.ic_tile_profile),
                DashboardTile.ready(Module.WORKLOAD, "Workload", "Your current responsibilities", R.drawable.ic_tile_chart),
                DashboardTile.ready(Module.PANELS, "Defense Panels", "Enter rubric marks", R.drawable.ic_tile_grade),
                DashboardTile.ready(Module.ANNOUNCEMENTS, "Announcements", "Department notices", R.drawable.ic_tile_chat),
                DashboardTile.ready(Module.ARCHIVE, "Project Archive", "Past projects by domain", R.drawable.ic_tile_archive));
    }
}
