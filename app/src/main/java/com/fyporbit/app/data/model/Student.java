package com.fyporbit.app.data.model;

import androidx.annotation.NonNull;

import com.fyporbit.app.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** A student owns group submissions: group, proposal, revisions and assigned tasks. */
public class Student extends User {

    private final List<String> skills;

    public Student(@NonNull String uid, @NonNull String name, @NonNull String email, List<String> skills) {
        super(uid, name, email);
        this.skills = skills == null ? new ArrayList<>() : new ArrayList<>(skills);
    }

    /** Defensive copy: callers cannot change the student's skills from outside. */
    public List<String> getSkills() {
        return Collections.unmodifiableList(skills);
    }

    @Override
    public Role getRole() {
        return Role.STUDENT;
    }

    @Override
    public String getFocusLine() {
        return "Form your group and launch your proposal";
    }

    @Override
    public List<DashboardTile> getDashboardTiles() {
        return Arrays.asList(
                new DashboardTile("My Group", "Create or join with an invite", R.drawable.ic_tile_group, "P2"),
                new DashboardTile("Proposal", "Submit, revise and track versions", R.drawable.ic_tile_proposal, "P2"),
                new DashboardTile("Tasks", "Your assigned work and deadlines", R.drawable.ic_tile_tasks, "P3"),
                new DashboardTile("Meetings", "Join calls and check in by QR", R.drawable.ic_tile_meeting, "P4"),
                new DashboardTile("Group Chat", "Talk with members and supervisor", R.drawable.ic_tile_chat, "P4"),
                new DashboardTile("Results", "Published grades and reports", R.drawable.ic_tile_grade, "P6"));
    }
}
