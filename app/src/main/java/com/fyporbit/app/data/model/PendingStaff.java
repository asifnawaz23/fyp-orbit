package com.fyporbit.app.data.model;

import androidx.annotation.NonNull;

import com.fyporbit.app.R;

import java.util.Collections;
import java.util.List;

/**
 * A teacher who registered and is waiting for the coordinator to approve their staff access.
 * Another User subclass: the dashboard shows it correctly without any "if pending" code (polymorphism),
 * and firestore.rules give the "pending" role no access to groups, proposals or tasks.
 */
public class PendingStaff extends User {

    private final Role requestedRole;
    private final String department;
    private final String staffId;
    private final List<String> expertise;

    public PendingStaff(@NonNull String uid, @NonNull String name, @NonNull String email,
                        Role requestedRole, String department) {
        this(uid, name, email, requestedRole, department, "", Collections.emptyList());
    }

    public PendingStaff(@NonNull String uid, @NonNull String name, @NonNull String email,
                        Role requestedRole, String department, String staffId, List<String> expertise) {
        super(uid, name, email);
        this.requestedRole = requestedRole;
        this.department = department;
        this.staffId = staffId == null ? "" : staffId;
        this.expertise = expertise == null ? Collections.emptyList() : new java.util.ArrayList<>(expertise);
    }

    public String getStaffId() {
        return staffId;
    }

    public List<String> getExpertise() {
        return Collections.unmodifiableList(expertise);
    }

    public Role getRequestedRole() {
        return requestedRole;
    }

    public String getDepartment() {
        return department;
    }

    @Override
    public Role getRole() {
        return Role.PENDING;
    }

    @Override
    public String getFocusLine() {
        return "Your " + requestedRole.getDisplayName().toLowerCase(java.util.Locale.ROOT)
                + " access request is waiting for the FYP coordinator's approval.";
    }

    @Override
    public List<DashboardTile> getDashboardTiles() {
        return Collections.singletonList(new DashboardTile(Module.ANNOUNCEMENTS, "Announcements",
                "Visible after approval", R.drawable.ic_tile_chat, "approval"));
    }
}
