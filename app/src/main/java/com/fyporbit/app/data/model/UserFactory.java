package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Factory pattern: turns a raw Firestore map into the correct User subclass.
 * Pure Java (no Firebase types) so it can be unit tested on the PC.
 */
public final class UserFactory {

    private UserFactory() {
        // static helper only
    }

    public static User fromMap(String uid, @Nullable Map<String, Object> data) throws ProfileException {
        if (data == null) {
            throw new ProfileException(ProfileException.Reason.MISSING,
                    "No FYP Orbit profile exists for this account.");
        }
        if ("pending".equals(asString(data.get("role"))) && "rejected".equals(asString(data.get("status")))) {
            throw new ProfileException(ProfileException.Reason.INACTIVE,
                    "Your staff access request was not approved. Contact the FYP coordinator.");
        }
        Object active = data.get("active");
        if (Boolean.FALSE.equals(active)) {
            throw new ProfileException(ProfileException.Reason.INACTIVE,
                    "This account has been deactivated by the department.");
        }
        Role role = Role.fromStoredValue(asString(data.get("role")));
        if (role == null) {
            throw new ProfileException(ProfileException.Reason.UNKNOWN_ROLE,
                    "This profile has no valid role. Contact the coordinator.");
        }
        String name = asString(data.get("name"));
        String email = asString(data.get("email"));
        if (isBlank(uid) || isBlank(name) || isBlank(email)) {
            throw new ProfileException(ProfileException.Reason.INVALID_FIELDS,
                    "This profile is incomplete. Contact the coordinator.");
        }

        switch (role) {
            case STUDENT:
                return new Student(uid, name, email, asStringList(data.get("skills")), asString(data.get("groupId")));
            case SUPERVISOR:
                return new Supervisor(uid, name, email, asInt(data.get("maxGroups"), Supervisor.DEFAULT_MAX_GROUPS),
                        asStringList(data.get("expertise")), !Boolean.FALSE.equals(data.get("available")));
            case FACULTY:
                return new Faculty(uid, name, email, asStringList(data.get("expertise")),
                        !Boolean.FALSE.equals(data.get("available")));
            case COMMITTEE:
                return new CommitteeMember(uid, name, email);
            case COORDINATOR:
                return new Coordinator(uid, name, email);
            case PENDING:
                Role requested = Role.fromStoredValue(asString(data.get("requestedRole")));
                if (requested == null || !requested.isRequestableStaffRole()) {
                    throw new ProfileException(ProfileException.Reason.INVALID_FIELDS,
                            "This staff request is incomplete. Register again.");
                }
                String dept = asString(data.get("department"));
                String staffId = asString(data.get("staffId"));
                return new PendingStaff(uid, name, email, requested, dept == null ? "" : dept,
                        staffId == null ? "" : staffId, asStringList(data.get("expertise")));
            default:
                throw new ProfileException(ProfileException.Reason.UNKNOWN_ROLE, "Unsupported role.");
        }
    }

    @Nullable
    private static String asString(Object value) {
        return value instanceof String ? (String) value : null;
    }

    private static boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }

    private static int asInt(Object value, int fallback) {
        return value instanceof Number ? ((Number) value).intValue() : fallback;
    }

    private static List<String> asStringList(Object value) {
        List<String> out = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                if (item instanceof String) out.add((String) item);
            }
        }
        return out;
    }
}
