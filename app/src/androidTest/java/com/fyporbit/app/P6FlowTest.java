package com.fyporbit.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.grading.Criterion;
import com.fyporbit.app.core.grading.GradeCalculator;
import com.fyporbit.app.core.schedule.DefenseScheduler;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.PublishedResult;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.auth.LoginActivity;
import com.fyporbit.app.ui.report.ReportPdf;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * P6 on the real repositories against the LOCAL emulators (fictional data): defense booking with a real
 * clash refused by the server, draft marks hidden from the student, panel marks 8/10 + 9/10, publish,
 * the student reads the published result, and the transcript PDF is written.
 */
@RunWith(AndroidJUnit4.class)
public class P6FlowTest {

    private static final String DEV_PASSWORD = "Orbit#Dev2026"; // emulator-only fictional password
    private static final String PASSWORD = TestSupervisors.PASSWORD;

    private ActivityScenario<LoginActivity> foreground;
    private ServiceLocator sl;

    @Before
    public void keepAppInForeground() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ServiceLocator.get(c).authRepository().signOut();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> ServiceLocator.get(c).sessionManager().clear());
        foreground = ActivityScenario.launch(LoginActivity.class);
    }

    @After
    public void release() {
        if (foreground != null) foreground.close();
    }

    private User signIn(String email, String password) throws InterruptedException {
        sl.authRepository().signOut();
        Await<User> r = new Await<>();
        sl.authRepository().signIn(email, password, r);
        return r.get();
    }

    /** A student with an approved proposal, assigned to {@code supervisor}. Returns {student, groupId}. */
    private Object[] approvedGroup(TestSupervisors.Made supervisor, String title) throws InterruptedException {
        sl.authRepository().signOut();
        Await<User> su = new Await<>();
        sl.authRepository().signUpStudent("Defense Student", "def" + UUID.randomUUID().toString().substring(0, 8)
                + "@example.edu", PASSWORD, su);
        User student = su.get();
        Await<Group> g = new Await<>();
        sl.groupRepository().createGroup(student, "Defense " + UUID.randomUUID().toString().substring(0, 4), g);
        String gid = g.get().getId();
        Await<Integer> v1 = new Await<>();
        sl.proposalRepository().submitRevision(student, gid, "Defense Team", 1, new ProposalDraft(title,
                "Mobile Applications", "A clear problem statement that is long enough for the proposal rules.",
                "Objectives that are long enough", Arrays.asList("Java", "Firebase")), null, "p6-" + gid, v1);
        v1.get();
        User committee = signIn("committee@example.edu", DEV_PASSWORD);
        Await<Void> ok = new Await<>();
        sl.proposalRepository().review(committee, gid, 1, ReviewOutcome.APPROVED, "", "p6r-" + gid, ok);
        ok.get();
        Await<Void> assigned = new Await<>();
        sl.allocationRepository().assign(gid, supervisor.uid, supervisor.name, assigned);
        assigned.get();
        return new Object[]{student, gid};
    }

    @Test
    public void defenseClashMarksPublishAndTranscript() throws Exception {
        assumeTrue("Runs only against the local emulator", BuildConfig.USE_FIREBASE_EMULATOR);
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        sl = ServiceLocator.get(ctx);

        TestSupervisors.Made sup = TestSupervisors.fresh(sl, "Mobile Applications");
        TestSupervisors.Made p1 = TestSupervisors.fresh(sl, "Artificial Intelligence");
        TestSupervisors.Made p2 = TestSupervisors.fresh(sl, "Web Development");
        Object[] a = approvedGroup(sup, "Smart Canteen Queue");
        Object[] b = approvedGroup(sup, "Hostel Laundry Tracker");
        User studentA = (User) a[0];
        String gidA = (String) a[1];
        String gidB = (String) b[1];

        // ---- 1. coordinator books A; B at an overlapping time with the same panel member is refused ----
        User coordinator = signIn("coordinator@example.edu", DEV_PASSWORD);
        long slot = DefenseScheduler.SLOT_MINUTES * 60_000L;
        long start = ((System.currentTimeMillis() + 3 * 86_400_000L) / slot) * slot;
        String roomA = "Lab " + UUID.randomUUID().toString().substring(0, 4);
        List<String> panel = Arrays.asList(p1.uid, p2.uid);
        Defense defenseA = new Defense(gidA, "Group A", "Smart Canteen Queue", sup.uid, start, 60, roomA, panel,
                Arrays.asList(p1.name, p2.name), DefenseScheduler.slotKeys(start, 60, roomA, panel));
        Await<Void> booked = new Await<>();
        sl.defenseRepository().schedule(coordinator, defenseA, booked);
        booked.get();

        String roomB = "Room " + UUID.randomUUID().toString().substring(0, 4);
        List<String> panelB = Arrays.asList(p1.uid, p2.uid);
        Defense clash = new Defense(gidB, "Group B", "Hostel Laundry Tracker", sup.uid, start + slot, 60, roomB, panelB,
                Arrays.asList(p1.name, p2.name), DefenseScheduler.slotKeys(start + slot, 60, roomB, panelB));
        Await<Void> refused = new Await<>();
        sl.defenseRepository().schedule(coordinator, clash, refused);
        AppError err = refused.failure();
        assertEquals(AppError.Kind.CONFLICT, err.getKind());
        assertTrue(err.getMessage(), err.getMessage().contains("already on another panel"));

        // ---- 2. the student cannot read draft marks ----
        signIn(studentA.getEmail(), PASSWORD);
        Await<Map<String, Map<String, Integer>>> draft = new Await<>();
        Subscription ds = sl.defenseRepository().observeGradeSheet(gidA, draft);
        assertEquals(AppError.Kind.PERMISSION_DENIED, draft.failure().getKind());
        ds.cancel();

        // ---- 3. both panel members mark (8s and 9s) ----
        for (Object[] pm : new Object[][]{{p1, 8}, {p2, 9}}) {
            TestSupervisors.Made who = (TestSupervisors.Made) pm[0];
            signIn(who.email, PASSWORD);
            Map<String, Integer> marks = new HashMap<>();
            for (Criterion c : Criterion.values()) marks.put(c.key, (Integer) pm[1]);
            Await<Void> saved = new Await<>();
            sl.defenseRepository().savePanelMarks(gidA, who.uid, marks, saved);
            saved.get();
        }

        // ---- 4. coordinator computes and publishes; equal-point marks add up ----
        coordinator = signIn("coordinator@example.edu", DEV_PASSWORD);
        Await<Map<String, Map<String, Integer>>> sheet = new Await<>();
        Subscription ss = sl.defenseRepository().observeGradeSheet(gidA, sheet);
        GradeCalculator.Breakdown br = GradeCalculator.compute(sheet.get(), panel, Collections.emptyList());
        ss.cancel();
        assertTrue(br.isComplete());
        assertEquals("51/60", br.total.format());
        assertEquals("A", br.letter);
        Await<Void> published = new Await<>();
        sl.defenseRepository().publish(coordinator, defenseA, br, Collections.emptyMap(), published);
        published.get();

        // ---- 5. the student now reads the published result and gets a transcript PDF ----
        signIn(studentA.getEmail(), PASSWORD);
        Await<PublishedResult> res = new Await<>();
        Subscription rs = sl.defenseRepository().observeResult(gidA, res);
        PublishedResult r = res.get();
        rs.cancel();
        assertNotNull(r);
        assertEquals("51/60 (85%) · A", r.summary());
        File pdf = ReportPdf.transcript(ctx, r, Collections.singletonList(studentA.getName()));
        assertTrue(pdf.exists() && pdf.length() > 1000);

        // ---- 6. clean up the booking so repeated runs stay independent ----
        coordinator = signIn("coordinator@example.edu", DEV_PASSWORD);
        Await<Void> cancelled = new Await<>();
        sl.defenseRepository().cancel(defenseA, cancelled);
        cancelled.get();
        sl.authRepository().signOut();
    }
}
