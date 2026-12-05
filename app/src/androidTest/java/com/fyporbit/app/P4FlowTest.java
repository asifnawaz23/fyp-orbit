package com.fyporbit.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.concurrent.ChatOutbox;
import com.fyporbit.app.core.concurrent.QrPayload;
import com.fyporbit.app.core.concurrent.QrTokenRotator;
import com.fyporbit.app.data.model.Announcement;
import com.fyporbit.app.data.model.AttendanceRecord;
import com.fyporbit.app.data.model.ChatMessage;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.PendingStaff;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.CommunicationRepository;
import com.fyporbit.app.ui.auth.LoginActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Staff portal + P4 on the real repositories against the LOCAL Firebase emulators (fictional data):
 * a teacher requests supervisor access → coordinator approves → the new supervisor gets a group,
 * chats through the ChatOutbox thread, schedules a meeting, opens QR attendance; the student checks in
 * once (a repeat scan stays one record); announcements are audience-scoped.
 */
@RunWith(AndroidJUnit4.class)
public class P4FlowTest {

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

    private static String email(String prefix) {
        return prefix + UUID.randomUUID().toString().substring(0, 8) + "@example.edu";
    }

    @Test
    public void staffPortalChatMeetingAttendanceAnnouncements() throws Exception {
        assumeTrue("Runs only against the local emulator", BuildConfig.USE_FIREBASE_EMULATOR);
        sl = ServiceLocator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());

        // ---- 1. teacher requests supervisor access; coordinator approves ----
        String teacherEmail = email("teach");
        sl.authRepository().signOut();
        Await<User> req = new Await<>();
        sl.authRepository().signUpStaff("Dr. Test Teacher", teacherEmail, PASSWORD, Role.SUPERVISOR,
                "Computer Science", "EMP-9", Collections.singletonList("Mobile Applications"), req);
        User pending = req.get();
        assertEquals(Role.PENDING, pending.getRole());
        assertTrue(pending instanceof PendingStaff);

        User coordinator = signIn("coordinator@example.edu", DEV_PASSWORD);
        Await<List<PendingStaff>> list = new Await<>();
        Subscription ls = sl.userRepository().observePendingStaff(list);
        PendingStaff mine = null;
        for (PendingStaff p : list.get()) if (p.getEmail().equals(teacherEmail)) mine = p;
        ls.cancel();
        assertTrue("request visible to coordinator", mine != null);
        Await<Void> approved = new Await<>();
        sl.userRepository().approveStaff(coordinator, mine, approved);
        approved.get();
        User supervisor = signIn(teacherEmail, PASSWORD);
        assertEquals(Role.SUPERVISOR, supervisor.getRole());

        // ---- 2. a student group approved and assigned to the NEW supervisor ----
        sl.authRepository().signOut();
        Await<User> su = new Await<>();
        sl.authRepository().signUpStudent("Ayesha Meeting", email("stud"), PASSWORD, su);
        User student = su.get();
        Await<Group> g = new Await<>();
        sl.groupRepository().createGroup(student, "Meeting Test", g);
        String gid = g.get().getId();
        Await<Integer> v1 = new Await<>();
        sl.proposalRepository().submitRevision(student, gid, "Meeting Test", 1, new ProposalDraft("Smart Bus Tracker",
                "Mobile Applications", "Students miss university buses because timings change without notice.",
                "Live bus location and alerts", Arrays.asList("Java", "Firebase")), null, "p4-" + gid, v1);
        v1.get();
        User committee = signIn("committee@example.edu", DEV_PASSWORD);
        Await<Void> ok = new Await<>();
        sl.proposalRepository().review(committee, gid, 1, ReviewOutcome.APPROVED, "", "p4r-" + gid, ok);
        ok.get();
        Await<Void> assign = new Await<>();
        sl.allocationRepository().assign(gid, supervisor.getUid(), supervisor.getName(), assign);
        assign.get();                                           // works because approval created the load record

        // ---- 3. chat through the ChatOutbox producer–consumer thread ----
        User me = signIn(student.getEmail(), PASSWORD);
        CommunicationRepository comm = sl.communicationRepository();
        CountDownLatch delivered = new CountDownLatch(3);
        ChatOutbox outbox = new ChatOutbox(10, m -> comm.sendMessageBlocking(gid, me, m), new ChatOutbox.Listener() {
            @Override
            public void onPendingChanged(int pending) {
            }

            @Override
            public void onDelivered(ChatOutbox.Outgoing message) {
                delivered.countDown();
            }

            @Override
            public void onRetrying(ChatOutbox.Outgoing message, int attempt, long waitMillis) {
            }
        }, 500, 4000);
        outbox.start();
        outbox.enqueue("m-" + gid + "-1", "Salam sir");
        outbox.enqueue("m-" + gid + "-2", "ER diagram is ready");
        outbox.enqueue("m-" + gid + "-1", "Salam sir");       // same clientId again (a retry): no duplicate
        assertTrue(delivered.await(30, TimeUnit.SECONDS));
        outbox.stop();
        Await<List<ChatMessage>> msgs = new Await<>();
        Subscription ms = comm.observeMessages(gid, msgs);
        List<ChatMessage> chat = msgs.get();
        ms.cancel();
        assertEquals(2, chat.size());

        // ---- 4. supervisor schedules a meeting and opens QR attendance ----
        User sup = signIn(teacherEmail, PASSWORD);
        Await<String> sched = new Await<>();
        comm.scheduleMeeting(sup, gid, "Weekly sync", "ER diagram", System.currentTimeMillis() + 60_000L, 30, sched);
        String mid = sched.get();
        String token = QrTokenRotator.newToken();
        Await<Void> live = new Await<>();
        comm.publishQrToken(gid, mid, token, System.currentTimeMillis() + 45_000L, live);
        live.get();

        // ---- 5. student scans twice → one attendance record; a wrong token is refused ----
        User stud = signIn(student.getEmail(), PASSWORD);
        Await<Boolean> wrong = new Await<>();
        comm.checkIn(stud, new QrPayload(gid, mid, "WRONG-token-zzzzzzzz"), wrong);
        assertEquals(AppError.Kind.PERMISSION_DENIED, wrong.failure().getKind());
        Await<Boolean> first = new Await<>();
        comm.checkIn(stud, new QrPayload(gid, mid, token), first);
        assertTrue(first.get());
        Await<Boolean> again = new Await<>();
        comm.checkIn(stud, new QrPayload(gid, mid, token), again);
        assertFalse("repeat scan is not a new record", again.get());
        Await<List<AttendanceRecord>> att = new Await<>();
        Subscription as = comm.observeAttendance(gid, mid, att);
        assertEquals(1, att.get().size());
        as.cancel();

        // ---- 6. announcements: coordinator posts to staff; the student does not see it ----
        User coord = signIn("coordinator@example.edu", DEV_PASSWORD);
        String marker = "Staff meeting " + UUID.randomUUID().toString().substring(0, 6);
        Await<Void> post = new Await<>();
        comm.postAnnouncement(coord, marker, "Room 204 at 2 pm", Announcement.Audience.STAFF, post);
        post.get();
        User reader = signIn(student.getEmail(), PASSWORD);
        Await<List<Announcement>> seen = new Await<>();
        Subscription an = comm.observeAnnouncements(reader, seen);
        for (Announcement a : seen.get()) assertFalse("student must not see a staff notice", a.getTitle().equals(marker));
        an.cancel();
        sl.authRepository().signOut();
    }
}
