package com.fyporbit.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
import com.fyporbit.app.core.insight.ArchiveFilter;
import com.fyporbit.app.core.insight.SimilarityChecker;
import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.auth.LoginActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * P5 on the real repositories against the LOCAL emulators (fictional data, seeded archive):
 * a near-copy proposal is flagged against the seeded archive, the coordinator archives the approved
 * project once (a retry changes nothing, an unapproved one is refused), and a student filters it.
 */
@RunWith(AndroidJUnit4.class)
public class P5FlowTest {

    private static final String DEV_PASSWORD = "Orbit#Dev2026"; // emulator-only fictional password
    private static final String PASSWORD = "Orbit#Test2026";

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

    private List<ArchiveProject> archiveNow() throws InterruptedException {
        Await<List<ArchiveProject>> a = new Await<>();
        Subscription s = sl.archiveRepository().observeArchive(a);
        List<ArchiveProject> list = a.get();
        s.cancel();
        return list;
    }

    private String submittedGroup(String title, String description) throws InterruptedException {
        sl.authRepository().signOut();
        Await<User> su = new Await<>();
        sl.authRepository().signUpStudent("Archive Tester", "arc" + UUID.randomUUID().toString().substring(0, 8)
                + "@example.edu", PASSWORD, su);
        User student = su.get();
        Await<Group> g = new Await<>();
        sl.groupRepository().createGroup(student, "Archive " + UUID.randomUUID().toString().substring(0, 4), g);
        String gid = g.get().getId();
        Await<Integer> v1 = new Await<>();
        sl.proposalRepository().submitRevision(student, gid, "Archive Team", 1, new ProposalDraft(title,
                "Mobile Applications", description, "Live location and alerts for riders",
                Arrays.asList("Java", "Android", "Firebase")), null, "p5-" + gid, v1);
        v1.get();
        return gid;
    }

    @Test
    public void similarityArchiveOnceAndFilter() throws Exception {
        assumeTrue("Runs only against the local emulator", BuildConfig.USE_FIREBASE_EMULATOR);
        sl = ServiceLocator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());

        // ---- 1. a near copy of the seeded 2022 bus tracker; an unrelated idea ----
        String marker = UUID.randomUUID().toString().substring(0, 6);
        String description = "Students miss university buses because shuttle timings change without notice. "
                + "The Android app shows the live GPS location of every shuttle on a map. " + marker;
        String gid = submittedGroup("Campus Shuttle Tracker " + marker, description);
        String pending = submittedGroup("Recipe Planner " + marker,
                "Home cooks waste groceries because they plan meals badly and forget leftovers. " + marker);

        User coordinator = signIn("coordinator@example.edu", DEV_PASSWORD);
        // only the seeded fixtures (ids arc-*): earlier runs of this test archive their own near copies
        List<ArchiveProject> seeded = new java.util.ArrayList<>();
        for (ArchiveProject p : archiveNow()) if (p.getId().startsWith("arc-")) seeded.add(p);
        assumeTrue("Seed the archive first: node tools/seed/seed-emulator.mjs", seeded.size() >= 15);
        SimilarityChecker checker = new SimilarityChecker(seeded);
        SimilarityChecker.Result top = checker.check(description, 1, null).get(0);
        assertEquals("arc-2022-bus", top.project.getId());
        assertEquals(SimilarityChecker.Level.NEAR_MATCH, top.level);
        assertEquals(SimilarityChecker.Level.UNRELATED,
                SimilarityChecker.levelOf(checker.maxScore("Home cooks waste groceries because they plan meals badly.")));

        // ---- 2. unapproved projects cannot be archived ----
        Await<Boolean> early = new Await<>();
        sl.archiveRepository().archiveApprovedProject(coordinator, pending, 2026, early);
        AppError refused = early.failure();
        assertNotNull(refused);

        // ---- 3. committee approves; coordinator archives once, the retry changes nothing ----
        User committee = signIn("committee@example.edu", DEV_PASSWORD);
        Await<Void> ok = new Await<>();
        sl.proposalRepository().review(committee, gid, 1, ReviewOutcome.APPROVED, "", "p5r-" + gid, ok);
        ok.get();
        coordinator = signIn("coordinator@example.edu", DEV_PASSWORD);
        Await<Boolean> first = new Await<>();
        sl.archiveRepository().archiveApprovedProject(coordinator, gid, 2026, first);
        assertTrue(first.get());
        Await<Boolean> again = new Await<>();
        sl.archiveRepository().archiveApprovedProject(coordinator, gid, 2026, again);
        assertFalse("retry must not create a second record", again.get());

        // ---- 4. a student browses and filters the archive ----
        signIn("student.a@example.edu", DEV_PASSWORD);
        List<ArchiveProject> all = archiveNow();
        ArchiveProject mine = null;
        for (ArchiveProject p : all) if (p.getId().equals(gid)) mine = p;
        assertNotNull(mine);
        assertEquals(Arrays.asList("Java"), mine.getLanguages());
        assertEquals(2026, mine.getYear());
        assertFalse(mine.getSummary().isEmpty());
        List<ArchiveProject> filtered = ArchiveFilter.NONE.with(ArchiveFilter.Dimension.YEAR, "2026")
                .withQuery(marker).apply(all);
        assertEquals(1, filtered.size());
        sl.authRepository().signOut();
    }
}
