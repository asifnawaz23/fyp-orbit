package com.fyporbit.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.ui.auth.LoginActivity;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.ProgressStats;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.SupervisorOption;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.model.WeeklyRemark;
import com.fyporbit.app.data.repository.WorkspaceRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * P3 acceptance on the real Java repositories against the LOCAL Firebase emulators (fictional data):
 * an assigned group gets 5 tasks, the supervisor approves 2 → stats read "40% approved tasks";
 * one overdue task counts as late; students cannot approve; "needs changes" requires a remark;
 * milestones and weekly remarks are supervisor-only and visible to the group.
 */
@RunWith(AndroidJUnit4.class)
public class P3FlowTest {

    /**
     * Keep a real screen in front while the test runs. Some phones (e.g. Infinix XOS "PM/Clean")
     * kill third-party apps that have no visible activity after ~12 s, which looks like a crash.
     */
    private ActivityScenario<LoginActivity> foreground;

    @Before
    public void keepAppInForeground() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ServiceLocator.get(c).authRepository().signOut();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> ServiceLocator.get(c).sessionManager().clear());
        foreground = ActivityScenario.launch(LoginActivity.class);
    }

    @After
    public void releaseForeground() {
        if (foreground != null) foreground.close();
    }

    private static final String DEV_PASSWORD = "Orbit#Dev2026"; // emulator-only fictional password
    private static final String STUDENT_PASSWORD = "Orbit#Test2026";
    private static final long DAY = 86_400_000L;

    private ServiceLocator sl;

    private User signIn(String email, String password) throws InterruptedException {
        sl.authRepository().signOut();
        Await<User> r = new Await<>();
        sl.authRepository().signIn(email, password, r);
        return r.get();
    }

    private User signUp(String name) throws InterruptedException {
        sl.authRepository().signOut();
        Await<User> r = new Await<>();
        sl.authRepository().signUpStudent(name, "t" + UUID.randomUUID().toString().substring(0, 8) + "@example.edu",
                STUDENT_PASSWORD, r);
        return r.get();
    }

    @Test
    public void fortyPercentLateWorkAndReviewRules() throws Exception {
        assumeTrue("Runs only against the local emulator", BuildConfig.USE_FIREBASE_EMULATOR);
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        sl = ServiceLocator.get(ctx);

        // ---- an approved, assigned group (same path as P2) ----
        User student = signUp("Ayesha Workspace");
        Await<Group> created = new Await<>();
        sl.groupRepository().createGroup(student, "Workspace Test", created);
        String gid = created.get().getId();
        Await<Integer> v1 = new Await<>();
        sl.proposalRepository().submitRevision(student, gid, "Workspace Test", 1,
                new ProposalDraft("Smart Library Seats", "Mobile Applications",
                        "Students waste time looking for free seats in the library during exams.",
                        "Live seat map and reservations", Arrays.asList("Java", "Firebase")),
                null, "p3-" + gid, v1);
        v1.get();
        User committee = signIn("committee@example.edu", DEV_PASSWORD);
        Await<Void> approve = new Await<>();
        sl.proposalRepository().review(committee, gid, 1, ReviewOutcome.APPROVED, "", "p3r-" + gid, approve);
        approve.get();
        Await<List<SupervisorOption>> opts = new Await<>();
        Subscription os = sl.allocationRepository().observeSupervisorOptions(opts);
        List<SupervisorOption> options = opts.get();
        os.cancel();
        SupervisorOption chosen = null;
        for (SupervisorOption o : options) if (o.canTakeGroup() && isSeededSupervisor(o)) chosen = o; // P4FlowTest adds approved teachers we cannot sign in as
        assumeTrue("Every seeded supervisor is full; re-seed the emulator", chosen != null);
        Await<Void> assigned = new Await<>();
        sl.allocationRepository().assign(gid, chosen.getUid(), chosen.getName(), assigned);
        assigned.get();

        // ---- student creates 5 tasks (one already overdue) and submits 3 ----
        User me = signIn(student.getEmail(), STUDENT_PASSWORD);
        WorkspaceRepository ws = sl.workspaceRepository();
        long now = System.currentTimeMillis();
        List<String> ids = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            Await<String> t = new Await<>();
            long due = i == 5 ? now - DAY : now + i * DAY; // task 5 is late on purpose
            ws.createTask(me, gid, "Task " + i, "", me.getUid(), me.getName(), due, t);
            ids.add(t.get());
        }
        for (int i = 0; i < 3; i++) {
            Await<Void> s = new Await<>();
            ws.submitTask(gid, ids.get(i), "Done: see shared folder", null, "sub-" + i + "-" + gid, s);
            s.get();
        }
        // a student cannot approve their own work (rules refuse even if the app were modified)
        Await<Void> selfApprove = new Await<>();
        ws.reviewTask(me, gid, ids.get(0), TaskStatus.APPROVED, "", selfApprove);
        assertEquals(AppError.Kind.PERMISSION_DENIED, selfApprove.failure().getKind());

        // ---- supervisor: approve 2, needs-changes requires remark, milestone + weekly remark ----
        String supEmail = chosen.getName().contains("Usman") ? "supervisor1@example.edu" : "supervisor2@example.edu";
        User sup = signIn(supEmail, DEV_PASSWORD);
        assertEquals(chosen.getUid(), sup.getUid());
        for (int i = 0; i < 2; i++) {
            Await<Void> r = new Await<>();
            ws.reviewTask(sup, gid, ids.get(i), TaskStatus.APPROVED, "", r);
            r.get();
        }
        Await<Void> noRemark = new Await<>();
        ws.reviewTask(sup, gid, ids.get(2), TaskStatus.NEEDS_CHANGES, "", noRemark);
        assertEquals(AppError.Kind.PERMISSION_DENIED, noRemark.failure().getKind());
        Await<Void> withRemark = new Await<>();
        ws.reviewTask(sup, gid, ids.get(2), TaskStatus.NEEDS_CHANGES, "Add screenshots", withRemark);
        withRemark.get();
        Await<Void> ms = new Await<>();
        ws.addMilestone(sup, gid, "Requirements signed off", now + 7 * DAY, ms);
        ms.get();
        Await<Void> wr = new Await<>();
        ws.addWeeklyRemark(sup, gid, "Good start. Finish the seat map this week.", wr);
        wr.get();

        // ---- what the dashboard computes from live data ----
        Await<List<Task>> tasks = new Await<>();
        Subscription ts = ws.observeTasks(gid, tasks);
        List<Task> all = tasks.get();
        ts.cancel();
        Await<List<Milestone>> milestones = new Await<>();
        Subscription mss = ws.observeMilestones(gid, milestones);
        List<Milestone> mList = milestones.get();
        mss.cancel();
        ProgressStats stats = ProgressStats.of(all, mList, System.currentTimeMillis());
        assertEquals(5, stats.getTotalTasks());
        assertEquals(2, stats.getApprovedTasks());
        assertEquals("40% approved tasks", stats.approvedLabel());
        assertEquals(1, stats.getLateTasks());
        assertEquals(1, stats.count(TaskStatus.NEEDS_CHANGES));
        assertEquals("0 of 1 milestones done", stats.milestoneLabel());

        // the student sees the weekly remark
        signIn(student.getEmail(), STUDENT_PASSWORD);
        Await<List<WeeklyRemark>> remarks = new Await<>();
        Subscription rs = ws.observeRemarks(gid, remarks);
        List<WeeklyRemark> rList = remarks.get();
        rs.cancel();
        assertTrue(!rList.isEmpty() && rList.get(0).getText().startsWith("Good start"));
        sl.authRepository().signOut();
    }

    /** Only the two seeded supervisors have a known password; staff approved by other tests are skipped. */
    private static boolean isSeededSupervisor(SupervisorOption o) {
        return "Dr. Usman Tariq".equals(o.getName()) || "Ms. Hina Raza".equals(o.getName());
    }
}
