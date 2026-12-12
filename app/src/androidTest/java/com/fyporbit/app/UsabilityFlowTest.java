package com.fyporbit.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Notice;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.auth.LoginActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Usability round on the real repositories against the LOCAL emulators (fictional data):
 * a member leaves, leadership moves, the new leader removes someone, the removed student starts
 * again; the task creator edits a task but an outsider cannot; a notice reaches a group member and
 * is marked read.
 */
@RunWith(AndroidJUnit4.class)
public class UsabilityFlowTest {

    private static final String PASSWORD = "Orbit#Test2026"; // emulator-only fictional password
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
    public void releaseForeground() {
        if (foreground != null) foreground.close();
    }

    private User signUp(String name) throws InterruptedException {
        sl.authRepository().signOut();
        Await<User> r = new Await<>();
        sl.authRepository().signUpStudent(name, "u" + UUID.randomUUID().toString().substring(0, 8) + "@example.edu",
                PASSWORD, r);
        return r.get();
    }

    private User signIn(User who) throws InterruptedException {
        sl.authRepository().signOut();
        Await<User> r = new Await<>();
        sl.authRepository().signIn(who.getEmail(), PASSWORD, r);
        return r.get();
    }

    private Group group(String gid) throws InterruptedException {
        Await<Group> g = new Await<>();
        Subscription s = sl.groupRepository().observeGroup(gid, g);
        Group out = g.get();
        s.cancel();
        return out;
    }

    @Test
    public void leaveHandOverRemoveEditAndNotify() throws Exception {
        assumeTrue("Runs only against the local emulator", BuildConfig.USE_FIREBASE_EMULATOR);
        sl = ServiceLocator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());

        // ---- A creates a group, B and C join ----
        User a = signUp("Asad Leader");
        Await<Group> made = new Await<>();
        sl.groupRepository().createGroup(a, "Usability Team", made);
        Group g = made.get();
        String gid = g.getId();
        User b = signUp("Bano Member");
        Await<String> jb = new Await<>();
        sl.groupRepository().joinGroup(b, g.getInviteCode(), jb);
        jb.get();
        User c = signUp("Chand Member");
        Await<String> jc = new Await<>();
        sl.groupRepository().joinGroup(c, g.getInviteCode(), jc);
        jc.get();

        // ---- B leaves, and can start a group of their own straight away ----
        b = signIn(b);
        Await<Void> leave = new Await<>();
        sl.groupRepository().leaveGroup(b, gid, leave);
        leave.get();
        Await<Group> bOwn = new Await<>();
        sl.groupRepository().createGroup(b, "Bano Solo", bOwn);
        assertNotNull(bOwn.get());

        // ---- the leader cannot leave; A hands over to C; C removes A ----
        a = signIn(a);
        Await<Void> leaderLeaves = new Await<>();
        sl.groupRepository().leaveGroup(a, gid, leaderLeaves);
        assertEquals(AppError.Kind.CONFLICT, leaderLeaves.failure().getKind());
        Await<Void> hand = new Await<>();
        sl.groupRepository().transferLeadership(a, gid, c.getUid(), hand);
        hand.get();
        c = signIn(c);
        Await<Void> remove = new Await<>();
        sl.groupRepository().removeMember(c, gid, a.getUid(), remove);
        remove.get();
        Group now = group(gid);
        assertEquals(c.getUid(), now.getLeaderUid());
        assertEquals(Collections.singletonList(c.getUid()), now.getMemberUids());

        // ---- the removed student's app clears the stale link, then they start again ----
        a = signIn(a);
        Await<Group> mine = new Await<>();
        Subscription ms = sl.groupRepository().observeMyGroup(a.getUid(), mine);
        assertNull("removed from the group: no group any more", mine.get());
        ms.cancel();
        Thread.sleep(1500);   // the stale groupId is cleared in the background
        Await<Group> aAgain = new Await<>();
        sl.groupRepository().createGroup(a, "Asad Again", aAgain);
        Group second = aAgain.get();

        // ---- task edit: the creator may, an outsider may not ----
        Await<String> t = new Await<>();
        sl.workspaceRepository().createTask(a, second.getId(), "ER diagram", "", a.getUid(), a.getName(),
                System.currentTimeMillis() + 86_400_000L, t);
        String tid = t.get();
        Await<Void> edit = new Await<>();
        sl.workspaceRepository().editTask(second.getId(), tid, "ER diagram v2", "Add relations", a.getUid(), a.getName(), edit);
        edit.get();
        Await<List<Task>> tasks = new Await<>();
        Subscription ts = sl.workspaceRepository().observeTasks(second.getId(), tasks);
        assertEquals("ER diagram v2", tasks.get().get(0).getTitle());
        ts.cancel();
        c = signIn(c);
        Await<Void> outsider = new Await<>();
        sl.workspaceRepository().editTask(second.getId(), tid, "Hijack", "", a.getUid(), a.getName(), outsider);
        assertEquals(AppError.Kind.PERMISSION_DENIED, outsider.failure().getKind());

        // ---- a notice from one member reaches another and is marked read ----
        User d = signUp("Dua Member");
        Await<String> jd = new Await<>();
        sl.groupRepository().joinGroup(d, second.getInviteCode(), jd);
        jd.get();
        a = signIn(a);
        sl.noticeRepository().send(a, group(second.getId()), Collections.singletonList(d.getUid()),
                "Approved: ER diagram v2", "Good work.");
        Thread.sleep(2000);
        d = signIn(d);
        List<Notice> unread = null;
        for (int i = 0; i < 10 && (unread == null || unread.isEmpty()); i++) {
            Await<List<Notice>> u = new Await<>();
            sl.noticeRepository().fetchUnread(d.getUid(), 0L, u);
            unread = u.get();
            if (unread.isEmpty()) Thread.sleep(500);
        }
        assertEquals(1, unread.size());
        assertEquals("Approved: ER diagram v2", unread.get(0).title);
        sl.noticeRepository().markAllRead(d.getUid(), unread);
        Thread.sleep(1500);
        Await<List<Notice>> after = new Await<>();
        sl.noticeRepository().fetchUnread(d.getUid(), 0L, after);
        assertTrue("marked read", after.get().isEmpty());
        assertFalse(unread.get(0).read);
    }
}
