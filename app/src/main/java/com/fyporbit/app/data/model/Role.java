package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

/**
 * The five FYP Orbit roles plus PENDING. The stored value is the exact string in Firestore users/{uid}.role.
 * Self-registration can create only "student" or "pending" (a staff request); real staff roles are granted
 * by the coordinator's approval or a trusted admin (see firestore.rules).
 */
public enum Role {
    STUDENT("student", "Student"),
    COMMITTEE("committee", "Committee"),
    SUPERVISOR("supervisor", "Supervisor"),
    FACULTY("faculty", "Faculty"),
    COORDINATOR("coordinator", "Coordinator"),
    /** A teacher who asked for staff access; no permissions until the coordinator approves. */
    PENDING("pending", "Pending staff");

    private final String storedValue;
    private final String displayName;

    Role(String storedValue, String displayName) {
        this.storedValue = storedValue;
        this.displayName = displayName;
    }

    public String getStoredValue() {
        return storedValue;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Roles a teacher may request on the staff registration form. */
    public static Role[] requestableStaffRoles() {
        return new Role[]{FACULTY, SUPERVISOR, COMMITTEE};
    }

    public boolean isRequestableStaffRole() {
        return this == FACULTY || this == SUPERVISOR || this == COMMITTEE;
    }

    /** Returns null for unknown or missing values so callers must handle a broken profile explicitly. */
    @Nullable
    public static Role fromStoredValue(@Nullable String value) {
        if (value == null) return null;
        for (Role role : values()) {
            if (role.storedValue.equals(value.trim())) return role;
        }
        return null;
    }
}
