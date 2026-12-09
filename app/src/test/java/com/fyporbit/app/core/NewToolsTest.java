package com.fyporbit.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fyporbit.app.core.plan.AutoPlanner;
import com.fyporbit.app.core.support.SupportPolicy;
import com.fyporbit.app.core.support.SupportPolicy.Action;
import com.fyporbit.app.core.viva.AnswerCoach;
import com.fyporbit.app.core.viva.VivaProject;
import com.fyporbit.app.core.viva.VivaQuestion;
import com.fyporbit.app.core.viva.VivaQuestionBank;
import com.fyporbit.app.core.viva.VivaSession;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.SupportItem;
import com.fyporbit.app.data.model.SupportItem.Kind;
import com.fyporbit.app.data.model.SupportItem.Status;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Mock Viva Trainer, Help Desk (stuck / extension / to-do) and Auto Planner. Fictional data. */
public class NewToolsTest {

    private static final long DAY = 86_400_000L;
    private static final long NOW = 1_800_000_000_000L;

    private static VivaProject navigator() {
        return new VivaProject("Smart Campus Navigator", "Mobile",
                "New students get lost on campus. Indoor navigation with QR checkpoints guides students to "
                        + "classrooms and labs. Navigation works offline.",
                "Indoor navigation for every block. QR checkpoints at each corridor.",
                Arrays.asList("Firebase", "Java"), Arrays.asList("Map screen", "QR scanner"), null);
    }

    private static VivaQuestion byId(List<VivaQuestion> qs, String id) {
        for (VivaQuestion q : qs) if (q.id.equals(id)) return q;
        throw new AssertionError("no question " + id);
    }

    // ---------------- Viva trainer ----------------

    @Test
    public void questionsComeFromTheStudentsOwnProposal() {
        List<VivaQuestion> qs = VivaQuestionBank.build(navigator());
        assertEquals("Introduce \"Smart Campus Navigator\" in one minute.", qs.get(0).text);
        assertEquals("Why did you choose Firebase instead of MySQL or your own server?", byId(qs, "tech_0").text);
        assertEquals("Why did you choose Java instead of Kotlin or Flutter?", byId(qs, "tech_1").text);
        // the problem question expects the proposal's own words
        List<String> labels = new ArrayList<>();
        for (com.fyporbit.app.core.viva.KeyPoint k : byId(qs, "problem").keyPoints) labels.add(k.label);
        assertTrue(labels.toString(), labels.contains("navigation"));
    }

    @Test
    public void strongConfidentAnswerScoresHigherThanAHesitantOne() {
        VivaQuestion q = byId(VivaQuestionBank.build(navigator()), "tech_0");
        AnswerCoach.Feedback strong = AnswerCoach.evaluate(q, "We chose Firebase because it gives realtime sync "
                + "and offline cache out of the box. Compared to MySQL we did not need to run our own server, and "
                + "security rules check every read and write, so it was faster to build and safer.", 0);
        AnswerCoach.Feedback weak = AnswerCoach.evaluate(q, "umm I think maybe firebase was easy, pata nahi", 0);
        assertTrue(strong.score >= 80);
        assertTrue(strong.missed.isEmpty());
        assertTrue(weak.score < 50);
        assertTrue(weak.tips.toString(), weak.tips.toString().contains("\"i think\""));
        assertTrue(weak.confidence < strong.confidence);
        assertNotNull("a panel follows up on what was skipped", weak.followUp);
        assertEquals(VivaQuestion.Category.FOLLOW_UP, weak.followUp.category);
    }

    @Test
    public void romanUrduAnswerStillCounts() {
        VivaQuestion q = byId(VivaQuestionBank.build(navigator()), "testing");
        AnswerCoach.Feedback f = AnswerCoach.evaluate(q, "Hum ne app ko phone par test kiya, ek crash aaya jab QR "
                + "khali tha, phir maine null check laga kar fix kar diya kyunke scanner empty text deta tha.", 0);
        assertTrue(f.missed.isEmpty());
        assertTrue(f.score >= 70);
    }

    @Test
    public void spokenPaceAndEmptyAnswer() {
        VivaQuestion q = VivaQuestionBank.build(navigator()).get(0);
        String sixty = String.join(" ", Collections.nCopies(60, "navigation"));
        assertEquals(240, AnswerCoach.evaluate(q, sixty, 15).wordsPerMinute);
        assertTrue(AnswerCoach.evaluate(q, sixty, 15).tips.toString().contains("Too fast"));
        assertEquals(0, AnswerCoach.evaluate(q, "  ", 0).score);
    }

    @Test
    public void retryKeepsTheBestScoreAndReportsImprovement() {
        List<VivaQuestion> all = VivaQuestionBank.build(navigator());
        VivaSession s = new VivaSession(VivaQuestionBank.session(all, 5, 0));
        assertEquals(5, s.size());
        assertEquals("intro", s.current().id);
        VivaQuestion q = s.current();
        assertNull(s.record(q, AnswerCoach.evaluate(q, "umm maybe", 0)));
        Integer gain = s.record(q, AnswerCoach.evaluate(q, "Smart Campus Navigator is a mobile app because new "
                + "students get lost; indoor navigation with QR checkpoints guides them to classrooms and labs.", 0));
        assertNotNull(gain);
        assertTrue(gain > 30);
        assertEquals(1, s.answered());
        // different sessions rotate the questions after the intro
        assertFalse(VivaQuestionBank.session(all, 5, 0).get(1).id.equals(VivaQuestionBank.session(all, 5, 1).get(1).id));
    }

    @Test
    public void genericProjectStillGetsQuestions() {
        List<VivaQuestion> qs = VivaQuestionBank.build(new VivaProject(null, null, null, null, null, null, null));
        assertTrue(qs.size() >= 7);
        assertTrue(new VivaProject(null, null, null, null, null, null, null).isGeneric());
    }

    // ---------------- Help desk ----------------

    private static SupportItem item(Kind kind, Status status, String by) {
        return new SupportItem("s1", kind, status, "Login screen crashes", by, "Sana", NOW - 4 * DAY, NOW, null,
                null, null, kind == Kind.EXTENSION ? "t1" : null, null, NOW, NOW + 5 * DAY);
    }

    @Test
    public void onlyTheRightPersonGetsEachButton() {
        SupportItem stuck = item(Kind.STUCK, Status.OPEN, "sana");
        assertEquals(Collections.singletonList(Action.HELP_RESOLVE), SupportPolicy.actionsFor(stuck, "amna", false, true));
        assertEquals(Collections.singletonList(Action.SELF_SOLVED), SupportPolicy.actionsFor(stuck, "sana", true, false));
        assertTrue("another member cannot close Sana's problem",
                SupportPolicy.actionsFor(stuck, "hamza", true, false).isEmpty());

        SupportItem ext = item(Kind.EXTENSION, Status.OPEN, "sana");
        assertTrue("a student cannot approve their own extension", SupportPolicy.actionsFor(ext, "sana", true, false).isEmpty());
        assertEquals(Arrays.asList(Action.APPROVE, Action.REJECT), SupportPolicy.actionsFor(ext, "amna", false, true));

        SupportItem todo = item(Kind.TODO, Status.OPEN, "amna");
        assertEquals(Collections.singletonList(Action.MARK_FIXED), SupportPolicy.actionsFor(todo, "hamza", true, false));
        assertTrue("supervisor waits for the fix", SupportPolicy.actionsFor(todo, "amna", false, true).isEmpty());
        SupportItem fixed = item(Kind.TODO, Status.FIXED, "amna");
        assertEquals(Arrays.asList(Action.VERIFY, Action.REOPEN), SupportPolicy.actionsFor(fixed, "amna", false, true));
        assertTrue(SupportPolicy.actionsFor(item(Kind.TODO, Status.RESOLVED, "amna"), "amna", false, true).isEmpty());
    }

    @Test
    public void extensionLimitsAndCounters() {
        assertEquals("Pick a date after the current deadline", SupportPolicy.checkExtension(NOW + DAY, NOW + DAY, NOW));
        assertEquals("At most 14 extra days", SupportPolicy.checkExtension(NOW, NOW + 15 * DAY, NOW));
        assertNull(SupportPolicy.checkExtension(NOW, NOW + 3 * DAY, NOW));
        assertEquals("Write at least 5 characters", SupportPolicy.checkText("hi"));
        assertEquals(5, item(Kind.EXTENSION, Status.OPEN, "sana").extraDays());

        List<SupportItem> all = Arrays.asList(item(Kind.STUCK, Status.OPEN, "sana"),
                item(Kind.EXTENSION, Status.OPEN, "sana"), item(Kind.TODO, Status.FIXED, "amna"),
                item(Kind.TODO, Status.OPEN, "amna"), item(Kind.STUCK, Status.RESOLVED, "sana"));
        assertEquals(3, SupportPolicy.waitingOnSupervisor(all));
        assertEquals(1, SupportPolicy.urgentStuck(all, NOW));
        assertEquals(1, SupportPolicy.openTodos(all));

        Task t1 = task("t1", TaskStatus.IN_PROGRESS, NOW + DAY, NOW);
        assertFalse("one open request per task", SupportPolicy.canRequestExtension(t1, all));
        assertTrue(SupportPolicy.canRequestExtension(task("t2", TaskStatus.OPEN, NOW + DAY, NOW), all));
        assertFalse(SupportPolicy.canRequestExtension(task("t3", TaskStatus.APPROVED, NOW + DAY, NOW), all));
    }

    // ---------------- Leader-only proposal ----------------

    @Test
    public void onlyTheLeaderMaySubmitTheProposal() {
        java.util.Map<String, String> names = new java.util.LinkedHashMap<>();
        names.put("sana", "Sana Iqbal");
        names.put("hamza", "Hamza Raza");
        com.fyporbit.app.data.model.Group g = new com.fyporbit.app.data.model.Group("g1", "Orbit Coders", "sana",
                new ArrayList<>(names.keySet()), names, "ABC234", null, null, "forming", 4);
        assertTrue(g.canSubmitProposal("sana"));
        assertFalse("a member who is not the leader", g.canSubmitProposal("hamza"));
        assertFalse("an outsider", g.canSubmitProposal("bilal"));
        assertEquals("Sana Iqbal", g.getLeaderName());
    }

    @Test
    public void todaysFocusFollowsTheRealStage() {
        java.util.Map<String, String> names = new java.util.LinkedHashMap<>();
        names.put("sana", "Sana Iqbal");
        names.put("hamza", "Hamza Raza");
        com.fyporbit.app.data.model.Group g = new com.fyporbit.app.data.model.Group("g1", "Orbit Coders", "sana",
                new ArrayList<>(names.keySet()), names, "ABC234", null, null, "forming", 4);
        assertEquals("Start a group, or join one with a code",
                com.fyporbit.app.data.model.JourneyStage.focus(null, null, "sana"));
        assertEquals("Write and submit your proposal", com.fyporbit.app.data.model.JourneyStage.focus(g, null, "sana"));
        assertEquals("Sana Iqbal submits the proposal", com.fyporbit.app.data.model.JourneyStage.focus(g, null, "hamza"));
        com.fyporbit.app.data.model.Group assigned = new com.fyporbit.app.data.model.Group("g1", "Orbit Coders", "sana",
                new ArrayList<>(names.keySet()), names, "ABC234", "amna", "Dr. Amna Siddiqui", "assigned", 4);
        assertEquals("Keep tasks moving with Dr. Amna Siddiqui",
                com.fyporbit.app.data.model.JourneyStage.focus(assigned, null, "hamza"));
    }

    // ---------------- Auto planner ----------------

    private static Task task(String id, TaskStatus s, long due, long updated) {
        return new Task(id, "Task " + id, "", "u", "Sana", due, s, null, null, null, null, null, updated);
    }

    @Test
    public void planSplitsTheTimeIntoSixPhasesEndingAtTheDefense() {
        long defense = NOW + 100 * DAY;
        AutoPlanner.Plan p = AutoPlanner.plan(NOW, defense, Collections.emptyList(),
                Collections.singletonList(new Milestone("m", "Design & SDS", NOW, false, 0)), NOW);
        assertEquals(6, p.phases.size());
        assertEquals(NOW, p.phases.get(0).startMillis);
        assertEquals(defense, p.phases.get(5).endMillis);
        assertEquals(15, p.phases.get(0).days());            // 15% of 97 days
        assertEquals("Core build", p.phases.get(2).title);
        assertEquals(34, p.phases.get(2).days());            // 35% of 97 days
        assertEquals(AutoPlanner.PhaseState.NOW, p.phases.get(0).state);
        assertTrue(p.phases.get(1).alreadyMilestone);
        assertEquals(100, p.daysLeft);
        assertEquals(AutoPlanner.Verdict.NO_TASKS, p.forecast.verdict);
    }

    @Test
    public void forecastSaysHowLateTheGroupWillBeAtItsPace() {
        List<Task> tasks = new ArrayList<>();
        tasks.add(task("a", TaskStatus.APPROVED, NOW - 5 * DAY, NOW - 3 * DAY));   // 1 approved in 14 days
        for (int i = 0; i < 6; i++) tasks.add(task("o" + i, TaskStatus.OPEN, NOW + DAY, NOW));
        AutoPlanner.Forecast f = AutoPlanner.plan(NOW, NOW + 31 * DAY, tasks, Collections.emptyList(), NOW).forecast;
        // pace 0.5/week, 6 left → 12 weeks; work deadline is 28 days away → ~8 weeks late
        assertEquals(AutoPlanner.Verdict.LATE, f.verdict);
        assertEquals(6, f.remainingTasks);
        assertEquals(0.5, f.tasksPerWeek, 0.001);
        assertEquals(1.5, f.neededPerWeek, 0.001);
        assertEquals(56, f.daysLate);
        assertEquals("About 8 weeks late at this pace", f.headline());

        List<Task> fast = new ArrayList<>();
        for (int i = 0; i < 8; i++) fast.add(task("d" + i, TaskStatus.APPROVED, NOW, NOW - DAY));
        fast.add(task("x", TaskStatus.OPEN, NOW + DAY, NOW));
        assertEquals(AutoPlanner.Verdict.ON_TRACK, AutoPlanner.plan(NOW, NOW + 60 * DAY, fast,
                Collections.emptyList(), NOW).forecast.verdict);

        List<Task> idle = Collections.singletonList(task("z", TaskStatus.OPEN, NOW + DAY, NOW));
        assertEquals(AutoPlanner.Verdict.NO_PACE, AutoPlanner.plan(NOW, NOW + 60 * DAY, idle,
                Collections.emptyList(), NOW).forecast.verdict);
        assertEquals(AutoPlanner.Verdict.PAST, AutoPlanner.plan(NOW, NOW - DAY, idle,
                Collections.emptyList(), NOW).forecast.verdict);
    }
}
