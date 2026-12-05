package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.data.model.PendingStaff;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;

/** Reads and creates role profiles stored at Firestore users/{uid}. */
public interface UserRepository {

    void loadProfile(String uid, Callback<User> callback);

    void createStudentProfile(String uid, String name, String email, Callback<User> callback);

    void createStaffRequest(String uid, String name, String email, Role requestedRole, String department,
                            String staffId, java.util.List<String> expertise, Callback<User> callback);

    /** Coordinator: live list of staff requests waiting for a decision. */
    com.fyporbit.app.core.Subscription observePendingStaff(Callback<java.util.List<PendingStaff>> callback);

    /**
     * Coordinator approves: role becomes the requested role. A supervisor also gets a capacity record
     * (default cap 3) in the same batch, so allocation works immediately.
     */
    void approveStaff(User coordinator, PendingStaff request, Callback<Void> callback);

    void rejectStaff(User coordinator, PendingStaff request, Callback<Void> callback);

    /** Faculty / supervisor self-service. Rules forbid touching role, cap or assignments here. */
    void updateExpertise(String uid, java.util.List<String> expertise, boolean available, Callback<User> callback);
}
