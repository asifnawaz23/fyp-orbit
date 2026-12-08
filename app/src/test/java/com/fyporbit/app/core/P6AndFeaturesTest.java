package com.fyporbit.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fyporbit.app.core.analytics.BadgeEngine;
import com.fyporbit.app.core.analytics.ContributionMeter;
import com.fyporbit.app.core.analytics.DeadlineRadar;
import com.fyporbit.app.core.analytics.ReadinessChecklist;
import com.fyporbit.app.core.analytics.RiskTriage;
import com.fyporbit.app.core.analytics.Workload;
import com.fyporbit.app.core.assistant.AssistantEngine;
import com.fyporbit.app.core.chat.ChatTimeline;
import com.fyporbit.app.data.model.ChatMessage;
import com.fyporbit.app.core.grading.Criterion;
import com.fyporbit.app.core.grading.GradeCalculator;
import com.fyporbit.app.core.schedule.DefenseScheduler;
import com.fyporbit.app.core.validation.DefenseValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Meeting;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Module;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.SupervisorLoad;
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
import java.util.TimeZone;

/** P6 (defense, grades, publish) and the problem-solving features, all with fictional data. */
public class P6AndFeaturesTest {

    private static final long HOUR = 3_600_000L;
    private static final long DAY = 24 * HOUR;
    /** A fixed, slot-aligned "now" (multiple of 30 minutes). */
    private static final long NOW = 1_780_002_000_000L - (1_780_002_000_000L % (30 * 60_000L));

    private static Defense defense(String gid, String group, long start, int minutes, String room, String... panel) {
        List<String> names = new ArrayList<>();
        for (String p : panel) names.add("Dr. " + p);
        return new Defense(gid, group, "Project " + group, "sup-" + gid, start, minutes, room, Arrays.asList(panel), names,
                DefenseScheduler.slotKeys(start, minutes, room, Arrays.asList(panel)));
    }

    private static Task task(String id, String assignee, TaskStatus s, long due, long updated) {
        return new Task(id, "Task " + id, "", assignee, assignee.toUpperCase(), due, s, null, null, null, null, null, updated);
    }

    // ---------------- defense scheduling ----------------
    @Test
    public void overlappingPanelBookingsSurfaceAConflict() {
        long ten = NOW + 2 * DAY;
        Defense booked = defense("g1", "Team A", ten, 60, "Lab 2", "usman", "hina");
        Defense clash = defense("g2", "Team B", ten + 30 * 60_000L, 60, "Room 5", "usman", "kamran");
        List<DefenseScheduler.Conflict> c = DefenseScheduler.conflicts(clash, Collections.singletonList(booked));
        assertEquals(1, c.size());
        assertEquals(DefenseScheduler.Conflict.Kind.PANEL, c.get(0).kind);
        assertTrue(c.get(0).describe().startsWith("Dr. usman is already on the panel of Team A"));

        Defense sameRoom = defense("g3", "Team C", ten, 30, "lab 2", "kamran", "sara");      // case/space-insensitive room
        assertEquals(DefenseScheduler.Conflict.Kind.ROOM, DefenseScheduler.conflicts(sameRoom, Collections.singletonList(booked)).get(0).kind);

        Defense afterwards = defense("g4", "Team D", ten + HOUR, 60, "Lab 2", "usman", "hina");  // touching, not overlapping
        assertTrue(DefenseScheduler.conflicts(afterwards, Collections.singletonList(booked)).isEmpty());
    }

    @Test
    public void slotKeysCoverEveryHalfHourForRoomAndEachPanelMember() {
        List<String> keys = DefenseScheduler.slotKeys(NOW, 60, "Lab 2", Arrays.asList("u1", "u2"));
        assertEquals(6, keys.size());                                     // 2 slots × (room + 2 staff)
        long idx = DefenseScheduler.slotIndex(NOW);
        assertTrue(keys.contains("room_lab2_" + idx));
        assertTrue(keys.contains("staff_u2_" + (idx + 1)));
        // a clash in time means a shared key: that is what the server refuses to write twice
        List<String> other = DefenseScheduler.slotKeys(NOW + 30 * 60_000L, 30, "Room 9", Collections.singletonList("u2"));
        assertTrue(keys.containsAll(Collections.singletonList(other.get(1))));
    }

    @Test
    public void defenseFormRules() {
        ValidationResult r = DefenseValidator.validate(NOW + DAY + 10 * 60_000L, 45, "", Collections.singletonList("u1"), null, NOW);
        assertEquals("Start on the hour or half hour", r.errorFor(DefenseValidator.WHEN));
        assertEquals("Choose 30, 60 or 90 minutes", r.errorFor(DefenseValidator.DURATION));
        assertEquals("Room is required (2 to 30 characters)", r.errorFor(DefenseValidator.ROOM));
        assertEquals("Choose 2 to 4 panel members", r.errorFor(DefenseValidator.PANEL));
        assertEquals("The group's own supervisor cannot sit on its panel", DefenseValidator.validate(NOW + DAY, 60,
                "Lab 2", Arrays.asList("sup", "u2"), "sup", NOW).errorFor(DefenseValidator.PANEL));
        assertEquals("The defense time is in the past",
                DefenseValidator.validate(NOW - DAY, 60, "Lab 2", Arrays.asList("a", "b"), null, NOW).errorFor(DefenseValidator.WHEN));
        assertTrue(DefenseValidator.validate(NOW + DAY, 60, "Lab 2", Arrays.asList("a", "b"), "sup", NOW).isValid());
    }

    // ---------------- grades ----------------
    @Test
    public void equalPointScoresExportAsSeventeenOutOfTwenty() {
        GradeCalculator.Score total = GradeCalculator.sum(Arrays.asList(new GradeCalculator.Score(8, 10), new GradeCalculator.Score(9, 10)));
        assertEquals("17/20", total.format());
        assertEquals(85.0, total.percent(), 1e-9);
        assertEquals("17.5/20", new GradeCalculator.Score(17.5, 20).format());
    }

    @Test
    public void panelAveragesMilestonesTotalAndLetter() {
        Map<String, Map<String, Integer>> panel = new HashMap<>();
        Map<String, Integer> a = new HashMap<>();
        Map<String, Integer> b = new HashMap<>();
        for (Criterion c : Criterion.values()) {
            a.put(c.key, 8);
            b.put(c.key, 9);
        }
        panel.put("p1", a);
        panel.put("p2", b);
        List<GradeCalculator.MilestoneMark> ms = Arrays.asList(new GradeCalculator.MilestoneMark("SRS", 9),
                new GradeCalculator.MilestoneMark("Design", 8));
        GradeCalculator.Breakdown br = GradeCalculator.compute(panel, Arrays.asList("p1", "p2"), ms);
        assertEquals(8.5, br.criterionAverage.get(Criterion.VIVA), 1e-9);
        assertEquals("51/60", br.rubric.format());
        assertEquals("17/20", br.milestones.format());
        assertEquals("68/80", br.total.format());
        assertEquals("A", br.letter);                                   // 85%
        assertTrue(br.isComplete());
        assertEquals("Ready to publish", br.status());
        assertEquals("8.5/10", GradeCalculator.rubricLines(br).get("Viva answers"));
    }

    @Test
    public void incompleteSheetsAreNotPublishableAndOutOfRangeMarksAreClamped() {
        Map<String, Map<String, Integer>> panel = new HashMap<>();
        Map<String, Integer> a = new HashMap<>();
        a.put(Criterion.PROBLEM.key, 14);                               // a modified client sends 14/10
        panel.put("p1", a);
        GradeCalculator.Breakdown br = GradeCalculator.compute(panel, Arrays.asList("p1", "p2"),
                Collections.singletonList(new GradeCalculator.MilestoneMark("SRS", null)));
        assertEquals(10.0, br.criterionAverage.get(Criterion.PROBLEM), 1e-9);
        assertFalse(br.isComplete());
        assertEquals("Waiting for panel 0/2, milestones 0/1", br.status());
        assertEquals("F", GradeCalculator.letter(49.9));
        assertEquals("B+", GradeCalculator.letter(75));
        assertEquals("A", GradeCalculator.band("A-"));
    }

    // ---------------- readiness, badges, fair share, triage, radar, workload ----------------
    private static Group group(boolean withSupervisor) {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("ayesha", "Ayesha");
        names.put("bilal", "Bilal");
        names.put("chand", "Chand");
        return new Group("g1", "Team Orbit", "ayesha", new ArrayList<>(names.keySet()), names, "ABC234",
                withSupervisor ? "sup" : null, withSupervisor ? "Dr. Usman" : null, "assigned", 4);
    }

    @Test
    public void readinessListsWhatIsMissingAndReaches100() {
        Proposal approved = new Proposal("g1", "Team Orbit", "T", "Mobile", ProposalStatus.APPROVED, 1, null, null, null, 0);
        List<Task> fiveApproved = new ArrayList<>();
        for (int i = 0; i < 5; i++) fiveApproved.add(task("t" + i, "ayesha", TaskStatus.APPROVED, NOW + DAY, NOW));
        List<Milestone> ms = Collections.singletonList(new Milestone("m1", "SRS", NOW - DAY, true, NOW - DAY));
        ReadinessChecklist.Report early = ReadinessChecklist.evaluate(group(false), null, Collections.emptyList(), Collections.emptyList(), null, NOW);
        assertEquals(14, early.percent());                              // only "group formed"
        assertEquals("Proposal approved", early.nextStep().label);
        Defense d = defense("g1", "Team Orbit", NOW + 3 * DAY, 60, "Lab 2", "a", "b");
        ReadinessChecklist.Report done = ReadinessChecklist.evaluate(group(true), approved, fiveApproved, ms, d, NOW);
        assertEquals(100, done.percent());
        assertNull(done.nextStep());
        assertEquals("Defense ready", done.headline());
    }

    @Test
    public void badgesRewardRealProgressOnly() {
        Proposal approvedRev2 = new Proposal("g1", "T", "T", "Mobile", ProposalStatus.APPROVED, 2, null, null, null, 0);
        List<Task> tasks = new ArrayList<>();
        for (int i = 0; i < 5; i++) tasks.add(task("t" + i, "ayesha", TaskStatus.APPROVED, NOW + DAY, NOW - DAY)); // early
        List<BadgeEngine.Badge> b = BadgeEngine.evaluate("ayesha", approvedRev2, tasks, Collections.emptyList(), 71, null, NOW);
        Map<String, Boolean> earned = new HashMap<>();
        for (BadgeEngine.Badge x : b) earned.put(x.id, x.earned);
        assertTrue(earned.get("launch"));
        assertFalse(earned.get("first_try"));
        assertTrue(earned.get("comeback"));
        assertTrue(earned.get("finisher"));
        assertTrue(earned.get("early_bird"));
        assertTrue(earned.get("on_track"));
        assertFalse(earned.get("ready"));
        assertFalse(earned.get("distinction"));
        assertEquals(5, BadgeEngine.earnedCount(b));
        assertTrue(BadgeEngine.evaluate("bilal", null, tasks, Collections.emptyList(), 0, "A-", NOW)
                .get(8).earned);                                        // distinction after an A-
    }

    @Test
    public void fairShareFlagsAMemberWithNoApprovedWork() {
        List<Task> tasks = Arrays.asList(
                task("1", "ayesha", TaskStatus.APPROVED, NOW, NOW), task("2", "ayesha", TaskStatus.APPROVED, NOW, NOW),
                task("3", "bilal", TaskStatus.APPROVED, NOW, NOW), task("4", "bilal", TaskStatus.APPROVED, NOW, NOW),
                task("5", "chand", TaskStatus.SUBMITTED, NOW, NOW));     // submitted, not approved: does not count
        ContributionMeter.Report r = ContributionMeter.evaluate(group(true).getMemberNames(), tasks);
        assertEquals(33, r.fairPercent);
        assertEquals(50, r.shares.get(0).percent);
        assertEquals("Chand", r.shares.get(2).name);
        assertTrue(r.shares.get(2).low);
        assertEquals("Below half of a fair share: Chand", r.verdict());
        assertEquals("No approved work yet: shares appear after the first approval",
                ContributionMeter.evaluate(group(true).getMemberNames(), Collections.emptyList()).verdict());
    }

    @Test
    public void triageRanksLateAndQuietGroupsFirst() {
        List<Task> bad = Arrays.asList(task("1", "a", TaskStatus.OPEN, NOW - DAY, NOW - 10 * DAY),
                task("2", "a", TaskStatus.SUBMITTED, NOW + DAY, NOW - 9 * DAY), task("3", "a", TaskStatus.OPEN, NOW + DAY, NOW - 8 * DAY));
        RiskTriage.Assessment high = RiskTriage.assess(bad, Collections.emptyList(), NOW);
        assertEquals(RiskTriage.Level.HIGH, high.level);                 // 3 late + 1 review + 2 quiet + 2 low approval = 8
        assertEquals(8, high.score);
        assertTrue(high.reason().contains("1 late task"));
        assertTrue(high.reason().contains("quiet for 8 days"));
        RiskTriage.Assessment fine = RiskTriage.assess(Collections.singletonList(task("1", "a", TaskStatus.APPROVED, NOW + DAY, NOW)),
                Collections.emptyList(), NOW);
        assertEquals(RiskTriage.Level.LOW, fine.level);
    }

    @Test
    public void radarPutsLateAndMyWorkFirst() {
        List<Task> tasks = Arrays.asList(task("1", "bilal", TaskStatus.OPEN, NOW + 2 * DAY, NOW),
                task("2", "ayesha", TaskStatus.OPEN, NOW + 3 * DAY, NOW), task("3", "bilal", TaskStatus.IN_PROGRESS, NOW - DAY, NOW),
                task("4", "ayesha", TaskStatus.APPROVED, NOW + DAY, NOW), task("5", "ayesha", TaskStatus.OPEN, NOW + 20 * DAY, NOW));
        Meeting m = new Meeting("m", "g1", "Weekly sync", "", NOW + 5 * HOUR, 30, "s", "Dr", "room", Meeting.Status.SCHEDULED, "", null, 0);
        List<DeadlineRadar.Item> r = DeadlineRadar.scan("ayesha", tasks, Collections.emptyList(), Collections.singletonList(m), null, NOW);
        assertEquals(4, r.size());                                     // approved and far-away tasks are left out
        assertTrue(r.get(0).late);
        assertEquals("late by 1 day", r.get(0).when(NOW));
        assertEquals("Weekly sync", r.get(1).title);                    // mine, soonest
        assertEquals("in 5 h", r.get(1).when(NOW));
        assertEquals("Task 2", r.get(2).title);
    }

    @Test
    public void workloadCountsGroupsAndUpcomingPanels() {
        Map<String, String> staff = new LinkedHashMap<>();
        staff.put("u1", "Dr. Usman");
        staff.put("u2", "Ms. Hina");
        List<SupervisorLoad> loads = Collections.singletonList(new SupervisorLoad("u1", 3, Arrays.asList("g1", "g2", "g3")));
        List<Defense> d = Arrays.asList(defense("g1", "A", NOW + DAY, 60, "L1", "u1", "u2"),
                defense("g2", "B", NOW + 2 * DAY, 60, "L1", "u1", "u3"), defense("g3", "C", NOW - 2 * DAY, 60, "L1", "u2", "u3"));
        List<Workload.Entry> w = Workload.compute(staff, loads, d, NOW);
        assertEquals("Dr. Usman", w.get(0).name);
        assertEquals(8, w.get(0).points);
        assertEquals("Heavy", w.get(0).level());
        assertEquals("3/3 groups · 2 panels", w.get(0).describe());
        assertEquals("no supervision · 1 panel", w.get(1).describe()); // past defense not counted
    }

    // ---------------- Orbit Assistant ----------------
    @Test
    public void assistantUnderstandsEnglishAndRomanUrduAndUsesMyData() {
        AssistantEngine.Context c = new AssistantEngine.Context();
        c.firstName = "Ayesha";
        c.now = NOW;
        c.groupName = "Team Orbit";
        c.supervisorName = "Dr. Usman Tariq";
        c.radar = DeadlineRadar.scan("ayesha", Collections.singletonList(task("1", "ayesha", TaskStatus.OPEN, NOW + 2 * DAY, NOW)),
                Collections.emptyList(), Collections.emptyList(), null, NOW);
        assertEquals("Salam Ayesha! 👋 How may I help you? Ask about deadlines, your proposal, meetings, defense or results, in English or Roman Urdu.",
                AssistantEngine.greeting(c).text);
        AssistantEngine.Reply sup = AssistantEngine.reply("mera supervisor kon hai?", c);
        assertEquals("supervisor", sup.intent);
        assertTrue(sup.text.contains("Dr. Usman Tariq"));
        AssistantEngine.Reply due = AssistantEngine.reply("What is due this week?", c);
        assertEquals("deadline", due.intent);
        assertTrue(due.text.contains("Task 1 — in 2 days"));
        assertEquals(Module.WORKSPACE, due.actions.get(0).module);
        AssistantEngine.Reply result = AssistantEngine.reply("result kab aayega", c);
        assertTrue(result.text.contains("not published yet"));
        assertEquals("help", AssistantEngine.reply("blah blah", c).intent);
        assertEquals("thanks", AssistantEngine.reply("shukriya!", c).intent);
        assertEquals("greet", AssistantEngine.reply("hi", c).intent);
        assertEquals("deadline", AssistantEngine.reply("this week", c).intent);   // "this" must not look like "hi"

        AssistantEngine.Context staff = new AssistantEngine.Context();
        staff.role = Role.SUPERVISOR;
        staff.pendingReviews = 3;
        staff.attentionGroup = "Workspace Test (High risk)";
        AssistantEngine.Reply r = AssistantEngine.reply("How many tasks wait for review?", staff);
        assertEquals("3 submitted tasks are waiting for your review. Start with Workspace Test (High risk).", r.text);
        assertFalse(AssistantEngine.suggestions(Role.COORDINATOR).isEmpty());
    }

    // ---------------- chat timeline ----------------
    @Test
    public void chatGroupsRunsAndAddsDaySeparators() {
        TimeZone utc = TimeZone.getTimeZone("UTC");
        long today = 1_780_000_000_000L - (1_780_000_000_000L % DAY) + 10 * HOUR;   // 10:00 UTC
        List<ChatMessage> msgs = Arrays.asList(
                new ChatMessage("1", "ali", "Ali", "Salam", 1, today - DAY),                 // yesterday
                new ChatMessage("2", "ali", "Ali", "Task done", 2, today),
                new ChatMessage("3", "ali", "Ali", "Uploaded", 3, today + 2 * 60_000L),     // same run (2 min later)
                new ChatMessage("4", "me", "Me", "Great", 4, today + 3 * 60_000L),
                new ChatMessage("5", "ali", "Ali", "Thanks", 5, today + 20 * 60_000L),      // new run (17 min gap)
                new ChatMessage("6", "me", "Me", "sending…", 6, 0));                        // pending: counts as now
        List<ChatTimeline.Row> rows = ChatTimeline.build(msgs, "me", today + HOUR, utc);
        assertEquals(ChatTimeline.Row.DAY, rows.get(0).type);
        assertEquals("Yesterday", rows.get(0).dayLabel);
        assertEquals("Today", rows.get(2).dayLabel);
        ChatTimeline.Row task = rows.get(3);
        ChatTimeline.Row uploaded = rows.get(4);
        assertTrue(task.firstInRun);
        assertFalse(task.lastInRun);
        assertFalse(uploaded.firstInRun);
        assertTrue(uploaded.lastInRun);
        assertTrue(rows.get(5).mine);
        assertTrue(rows.get(6).firstInRun);                              // Ali again after a gap
        assertEquals(8, rows.size());                                     // 2 separators + 6 messages
        assertEquals("10:00", ChatTimeline.clock(today, utc));
    }
}
