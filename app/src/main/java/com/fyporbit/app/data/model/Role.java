package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

/**
 * The five FYP Orbit roles. The stored value is the exact string kept in Firestore users/{uid}.role.
 * Only "student" can be self-created; every other role is provisioned by a trusted admin (see firestore.rules).
 */
public enum Role {
    STUDENT("student", "Student"),
    COMMITTEE("committee", "Committee"),
    SUPERVISOR("supervisor", "Supervisor"),
    FACULTY("faculty", "Faculty"),
    COORDINATOR("coordinator", "Coordinator");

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
