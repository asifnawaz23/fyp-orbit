package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.User;

import java.util.List;

/** Student groups: create, join by invite code and live updates. */
public interface GroupRepository {

    /** Live: the student's group, or null while they have none. */
    Subscription observeMyGroup(String studentUid, Callback<Group> callback);

    /** Live: one group by id (committee, supervisor). */
    Subscription observeGroup(String groupId, Callback<Group> callback);

    /** Live: every group supervised by this supervisor. */
    Subscription observeSupervisedGroups(String supervisorUid, Callback<List<Group>> callback);

    /** Live: all groups (committee allocation). */
    Subscription observeAllGroups(Callback<List<Group>> callback);

    void createGroup(User student, String name, Callback<Group> callback);

    /** Idempotent: retrying after a lost response reports success instead of a duplicate. */
    void joinGroup(User student, String inviteCode, Callback<String> callback);

    /** A member (not the leader) leaves while the group is still forming. */
    void leaveGroup(User student, String groupId, Callback<Void> callback);

    /** The leader removes another member while the group is still forming. */
    void removeMember(User leader, String groupId, String memberUid, Callback<Void> callback);

    /** The leader hands leadership to another member. */
    void transferLeadership(User leader, String groupId, String newLeaderUid, Callback<Void> callback);
}
