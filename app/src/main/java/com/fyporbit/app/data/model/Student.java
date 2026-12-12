package com.fyporbit.app.data.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fyporbit.app.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** A student owns group submissions: group, proposal, revisions and assigned tasks. */
public class Student extends User {

    private final List<String> skills;
    @Nullable
    private final String groupId;

    public Student(@NonNull String uid, @NonNull String name, @NonNull String email, List<String> skills) {
        this(uid, name, email, skills, null);
    }

    public Student(@NonNull String uid, @NonNull String name, @NonNull String email, List<String> skills,
                   @Nullable String groupId) {
        super(uid, name, email);
        this.skills = skills == null ? new ArrayList<>() : new ArrayList<>(skills);
        this.groupId = groupId;
    }

    /** The one group this student belongs to, or null before creating/joining. */
    @Nullable
    public String getGroupId() {
        return groupId;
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
        return "Start a group, or join one with a code";
    }

    @Override
    public List<DashboardTile> getDashboardTiles() {
        return Arrays.asList(
                DashboardTile.ready(Module.GROUP_AND_PROPOSAL, "Group & Proposal", "Create or join, submit and revise", R.drawable.ic_tile_group),
                DashboardTile.ready(Module.GROUP_FINDER, "Group Finder", "Find a team or a teammate", R.drawable.ic_tile_group),
                DashboardTile.ready(Module.WORKSPACE, "Workspace", "Tasks, milestones and live progress", R.drawable.ic_tile_tasks),
                DashboardTile.ready(Module.VIVA, "Viva Coach", "Practise your viva, by voice", R.drawable.ic_tile_ai),
                DashboardTile.ready(Module.HELP_DESK, "Help Desk", "Stuck? Need time? To-dos", R.drawable.ic_tile_chat),
                DashboardTile.ready(Module.PLANNER, "Auto Planner", "Roadmap to your defense", R.drawable.ic_tile_calendar),
                DashboardTile.ready(Module.MEETINGS, "Meetings", "Join calls and check in by QR", R.drawable.ic_tile_meeting),
                DashboardTile.ready(Module.CHAT, "Group Chat", "Talk with members and supervisor", R.drawable.ic_tile_chat),
                DashboardTile.ready(Module.IDEAS, "Idea Lab", "Check your idea, get starter ideas", R.drawable.ic_tile_ai),
                DashboardTile.ready(Module.ARCHIVE, "Project Archive", "Past projects by year and tech", R.drawable.ic_tile_archive),
                DashboardTile.ready(Module.ANNOUNCEMENTS, "Announcements", "Notices from the department", R.drawable.ic_tile_calendar),
                DashboardTile.ready(Module.RESULTS, "Results & Badges", "Result, readiness and badges", R.drawable.ic_tile_grade));
    }
}
