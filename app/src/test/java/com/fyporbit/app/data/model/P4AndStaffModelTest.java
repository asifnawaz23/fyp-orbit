package com.fyporbit.app.data.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fyporbit.app.core.validation.InputValidator;
import com.fyporbit.app.core.validation.MeetingValidator;
import com.fyporbit.app.core.validation.ValidationResult;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class P4AndStaffModelTest {

    private static final long NOW = 1_780_000_000_000L;

    // ---------- staff registration ----------
    @Test
    public void staffRequestNeedsRequestableRoleAndDepartment() {
        ValidationResult r = InputValidator.validateStaffRequest("Dr. New Teacher", "t@example.edu",
                "Orbit#2026", "Orbit#2026", null, "", "EMP 1");
        assertEquals("Choose Faculty, Supervisor or Committee", r.errorFor(InputValidator.STAFF_ROLE));
        assertEquals("Department is required (2 to 60 characters)", r.errorFor(InputValidator.DEPARTMENT));
        assertEquals("Use letters, digits, - or /", r.errorFor(InputValidator.STAFF_ID));
        ValidationResult coordinator = InputValidator.validateStaffRequest("Dr. New Teacher", "t@example.edu",
                "Orbit#2026", "Orbit#2026", Role.COORDINATOR, "CS", "");
        assertFalse("coordinator cannot be requested", coordinator.isValid());
        assertTrue(InputValidator.validateStaffRequest("Dr. New Teacher", "t@example.edu", "Orbit#2026",
                "Orbit#2026", Role.SUPERVISOR, "Computer Science", "EMP-204").isValid());
    }

    @Test
    public void rejectedStaffRequestCannotSignIn() {
        Map<String, Object> m = new HashMap<>();
        m.put("role", "pending");
        m.put("status", "rejected");
        m.put("requestedRole", "supervisor");
        m.put("name", "Dr. X");
        m.put("email", "x@example.edu");
        m.put("active", false);
        try {
            UserFactory.fromMap("u1", m);
            throw new AssertionError("expected ProfileException");
        } catch (ProfileException e) {
            assertTrue(e.getMessage().contains("not approved"));
        }
    }

    // ---------- journey stage on the dashboard orbit ----------
    @Test
    public void journeyStageFollowsGroupProposalAndSupervisor() {
        Group noSup = new Group("g", "T", "a", Collections.singletonList("a"), new HashMap<>(), "ABC234",
                null, null, "forming", 4);
        Group withSup = new Group("g", "T", "a", Collections.singletonList("a"), new HashMap<>(), "ABC234",
                "sup", "Dr", "assigned", 4);
        Proposal submitted = new Proposal("g", "T", "t", "d", ProposalStatus.SUBMITTED, 1, null, null, null, 0);
        Proposal approved = new Proposal("g", "T", "t", "d", ProposalStatus.APPROVED, 2, null, null, null, 0);
        assertEquals(JourneyStage.GROUP, JourneyStage.of(null, null));
        assertEquals(JourneyStage.PROPOSAL, JourneyStage.of(noSup, null));
        assertEquals(JourneyStage.REVIEW, JourneyStage.of(noSup, submitted));
        assertEquals(JourneyStage.SUPERVISOR, JourneyStage.of(noSup, approved));
        assertEquals(JourneyStage.TASKS, JourneyStage.of(withSup, approved));
    }

    // ---------- meetings & announcements ----------
    @Test
    public void meetingValidation() {
        ValidationResult r = MeetingValidator.validateMeeting("Hi", 0, 5, NOW);
        assertEquals("Title must be 3 to 80 characters", r.errorFor(MeetingValidator.TITLE));
        assertEquals("Pick a date and time", r.errorFor(MeetingValidator.WHEN));
        assertEquals("Duration must be 15 to 180 minutes", r.errorFor(MeetingValidator.DURATION));
        assertEquals("The meeting time is in the past",
                MeetingValidator.validateMeeting("Weekly sync", NOW - 3_600_000L, 30, NOW).errorFor(MeetingValidator.WHEN));
        assertTrue(MeetingValidator.validateMeeting("Weekly sync", NOW + 3_600_000L, 30, NOW).isValid());
    }

    @Test
    public void meetingModelCallLinkAndUpcoming() {
        Meeting m = new Meeting("m1", "g1", "Weekly sync", "", NOW + 60_000L, 30, "sup", "Dr. U", "abcdefgh12345678",
                Meeting.Status.SCHEDULED, "", null, 0);
        assertEquals("https://meet.jit.si/FypOrbit-abcdefgh12345678", m.callUrl());
        assertTrue(m.isUpcoming(NOW));
        assertFalse(m.isUpcoming(NOW + 60_000L + 30 * 60_000L));
        assertEquals(Meeting.Status.LIVE, Meeting.Status.from("live"));
        assertEquals(Meeting.Status.SCHEDULED, Meeting.Status.from("weird"));
    }

    @Test
    public void announcementAudiencePerRole() {
        assertEquals(Announcement.Audience.STUDENTS, Announcement.Audience.of(Role.STUDENT));
        assertEquals(Announcement.Audience.STAFF, Announcement.Audience.of(Role.SUPERVISOR));
        assertEquals(Announcement.Audience.STAFF, Announcement.Audience.of(Role.FACULTY));
        assertNull("coordinator sees everything", Announcement.Audience.of(Role.COORDINATOR));
        assertFalse(MeetingValidator.validateAnnouncement("Hi", "").isValid());
        assertTrue(MeetingValidator.validateAnnouncement("Deadline", "Submit by Friday").isValid());
        assertEquals(Arrays.asList("all", "students", "staff"), Arrays.asList(
                Announcement.Audience.ALL.stored, Announcement.Audience.STUDENTS.stored, Announcement.Audience.STAFF.stored));
    }
}
