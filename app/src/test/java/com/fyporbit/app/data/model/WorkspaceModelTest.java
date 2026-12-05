package com.fyporbit.app.data.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fyporbit.app.core.validation.TaskValidator;
import com.fyporbit.app.core.validation.ValidationResult;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class WorkspaceModelTest {

    private static final long NOW = 1_780_000_000_000L; // fixed "now" for repeatable tests
    private static final long DAY = 86_400_000L;

    private static Task task(String id, TaskStatus status, long dueAt) {
        return new Task(id, "Task " + id, "", "alice", "Ayesha Khan", dueAt, status,
                null, null, null, null, null, 0L);
    }

    // ---------- acceptance: 2 approved of 5 = 40% ----------
    @Test
    public void twoApprovedOfFiveIsFortyPercent() {
        List<Task> tasks = Arrays.asList(
                task("1", TaskStatus.APPROVED, NOW + DAY),
                task("2", TaskStatus.APPROVED, NOW + DAY),
                task("3", TaskStatus.SUBMITTED, NOW + DAY),
                task("4", TaskStatus.IN_PROGRESS, NOW + DAY),
                task("5", TaskStatus.OPEN, NOW + DAY));
        ProgressStats s = ProgressStats.of(tasks, Collections.emptyList(), NOW);
        assertEquals(5, s.getTotalTasks());
        assertEquals(2, s.getApprovedTasks());
        assertEquals(40, s.approvedPercent());
        assertEquals("40% approved tasks", s.approvedLabel());
    }

    @Test
    public void zeroTasksSaysNoTasksYet() {
        ProgressStats s = ProgressStats.of(new ArrayList<>(), new ArrayList<>(), NOW);
        assertFalse(s.hasTasks());
        assertEquals(0, s.approvedPercent());
        assertEquals("No tasks yet", s.approvedLabel());
        assertEquals("No milestones yet", s.milestoneLabel());
    }

    @Test
    public void percentagesRoundHalfUp() {
        List<Task> one = Arrays.asList(task("1", TaskStatus.APPROVED, 0), task("2", TaskStatus.OPEN, 0),
                task("3", TaskStatus.OPEN, 0));
        assertEquals(33, ProgressStats.of(one, Collections.emptyList(), NOW).approvedPercent());
        List<Task> two = Arrays.asList(task("1", TaskStatus.APPROVED, 0), task("2", TaskStatus.APPROVED, 0),
                task("3", TaskStatus.OPEN, 0));
        assertEquals(67, ProgressStats.of(two, Collections.emptyList(), NOW).approvedPercent());
    }

    // ---------- late work ----------
    @Test
    public void lateMeansPastDeadlineAndNotApproved() {
        assertTrue(task("1", TaskStatus.IN_PROGRESS, NOW - 1).isLate(NOW));
        assertTrue(task("2", TaskStatus.SUBMITTED, NOW - DAY).isLate(NOW));
        assertFalse(task("3", TaskStatus.APPROVED, NOW - DAY).isLate(NOW));
        assertFalse(task("4", TaskStatus.OPEN, NOW + DAY).isLate(NOW));
        assertFalse(task("5", TaskStatus.OPEN, 0).isLate(NOW)); // no deadline
        ProgressStats s = ProgressStats.of(Arrays.asList(task("1", TaskStatus.OPEN, NOW - DAY),
                task("2", TaskStatus.APPROVED, NOW - DAY)), Collections.emptyList(), NOW);
        assertEquals(1, s.getLateTasks());
    }

    @Test
    public void milestoneProgressIsSeparateFromTasks() {
        List<Milestone> ms = Arrays.asList(new Milestone("a", "Requirements", NOW - DAY, true, NOW - 2 * DAY),
                new Milestone("b", "Design", NOW - DAY, false, 0), new Milestone("c", "Build", NOW + DAY, false, 0));
        ProgressStats s = ProgressStats.of(Collections.emptyList(), ms, NOW);
        assertEquals("1 of 3 milestones done", s.milestoneLabel());
        assertEquals(1, s.getLateMilestones());
        assertEquals("No tasks yet", s.approvedLabel());
    }

    // ---------- task state machine ----------
    @Test
    public void studentsMoveWorkForwardButNeverApprove() {
        assertTrue(TaskStatus.OPEN.studentCanMoveTo(TaskStatus.IN_PROGRESS));
        assertTrue(TaskStatus.IN_PROGRESS.studentCanMoveTo(TaskStatus.SUBMITTED));
        assertTrue(TaskStatus.NEEDS_CHANGES.studentCanMoveTo(TaskStatus.SUBMITTED));
        for (TaskStatus from : TaskStatus.values()) {
            assertFalse(from + " -> APPROVED", from.studentCanMoveTo(TaskStatus.APPROVED));
            assertFalse(from + " -> NEEDS_CHANGES", from.studentCanMoveTo(TaskStatus.NEEDS_CHANGES));
        }
        assertFalse(TaskStatus.SUBMITTED.studentCanMoveTo(TaskStatus.IN_PROGRESS));
        assertFalse(TaskStatus.APPROVED.studentCanMoveTo(TaskStatus.IN_PROGRESS));
    }

    @Test
    public void supervisorReviewsOnlySubmitted() {
        for (TaskStatus s : TaskStatus.values()) assertEquals(s == TaskStatus.SUBMITTED, s.supervisorCanReview());
        assertEquals(TaskStatus.OPEN, TaskStatus.fromStoredValue("weird"));
    }

    // ---------- validation ----------
    @Test
    public void newTaskValidation() {
        ValidationResult r = TaskValidator.validateNewTask("", null, 0, NOW);
        assertEquals("Task title is required", r.errorFor(TaskValidator.TITLE));
        assertEquals("Choose who will do this task", r.errorFor(TaskValidator.ASSIGNEE));
        assertEquals("Pick a deadline", r.errorFor(TaskValidator.DUE));
        assertEquals("Deadline cannot be in the past",
                TaskValidator.validateNewTask("Design DB", "alice", NOW - 1, NOW).errorFor(TaskValidator.DUE));
        assertTrue(TaskValidator.validateNewTask("Design DB", "alice", NOW + DAY, NOW).isValid());
    }

    @Test
    public void submissionNeedsNoteOrFile() {
        assertFalse(TaskValidator.validateSubmission("  ", false).isValid());
        assertTrue(TaskValidator.validateSubmission("", true).isValid());
        assertTrue(TaskValidator.validateSubmission("ER diagram done", false).isValid());
    }

    @Test
    public void evidenceTypesAndSize() {
        assertNull(TaskValidator.checkEvidence("image/png", 2048));
        assertNull(TaskValidator.checkEvidence("application/pdf", 2048));
        assertEquals("Attach a PDF, PNG or JPG file", TaskValidator.checkEvidence("application/zip", 2048));
        assertEquals("Evidence must be 10 MB or smaller",
                TaskValidator.checkEvidence("image/jpeg", TaskValidator.EVIDENCE_MAX_BYTES + 1));
        assertEquals("jpg", TaskValidator.extensionFor("image/jpeg"));
    }

    // ---------- weekly remark labels (ISO weeks) ----------
    @Test
    public void isoWeekLabels() {
        assertEquals("2026-W49", WeeklyRemark.weekLabel(1_796_428_800_000L));  // Sat 5 Dec 2026 00:00 UTC
        assertEquals("2020-W53", WeeklyRemark.weekLabel(1_609_459_200_000L));  // Fri 1 Jan 2021 belongs to 2020-W53
    }
}
