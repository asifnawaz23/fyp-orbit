package com.fyporbit.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.net.Uri;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.SupervisorOption;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.ProposalRepository;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * P2 acceptance on the real Java repositories against the LOCAL Firebase emulators (fictional data):
 * two new students form a group → v1 with PDF → changes requested → v2 → stale review refused →
 * approved → supervisor assigned within capacity → supervisor sees the group.
 * Requires: firebase emulators (auth, firestore, storage) + node tools/seed/seed-emulator.mjs.
 */
@RunWith(AndroidJUnit4.class)
public class P2FlowTest {

    private static final String DEV_PASSWORD = "Orbit#Dev2026"; // emulator-only fictional password
    private static final String STUDENT_PASSWORD = "Orbit#Test2026";

    /** Small helper that turns a callback into a blocking result (test thread only). */
    private static final class Result<T> implements Callback<T> {
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<T> value = new AtomicReference<>();
        final AtomicReference<AppError> error = new AtomicReference<>();

        @Override
        public void onSuccess(T v) {
            value.set(v);
            latch.countDown();
        }

        @Override
        public void onError(AppError e) {
            error.set(e);
            latch.countDown();
        }

        T get() throws InterruptedException {
            assertTrue("timed out", latch.await(30, TimeUnit.SECONDS));
            if (error.get() != null) throw new AssertionError(error.get().getKind() + ": " + error.get().getMessage());
            return value.get();
        }

        AppError failure() throws InterruptedException {
            assertTrue("timed out", latch.await(30, TimeUnit.SECONDS));
            assertNotNull("expected an error", error.get());
            return error.get();
        }
    }

    private ServiceLocator sl;

    private User signIn(String email, String password) throws InterruptedException {
        sl.authRepository().signOut();
        Result<User> r = new Result<>();
        sl.authRepository().signIn(email, password, r);
        return r.get();
    }

    private User signUp(String name) throws InterruptedException {
        sl.authRepository().signOut();
        Result<User> r = new Result<>();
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
        Result<Group> created = new Result<>();
        sl.groupRepository().createGroup(studentA, "Team Orbit Test", created);
        Group group = created.get();
        String gid = group.getId();

        signIn(studentB.getEmail(), STUDENT_PASSWORD);
        Result<String> joined = new Result<>();
        sl.groupRepository().joinGroup(studentB, group.getInviteCode(), joined);
        assertEquals(gid, joined.get());
        Result<String> joinedAgain = new Result<>();
        sl.groupRepository().joinGroup(studentB, group.getInviteCode(), joinedAgain);
        assertEquals("retry keeps one membership", gid, joinedAgain.get());

        // --- v1 with a PDF ---
        File pdf = new File(ctx.getCacheDir(), "p2-test.pdf");
        try (FileOutputStream out = new FileOutputStream(pdf)) {
            out.write("%PDF-1.4\n% FYP Orbit fictional test file\n".getBytes(StandardCharsets.US_ASCII));
        }
        signIn(studentA.getEmail(), STUDENT_PASSWORD);
        ProposalRepository proposals = sl.proposalRepository();
        Result<Integer> v1 = new Result<>();
        proposals.submitRevision(studentA, gid, "Team Orbit Test", 1, draft("Smart Attendance"),
                new ProposalRepository.Attachment(Uri.fromFile(pdf), "proposal.pdf", pdf.length()), "req-v1-" + gid, v1);
        assertEquals(Integer.valueOf(1), v1.get());

        // duplicate submission while waiting for review is refused
        Result<Integer> dup = new Result<>();
        proposals.submitRevision(studentA, gid, "Team Orbit Test", 2, draft("Again"), null, "req-dup-" + gid, dup);
        assertEquals(AppError.Kind.CONFLICT, dup.failure().getKind());

        // --- committee requests changes on v1 ---
        User committee = signIn("committee@example.edu", DEV_PASSWORD);
        Result<Void> changes = new Result<>();
        proposals.review(committee, gid, 1, ReviewOutcome.CHANGES_REQUESTED, "Narrow the scope to one campus.", "rv1-" + gid, changes);
        changes.get();

        // --- v2 ---
        signIn(studentA.getEmail(), STUDENT_PASSWORD);
        Result<Integer> v2 = new Result<>();
        proposals.submitRevision(studentA, gid, "Team Orbit Test", 2, draft("Smart Attendance (one campus)"), null, "req-v2-" + gid, v2);
        assertEquals(Integer.valueOf(2), v2.get());

        // --- stale review on v1 refused, then approve v2 ---
        User committee2 = signIn("committee2@example.edu", DEV_PASSWORD);
        Result<Void> stale = new Result<>();
        proposals.review(committee2, gid, 1, ReviewOutcome.APPROVED, "", "stale-" + gid, stale);
        assertEquals(AppError.Kind.CONFLICT, stale.failure().getKind());
        Result<Void> approve = new Result<>();
        proposals.review(committee2, gid, 2, ReviewOutcome.APPROVED, "", "rv2-" + gid, approve);
        approve.get();

        // both revisions persist
        Result<List<ProposalRevision>> revs = new Result<>();
        Subscription s = proposals.observeRevisions(gid, revs);
        List<ProposalRevision> history = revs.get();
        s.cancel();
        assertEquals(2, history.size());
        assertTrue(history.get(1).hasPdf());

        // --- allocate a supervisor that still has capacity ---
        Result<List<SupervisorOption>> opts = new Result<>();
        Subscription os = sl.allocationRepository().observeSupervisorOptions(opts);
        List<SupervisorOption> options = opts.get();
        os.cancel();
        SupervisorOption chosen = null;
        for (SupervisorOption o : options) if (o.canTakeGroup()) chosen = o;
        assumeTrue("Every seeded supervisor is full; re-seed the emulator to repeat this step", chosen != null);
        Result<Void> assigned = new Result<>();
        sl.allocationRepository().assign(gid, chosen.getUid(), chosen.getName(), assigned);
        assigned.get();

        // --- supervisor sees the group ---
        User supervisor = signIn("supervisor1@example.edu", DEV_PASSWORD);
        if (!supervisor.getUid().equals(chosen.getUid())) supervisor = signIn("supervisor2@example.edu", DEV_PASSWORD);
        assertEquals(chosen.getUid(), supervisor.getUid());
        Result<List<Group>> mine = new Result<>();
        Subscription ms = sl.groupRepository().observeSupervisedGroups(supervisor.getUid(), mine);
        List<Group> groups = mine.get();
        ms.cancel();
        boolean found = false;
        for (Group g : groups) if (g.getId().equals(gid)) found = true;
        assertTrue("assigned supervisor sees the group", found);
        sl.authRepository().signOut();
    }
}
