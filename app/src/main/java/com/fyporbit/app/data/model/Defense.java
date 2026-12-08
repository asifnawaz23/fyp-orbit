package com.fyporbit.app.data.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * One group's final defense: defenses/{groupId} (one per group). Time, room and the evaluation panel.
 * The coordinator schedules it; panel members and the group can read it.
 */
public final class Defense {

    private final String groupId;
    private final String groupName;
    private final String projectTitle;
    private final String supervisorUid;
    private final long startsAtMillis;
    private final int durationMinutes;
    private final String room;
    private final List<String> panelUids;
    private final List<String> panelNames;
    private final List<String> slotKeys;

    public Defense(String groupId, String groupName, String projectTitle, String supervisorUid, long startsAtMillis,
                   int durationMinutes, String room, List<String> panelUids, List<String> panelNames,
                   List<String> slotKeys) {
        this.groupId = groupId;
        this.groupName = groupName;
        this.projectTitle = projectTitle;
        this.supervisorUid = supervisorUid == null ? "" : supervisorUid;
        this.startsAtMillis = startsAtMillis;
        this.durationMinutes = durationMinutes;
        this.room = room == null ? "" : room.trim();
        this.panelUids = panelUids == null ? new ArrayList<>() : new ArrayList<>(panelUids);
        this.panelNames = panelNames == null ? new ArrayList<>() : new ArrayList<>(panelNames);
        this.slotKeys = slotKeys == null ? new ArrayList<>() : new ArrayList<>(slotKeys);
    }

    public static Defense fromMap(String id, Map<String, Object> data) {
        MapReader m = new MapReader(data);
        return new Defense(id, m.string("groupName", ""), m.string("projectTitle", ""), m.string("supervisorUid", ""),
                m.millis("startsAt"), m.integer("durationMinutes", 60), m.string("room", ""),
                m.stringList("panelUids"), m.stringList("panelNames"), m.stringList("slotKeys"));
    }

    public long endsAtMillis() {
        return startsAtMillis + durationMinutes * 60_000L;
    }

    /** True when the two time ranges overlap (touching end-to-start is not an overlap). */
    public boolean overlaps(Defense other) {
        return startsAtMillis < other.endsAtMillis() && other.startsAtMillis < endsAtMillis();
    }

    public boolean isOnPanel(String uid) {
        return panelUids.contains(uid);
    }

    /** Panel member's name, or the uid when the name is unknown. */
    public String panelName(String uid) {
        int i = panelUids.indexOf(uid);
        return i >= 0 && i < panelNames.size() ? panelNames.get(i) : uid;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public String getProjectTitle() {
        return projectTitle;
    }

    public String getSupervisorUid() {
        return supervisorUid;
    }

    public long getStartsAtMillis() {
        return startsAtMillis;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public String getRoom() {
        return room;
    }

    public List<String> getPanelUids() {
        return Collections.unmodifiableList(panelUids);
    }

    public List<String> getPanelNames() {
        return Collections.unmodifiableList(panelNames);
    }

    public List<String> getSlotKeys() {
        return Collections.unmodifiableList(slotKeys);
    }
}
