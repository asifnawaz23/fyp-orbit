package com.fyporbit.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.net.Uri;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.ui.auth.LoginActivity;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.SupervisorOption;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.ProposalRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * P2 acceptance on the real Java repositories against the LOCAL Firebase emulators (fictional data):
 * two new students form a group → v1 with PDF → changes requested → v2 → stale review refused →
 * approved → supervisor assigned within capacity → supervisor sees the group.
 * Requires: firebase emulators (auth, firestore, storage) + node tools/seed/seed-emulator.mjs.
 */
@RunWith(AndroidJUnit4.class)
public class P2FlowTest {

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
        String email = "t" + UUID.randomUUID().toString().substring(0, 8) + "@example.edu";
        sl.authRepository().signUpStudent(name, email, STUDENT_PASSWORD, r);
        return r.get();
    }

    private static ProposalDraft draft(String title) {
        return new ProposalDraft(title, "Mobile Applications",
                "QR based attendance system for university classes with live analytics.",
                "Reduce proxy attendance and save lecture time.", Arrays.asList("Java", "Firebase"));
    }

    @Test
    public void studentCommitteeSupervisorFlow() throws Exception {
        assumeTrue("Runs only against the local emulator", BuildConfig.USE_FIREBASE_EMULATOR);
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        sl = ServiceLocator.get(ctx);

        // --- two unrelated new students; A creates, B joins (retry is idempotent) ---
        User studentB = signUp("Bilal Test");
        User studentA = signUp("Ayesha Test");
        Await<Group> created = new Await<>();
        sl.groupRepository().createGroup(studentA, "Team Orbit Test", created);
        Group group = created.get();
        String gid = group.getId();

        signIn(studentB.getEmail(), STUDENT_PASSWORD);
        Await<String> joined = new Await<>();
        sl.groupRepository().joinGroup(studentB, group.getInviteCode(), joined);
        assertEquals(gid, joined.get());
        Await<String> joinedAgain = new Await<>();
        sl.groupRepository().joinGroup(studentB, group.getInviteCode(), joinedAgain);
        assertEquals("retry keeps one membership", gid, joinedAgain.get());

        // --- v1 with a PDF ---
        File pdf = new File(ctx.getCacheDir(), "p2-test.pdf");
        try (FileOutputStream out = new FileOutputStream(pdf)) {
            out.write("%PDF-1.4\n% FYP Orbit fictional test file\n".getBytes(StandardCharsets.US_ASCII));
        }
        signIn(studentA.getEmail(), STUDENT_PASSWORD);
        ProposalRepository proposals = sl.proposalRepository();
        Await<Integer> v1 = new Await<>();
        proposals.submitRevision(studentA, gid, "Team Orbit Test", 1, draft("Smart Attendance"),
                new ProposalRepository.Attachment(Uri.fromFile(pdf), "proposal.pdf", pdf.length()), "req-v1-" + gid, v1);
        assertEquals(Integer.valueOf(1), v1.get());

        // duplicate submission while waiting for review is refused
        Await<Integer> dup = new Await<>();
        proposals.submitRevision(studentA, gid, "Team Orbit Test", 2, draft("Again"), null, "req-dup-" + gid, dup);
        assertEquals(AppError.Kind.CONFLICT, dup.failure().getKind());

        // --- committee requests changes on v1 ---
        User committee = signIn("committee@example.edu", DEV_PASSWORD);
        Await<Void> changes = new Await<>();
        proposals.review(committee, gid, 1, ReviewOutcome.CHANGES_REQUESTED, "Narrow the scope to one campus.", "rv1-" + gid, changes);
        changes.get();

        // --- v2 ---
        signIn(studentA.getEmail(), STUDENT_PASSWORD);
        Await<Integer> v2 = new Await<>();
        proposals.submitRevision(studentA, gid, "Team Orbit Test", 2, draft("Smart Attendance (one campus)"), null, "req-v2-" + gid, v2);
        assertEquals(Integer.valueOf(2), v2.get());

        // --- stale review on v1 refused, then approve v2 ---
        User committee2 = signIn("committee2@example.edu", DEV_PASSWORD);
        Await<Void> stale = new Await<>();
        proposals.review(committee2, gid, 1, ReviewOutcome.APPROVED, "", "stale-" + gid, stale);
        assertEquals(AppError.Kind.CONFLICT, stale.failure().getKind());
        Await<Void> approve = new Await<>();
        proposals.review(committee2, gid, 2, ReviewOutcome.APPROVED, "", "rv2-" + gid, approve);
        approve.get();

        // both revisions persist
        Await<List<ProposalRevision>> revs = new Await<>();
        Subscription s = proposals.observeRevisions(gid, revs);
        List<ProposalRevision> history = revs.get();
        s.cancel();
        assertEquals(2, history.size());
        assertTrue(history.get(1).hasPdf());

        // --- allocate a supervisor that still has capacity ---
        Await<List<SupervisorOption>> opts = new Await<>();
        Subscription os = sl.allocationRepository().observeSupervisorOptions(opts);
        List<SupervisorOption> options = opts.get();
        os.cancel();
        SupervisorOption chosen = null;
        for (SupervisorOption o : options) if (o.canTakeGroup() && isSeededSupervisor(o)) chosen = o; // P4FlowTest adds approved teachers we cannot sign in as
        assumeTrue("Every seeded supervisor is full; re-seed the emulator to repeat this step", chosen != null);
        Await<Void> assigned = new Await<>();
        sl.allocationRepository().assign(gid, chosen.getUid(), chosen.getName(), assigned);
        assigned.get();

        // --- supervisor sees the group ---
        User supervisor = signIn("supervisor1@example.edu", DEV_PASSWORD);
        if (!supervisor.getUid().equals(chosen.getUid())) supervisor = signIn("supervisor2@example.edu", DEV_PASSWORD);
        assertEquals(chosen.getUid(), supervisor.getUid());
        Await<List<Group>> mine = new Await<>();
        Subscription ms = sl.groupRepository().observeSupervisedGroups(supervisor.getUid(), mine);
        List<Group> groups = mine.get();
        ms.cancel();
        boolean found = false;
        for (Group g : groups) if (g.getId().equals(gid)) found = true;
        assertTrue("assigned supervisor sees the group", found);
        sl.authRepository().signOut();
    }

    /** Only the two seeded supervisors have a known password; staff approved by other tests are skipped. */
    private static boolean isSeededSupervisor(SupervisorOption o) {
        return "Dr. Usman Tariq".equals(o.getName()) || "Ms. Hina Raza".equals(o.getName());
    }
}
