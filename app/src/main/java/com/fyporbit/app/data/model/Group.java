package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A student project group. Firestore path: groups/{id}. Immutable snapshot. */
public final class Group {

    public static final int MAX_MEMBERS = 4;

    private final String id;
    private final String name;
    private final String leaderUid;
    private final List<String> memberUids;
    private final Map<String, String> memberNames;
    private final String inviteCode;
    @Nullable private final String supervisorUid;
    @Nullable private final String supervisorName;
    private final String stage;
    private final int maxMembers;

    public Group(String id, String name, String leaderUid, List<String> memberUids,
                 Map<String, String> memberNames, String inviteCode, @Nullable String supervisorUid,
                 @Nullable String supervisorName, String stage, int maxMembers) {
        this.id = id;
        this.name = name;
        this.leaderUid = leaderUid;
        this.memberUids = new ArrayList<>(memberUids);
        this.memberNames = new HashMap<>(memberNames);
        this.inviteCode = inviteCode;
        this.supervisorUid = supervisorUid;
        this.supervisorName = supervisorName;
        this.stage = stage;
        this.maxMembers = maxMembers > 0 ? maxMembers : MAX_MEMBERS;
    }

    public static Group fromMap(String id, Map<String, Object> data) {
        MapReader r = new MapReader(data);
        return new Group(id, r.string("name", "Unnamed group"), r.string("leaderUid", ""),
                r.stringList("memberUids"), r.stringMap("memberNames"), r.string("inviteCode", ""),
                r.stringOrNull("supervisorUid"), r.stringOrNull("supervisorName"),
                r.string("stage", "forming"), r.integer("maxMembers", MAX_MEMBERS));
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getLeaderUid() {
        return leaderUid;
    }

    public List<String> getMemberUids() {
        return Collections.unmodifiableList(memberUids);
    }

    public Map<String, String> getMemberNames() {
        return Collections.unmodifiableMap(memberNames);
    }

    public String getInviteCode() {
        return inviteCode;
    }

    @Nullable
    public String getSupervisorUid() {
        return supervisorUid;
    }

    @Nullable
    public String getSupervisorName() {
        return supervisorName;
    }

    public String getStage() {
        return stage;
    }

    public int getMaxMembers() {
        return maxMembers;
    }

    public boolean isMember(String uid) {
        return memberUids.contains(uid);
    }

    public boolean isLeader(String uid) {
        return leaderUid.equals(uid);
    }

    /** Departmental decision: only the leader submits and revises the group's proposal (also in firestore.rules). */
    public boolean canSubmitProposal(String uid) {
        return isLeader(uid);
    }

    public String getLeaderName() {
        String n = memberNames.get(leaderUid);
        return n == null || n.isEmpty() ? "the group leader" : n;
    }

    public boolean isFull() {
        return memberUids.size() >= maxMembers;
    }

    public boolean hasSupervisor() {
        return supervisorUid != null && !supervisorUid.isEmpty();
    }

    /** Member names in join order, leader marked. */
    public List<String> describeMembers() {
        List<String> out = new ArrayList<>();
        for (String uid : memberUids) {
            String n = memberNames.containsKey(uid) ? memberNames.get(uid) : "Member";
            out.add(isLeader(uid) ? n + " (leader)" : n);
        }
        return out;
    }
}
