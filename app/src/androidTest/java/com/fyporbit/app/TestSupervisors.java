package com.fyporbit.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.PendingStaff;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Makes a brand-new supervisor through the real staff portal (request → coordinator approves), so each
 * device test has a supervisor with 3 free slots and never depends on the seeded supervisors' load.
 * All data is fictional and lives only in the local emulator.
 */
final class TestSupervisors {

    static final String PASSWORD = "Orbit#Test2026";            // emulator-only fictional password
    private static final String DEV_PASSWORD = "Orbit#Dev2026";

    /** A supervisor created for one test. */
    static final class Made {
        final String uid;
        final String name;
        final String email;

        Made(String uid, String name, String email) {
            this.uid = uid;
            this.name = name;
            this.email = email;
        }
    }

    private TestSupervisors() {
    }

    static Made fresh(ServiceLocator sl, String expertise) throws InterruptedException {
        String email = "sup" + UUID.randomUUID().toString().substring(0, 8) + "@example.edu";
        String name = "Dr. Test Supervisor";
        sl.authRepository().signOut();
        Await<User> req = new Await<>();
        sl.authRepository().signUpStaff(name, email, PASSWORD, Role.SUPERVISOR, "Computer Science", "EMP-T",
                Collections.singletonList(expertise), req);
        User pending = req.get();

        sl.authRepository().signOut();
        Await<User> coordinatorIn = new Await<>();
        sl.authRepository().signIn("coordinator@example.edu", DEV_PASSWORD, coordinatorIn);
        User coordinator = coordinatorIn.get();
        Await<List<PendingStaff>> list = new Await<>();
        Subscription s = sl.userRepository().observePendingStaff(list);
        PendingStaff mine = null;
        for (PendingStaff p : list.get()) if (p.getEmail().equals(email)) mine = p;
        s.cancel();
        assertNotNull("staff request visible to the coordinator", mine);
        Await<Void> approved = new Await<>();
        sl.userRepository().approveStaff(coordinator, mine, approved);
        approved.get();
        sl.authRepository().signOut();

        Await<User> check = new Await<>();
        sl.authRepository().signIn(email, PASSWORD, check);
        assertEquals(Role.SUPERVISOR, check.get().getRole());
        sl.authRepository().signOut();
        return new Made(pending.getUid(), name, email);
    }
}
