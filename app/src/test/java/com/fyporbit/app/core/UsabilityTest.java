package com.fyporbit.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fyporbit.app.core.analytics.DashboardSignals;
import com.fyporbit.app.core.analytics.ReviewInbox;
import com.fyporbit.app.core.grading.CsvExport;
import com.fyporbit.app.core.validation.InputValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.ChatMessage;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Module;
import com.fyporbit.app.data.model.PublishedResult;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** University email rule, dashboard counts and locks, supervisor inbox, CSV export. Fictional data. */
public class UsabilityTest {

    private static final long DAY = 86_400_000L;
    private static final long NOW = 1_800_000_000_000L;

    private static Task task(String id, String who, TaskStatus s, long due, long updated) {
        return new Task(id, "Task " + id, "", who, who, due, s, null, null, null, null, null, updated);
    }

    @Test
    public void onlyUniversityEmailsCanSignUp() {
        assertTrue(InputValidator.isUniversityEmail("asif@example.edu", "example.edu"));
        assertTrue(InputValidator.isUniversityEmail("asif@cs.example.edu", "example.edu"));
        assertFalse(InputValidator.isUniversityEmail("asif.nawaz@gmail.com", "example.edu"));
        assertFalse(InputValidator.isUniversityEmail("asif@notexample.edu", "example.edu"));
        assertTrue(InputValidator.isUniversityEmail("a@uet.edu.pk", "example.edu, uet.edu.pk"));
        ValidationResult r = InputValidator.validateSignUp("Asif Nawaz", "asif.nawaz@gmail.com", "Orbit#2026",
                "Orbit#2026", "example.edu");
        assertEquals("Use your university email (@example.edu)", r.errorFor(ValidationResult.EMAIL));
        assertTrue(InputValidator.validateSignUp("Asif Nawaz", "asif@example.edu", "Orbit#2026", "Orbit#2026",
                "example.edu").isValid());
    }

    @Test
    public void studentWithoutGroupSeesLocksNotDeadEnds() {
        Map<Module, DashboardSignals.Signal> s = DashboardSignals.forStudent(false, "asif", null, null, 0, NOW);
        assertTrue(s.get(Module.WORKSPACE).locked);
        assertTrue(s.get(Module.HELP_DESK).locked);
        assertEquals(DashboardSignals.NEEDS_GROUP, s.get(Module.CHAT).text);
        assertNull("Group & Proposal is the way out, never locked", s.get(Module.GROUP_AND_PROPOSAL));
    }

    @Test
    public void tilesCountLateWorkTodosAndUnread() {
        List<Task> tasks = Arrays.asList(task("a", "asif", TaskStatus.OPEN, NOW - DAY, NOW),
                task("b", "asif", TaskStatus.IN_PROGRESS, NOW + DAY, NOW),
                task("c", "sara", TaskStatus.OPEN, NOW - DAY, NOW));
        Map<Module, DashboardSignals.Signal> s = DashboardSignals.forStudent(true, "asif", tasks, null, 3, NOW);
        assertEquals("1 late", s.get(Module.WORKSPACE).text);
        assertTrue(s.get(Module.WORKSPACE).alert);
        assertEquals("3 new", s.get(Module.CHAT).text);
        List<ChatMessage> msgs = Arrays.asList(new ChatMessage("1", "sara", "Sara", "hi", 1, NOW),
                new ChatMessage("2", "asif", "Asif", "hey", 2, NOW), new ChatMessage("3", "sara", "Sara", "old", 3, NOW - 2 * DAY));
        assertEquals(1, DashboardSignals.unread(msgs, "asif", NOW - DAY));
    }

    @Test
    public void staffFocusPicksTheMostUrgentCount() {
        Map<Module, DashboardSignals.Signal> s = DashboardSignals.forStaff(2, 1, 3, 0, 0, 0);
        assertEquals("3 waiting", s.get(Module.STAFF_REQUESTS).text);
        assertEquals("Staff requests: 3", DashboardSignals.staffFocus(s, "calm"));
        assertEquals("calm", DashboardSignals.staffFocus(DashboardSignals.forStaff(0, 0, 0, 0, 0, 0), "calm"));
        assertEquals("Work to review: 4", DashboardSignals.staffFocus(DashboardSignals.forStaff(0, 0, 0, 0, 4, 1), "calm"));
    }

    @Test
    public void supervisorInboxSpansGroupsOldestFirst() {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("a", "A");
        Group g1 = new Group("g1", "Orbit Coders", "a", new ArrayList<>(names.keySet()), names, "ABC234", "sup", "Sup", "assigned", 4);
        Group g2 = new Group("g2", "Signal Seekers", "a", new ArrayList<>(names.keySet()), names, "XYZ789", "sup", "Sup", "assigned", 4);
        Map<String, List<Task>> byGroup = new HashMap<>();
        byGroup.put("g1", Arrays.asList(task("t1", "a", TaskStatus.SUBMITTED, NOW + DAY, NOW - DAY),
                task("t2", "a", TaskStatus.OPEN, NOW - 3 * DAY, NOW)));
        byGroup.put("g2", Collections.singletonList(task("t3", "a", TaskStatus.SUBMITTED, NOW + DAY, NOW - 4 * DAY)));
        List<ReviewInbox.Entry> review = ReviewInbox.build(Arrays.asList(g1, g2), byGroup, ReviewInbox.Mode.TO_REVIEW, NOW);
        assertEquals(2, review.size());
        assertEquals("t3", review.get(0).task.getId());     // waiting 4 days comes first
        assertEquals(4, review.get(0).days);
        List<ReviewInbox.Entry> late = ReviewInbox.build(Arrays.asList(g1, g2), byGroup, ReviewInbox.Mode.LATE, NOW);
        assertEquals(1, late.size());
        assertEquals(3, late.get(0).days);
    }

    @Test
    public void csvQuotesAndNeutralisesFormulas() {
        PublishedResult r = new PublishedResult("g1", "Orbit, Coders", "=HYPERLINK(\"x\")", 76, 90, 84.4, "A-",
                new HashMap<>(), new HashMap<>(), "Dr. Nadia", NOW);
        String csv = CsvExport.results(Collections.singletonList(r));
        assertEquals("Group,Project,Points,Max,Percent,Grade\n"
                + "\"Orbit, Coders\",\"'=HYPERLINK(\"\"x\"\")\",76,90,84.4,\"A-\"\n", csv);
    }
}
