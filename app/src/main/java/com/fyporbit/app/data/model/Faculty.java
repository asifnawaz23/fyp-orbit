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
                new DashboardTile("Expertise", "Domains you can supervise", R.drawable.ic_tile_profile, "P2"),
                new DashboardTile("Availability", "Open or pause new groups", R.drawable.ic_tile_calendar, "P2"),
                new DashboardTile("Workload", "Your current responsibilities", R.drawable.ic_tile_chart, "P6"),
                new DashboardTile("Announcements", "Department notices", R.drawable.ic_tile_chat, "P4"));
    }
}
