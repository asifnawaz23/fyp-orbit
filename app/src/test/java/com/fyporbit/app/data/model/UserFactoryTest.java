package com.fyporbit.app.data.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class UserFactoryTest {

    private static Map<String, Object> profile(String role) {
        Map<String, Object> m = new HashMap<>();
        m.put("role", role);
        m.put("name", "Ayesha Khan");
        m.put("email", "a@example.edu");
        m.put("active", true);
        return m;
    }

    @Test
    public void eachStoredRole_buildsItsOwnSubclass() throws Exception {
        assertTrue(UserFactory.fromMap("u1", profile("student")) instanceof Student);
        assertTrue(UserFactory.fromMap("u1", profile("committee")) instanceof CommitteeMember);
        assertTrue(UserFactory.fromMap("u1", profile("supervisor")) instanceof Supervisor);
        assertTrue(UserFactory.fromMap("u1", profile("faculty")) instanceof Faculty);
        assertTrue(UserFactory.fromMap("u1", profile("coordinator")) instanceof Coordinator);
    }

    @Test
    public void polymorphism_everyRoleHasDifferentDashboard() throws Exception {
        Set<String> firstTiles = new HashSet<>();
        for (Role role : Role.values()) {
            if (role == Role.PENDING) continue; // covered by pendingStaffNeedsARequestedRole
            User user = UserFactory.fromMap("u1", profile(role.getStoredValue()));
            assertEquals(role, user.getRole());
            assertFalse(user.getDashboardTiles().isEmpty());
            firstTiles.add(user.getDashboardTiles().get(0).getTitle());
        }
        assertEquals(Role.values().length - 1, firstTiles.size());
    }

    @Test
    public void pendingStaffNeedsARequestedRole() throws Exception {
        Map<String, Object> m = profile("pending");
        assertReason(m, ProfileException.Reason.INVALID_FIELDS);
        m.put("requestedRole", "coordinator"); // cannot be requested
        assertReason(m, ProfileException.Reason.INVALID_FIELDS);
        m.put("requestedRole", "supervisor");
        m.put("department", "Computer Science");
        User u = UserFactory.fromMap("u9", m);
        assertTrue(u instanceof PendingStaff);
        assertEquals(Role.PENDING, u.getRole());
        assertEquals(Role.SUPERVISOR, ((PendingStaff) u).getRequestedRole());
        assertTrue(u.getFocusLine().contains("supervisor"));
    }

    @Test
    public void missingProfile_isRejected() {
        assertReason(null, ProfileException.Reason.MISSING);
    }

    @Test
    public void unknownRole_isRejected_notGuessed() {
        assertReason(profile("admin"), ProfileException.Reason.UNKNOWN_ROLE);
        Map<String, Object> noRole = profile("student");
        noRole.remove("role");
        assertReason(noRole, ProfileException.Reason.UNKNOWN_ROLE);
    }

    @Test
    public void inactiveAccount_isRejected() {
        Map<String, Object> m = profile("committee");
        m.put("active", false);
        assertReason(m, ProfileException.Reason.INACTIVE);
    }

    @Test
    public void blankName_isRejected() {
        Map<String, Object> m = profile("student");
        m.put("name", "  ");
        assertReason(m, ProfileException.Reason.INVALID_FIELDS);
    }

    @Test
    public void supervisorCap_defaultsToThree() throws Exception {
        Supervisor s = (Supervisor) UserFactory.fromMap("u1", profile("supervisor"));
        assertEquals(3, s.getMaxGroups());
        Map<String, Object> m = profile("supervisor");
        m.put("maxGroups", 5L);
        assertEquals(5, ((Supervisor) UserFactory.fromMap("u1", m)).getMaxGroups());
    }

    @Test
    public void studentSkills_cannotBeChangedFromOutside() throws Exception {
        Map<String, Object> m = profile("student");
        m.put("skills", Arrays.asList("Java", "Android"));
        Student s = (Student) UserFactory.fromMap("u1", m);
        List<String> skills = s.getSkills();
        try {
            skills.add("Hacking");
            fail("Skills list must be read-only");
        } catch (UnsupportedOperationException expected) {
            assertEquals(2, s.getSkills().size());
        }
    }

    @Test
    public void initialsAndFirstName() throws Exception {
        User u = UserFactory.fromMap("u1", profile("student"));
        assertEquals("AK", u.getInitials());
        assertEquals("Ayesha", u.getFirstName());
        Map<String, Object> sup = profile("supervisor");
        sup.put("name", "Ms. Hina Raza");
        assertEquals("Hina", UserFactory.fromMap("u2", sup).getFirstName());
        sup.put("name", "Dr Usman Tariq");
        assertEquals("Usman", UserFactory.fromMap("u3", sup).getFirstName());
        assertEquals("HR", UserFactory.fromMap("u2", profileNamed("Ms. Hina Raza")).getInitials());
    }

    private static Map<String, Object> profileNamed(String name) {
        Map<String, Object> m = profile("student");
        m.put("name", name);
        return m;
    }

    @Test
    public void roleLookup_handlesUnknownValues() {
        assertEquals(Role.COORDINATOR, Role.fromStoredValue("coordinator"));
        assertNull(Role.fromStoredValue("Coordinator "));
        assertNull(Role.fromStoredValue(null));
    }

    private static void assertReason(Map<String, Object> data, ProfileException.Reason expected) {
        try {
            UserFactory.fromMap("u1", data);
            fail("Expected ProfileException " + expected);
        } catch (ProfileException e) {
            assertEquals(expected, e.getReason());
        }
    }
}
