package com.fyporbit.app.data.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * How many groups a supervisor has. Firestore path: supervisorLoads/{supervisorUid}.
 * Created by a trusted admin; the cap (default 3) is departmental policy and cannot be changed
 * from the app. Immutable: assign/release return a NEW object, which keeps the logic testable.
 */
public final class SupervisorLoad {

    private final String supervisorUid;
    private final int cap;
    private final List<String> groupIds;

    public SupervisorLoad(String supervisorUid, int cap, List<String> groupIds) {
        this.supervisorUid = supervisorUid;
        this.cap = cap > 0 ? cap : Supervisor.DEFAULT_MAX_GROUPS;
        this.groupIds = new ArrayList<>(groupIds);
    }

    public static SupervisorLoad fromMap(String uid, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new SupervisorLoad(uid, r.integer("cap", Supervisor.DEFAULT_MAX_GROUPS), r.stringList("groupIds"));
    }

    public String getSupervisorUid() {
        return supervisorUid;
    }

    public int getCap() {
        return cap;
    }

    public int getAssignedCount() {
        return groupIds.size();
    }

    public List<String> getGroupIds() {
        return Collections.unmodifiableList(groupIds);
    }

    public int freeSlots() {
        return Math.max(0, cap - groupIds.size());
    }

    public boolean hasCapacity() {
        return groupIds.size() < cap;
    }

    public boolean supervises(String groupId) {
        return groupIds.contains(groupId);
    }

    /** New load with the group added. */
    public SupervisorLoad assign(String groupId) throws CapacityFullException {
        if (supervises(groupId)) return this;
        if (!hasCapacity()) throw new CapacityFullException(supervisorUid, cap);
        List<String> next = new ArrayList<>(groupIds);
        next.add(groupId);
        return new SupervisorLoad(supervisorUid, cap, next);
    }

    /** New load with the group removed (used when a group is reassigned to someone else). */
    public SupervisorLoad release(String groupId) {
        List<String> next = new ArrayList<>(groupIds);
        next.remove(groupId);
        return new SupervisorLoad(supervisorUid, cap, next);
    }

    public String describe() {
        return groupIds.size() + "/" + cap;
    }

    /** Thrown when the last slot is already taken. */
    public static class CapacityFullException extends Exception {
        public CapacityFullException(String supervisorUid, int cap) {
            super("This supervisor already has " + cap + " of " + cap + " groups.");
        }
    }
}
