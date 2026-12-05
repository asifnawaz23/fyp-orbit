package com.fyporbit.app.data.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ProposalModelTest {

    // ---------- state machine ----------
    @Test
    public void studentCanSubmitOnlyFirstTimeOrAfterChangeRequest() {
        assertTrue(ProposalStatus.NONE.canStudentSubmit());
        assertTrue(ProposalStatus.CHANGES_REQUESTED.canStudentSubmit());
        assertFalse(ProposalStatus.SUBMITTED.canStudentSubmit());   // duplicate tap while waiting
        assertFalse(ProposalStatus.APPROVED.canStudentSubmit());
        assertFalse(ProposalStatus.REJECTED.canStudentSubmit());
    }

    @Test
    public void committeeReviewsOnlySubmittedRevision() {
        for (ProposalStatus s : ProposalStatus.values()) {
            assertEquals(s == ProposalStatus.SUBMITTED, s.canCommitteeReview());
        }
    }

    @Test
    public void outcomesMapToStatuses() {
        assertEquals(ProposalStatus.APPROVED, ProposalStatus.after(ReviewOutcome.APPROVED));
        assertEquals(ProposalStatus.CHANGES_REQUESTED, ProposalStatus.after(ReviewOutcome.CHANGES_REQUESTED));
        assertEquals(ProposalStatus.REJECTED, ProposalStatus.after(ReviewOutcome.REJECTED));
        assertFalse(ReviewOutcome.APPROVED.requiresRemark());
        assertTrue(ReviewOutcome.CHANGES_REQUESTED.requiresRemark());
        assertTrue(ReviewOutcome.REJECTED.requiresRemark());
    }

    @Test
    public void unknownStoredStatusIsTreatedAsNone() {
        assertEquals(ProposalStatus.NONE, ProposalStatus.fromStoredValue("hacked"));
        assertEquals(ProposalStatus.NONE, ProposalStatus.fromStoredValue(null));
        assertEquals(ProposalStatus.CHANGES_REQUESTED, ProposalStatus.fromStoredValue("changes_requested"));
        assertNull(ReviewOutcome.fromStoredValue("maybe"));
    }

    // ---------- example flow: v1 → remark → v2 ----------
    @Test
    public void proposalParsesAndComputesNextRevision() {
        Map<String, Object> m = new HashMap<>();
        m.put("groupName", "Team Orbit");
        m.put("title", "Smart Attendance");
        m.put("domain", "Mobile Applications");
        m.put("status", "changes_requested");
        m.put("currentRevision", 1L);
        m.put("lastRemark", "Narrow the scope to one campus.");
        m.put("submittedAt", 1_700_000_000_000L);
        Proposal p = Proposal.fromMap("g1", m);
        assertEquals("g1", p.getGroupId());
        assertEquals(ProposalStatus.CHANGES_REQUESTED, p.getStatus());
        assertEquals(2, p.nextRevision());
        assertEquals("Narrow the scope to one campus.", p.getLastRemark());
        assertEquals(1_700_000_000_000L, p.getSubmittedAtMillis());
    }

    @Test
    public void revisionRoundTripsToDraftForRevising() {
        Map<String, Object> m = new HashMap<>();
        m.put("revision", 1L);
        m.put("title", "Smart Attendance");
        m.put("domain", "Mobile Applications");
        m.put("description", "QR based attendance for classes with analytics.");
        m.put("objectives", "Reduce proxy attendance.");
        m.put("technologies", Arrays.asList("Java", "Firebase"));
        m.put("storagePath", "groups/g1/proposals/1/abc.pdf");
        m.put("fileName", "proposal.pdf");
        ProposalRevision r = ProposalRevision.fromMap(m);
        assertTrue(r.hasPdf());
        ProposalDraft d = r.toDraft();
        assertEquals("Smart Attendance", d.getTitle());
        assertEquals("Java, Firebase", d.technologiesAsText());
    }

    // ---------- supervisor capacity (default cap 3) ----------
    @Test
    public void capacityAllowsUpToCapThenRefuses() throws Exception {
        SupervisorLoad load = new SupervisorLoad("sup1", 3, Collections.emptyList());
        load = load.assign("g1").assign("g2").assign("g3");
        assertEquals("3/3", load.describe());
        assertFalse(load.hasCapacity());
        try {
            load.assign("g4");
            fail("4th group must be refused");
        } catch (SupervisorLoad.CapacityFullException expected) {
            assertEquals(3, load.getAssignedCount());
        }
    }

    @Test
    public void assigningSameGroupTwiceIsIdempotent() throws Exception {
        SupervisorLoad load = new SupervisorLoad("sup1", 3, Collections.singletonList("g1"));
        assertSame(load, load.assign("g1"));
        assertEquals(1, load.getAssignedCount());
    }

    @Test
    public void releaseFreesASlotForReassignment() throws Exception {
        SupervisorLoad full = new SupervisorLoad("sup1", 3, Arrays.asList("g1", "g2", "g3"));
        SupervisorLoad released = full.release("g2");
        assertEquals(Arrays.asList("g1", "g3"), released.getGroupIds());
        assertEquals(1, released.freeSlots());
        assertEquals(3, released.assign("g9").getAssignedCount());
        assertEquals(3, full.getAssignedCount()); // original unchanged (immutable)
    }

    @Test
    public void invalidCapFallsBackToDepartmentDefault() {
        assertEquals(Supervisor.DEFAULT_MAX_GROUPS, new SupervisorLoad("s", 0, new ArrayList<>()).getCap());
    }

    @Test
    public void supervisorOptionSelectableOnlyWhenAvailableAndNotFull() {
        SupervisorLoad free = new SupervisorLoad("s", 3, Collections.singletonList("g1"));
        SupervisorLoad full = new SupervisorLoad("s", 1, Collections.singletonList("g1"));
        List<String> exp = Collections.singletonList("AI");
        assertTrue(new SupervisorOption("s", "Dr. X", exp, true, free).canTakeGroup());
        assertFalse(new SupervisorOption("s", "Dr. X", exp, false, free).canTakeGroup());
        assertFalse(new SupervisorOption("s", "Dr. X", exp, true, full).canTakeGroup());
    }

    // ---------- groups ----------
    @Test
    public void groupMembershipAndCapacity() {
        Map<String, Object> m = new HashMap<>();
        m.put("name", "Team Orbit");
        m.put("leaderUid", "alice");
        m.put("memberUids", Arrays.asList("alice", "bob"));
        Map<String, Object> names = new HashMap<>();
        names.put("alice", "Ayesha Khan");
        names.put("bob", "Bilal Ahmed");
        m.put("memberNames", names);
        m.put("inviteCode", "ABC234");
        Group g = Group.fromMap("g1", m);
        assertTrue(g.isMember("bob"));
        assertFalse(g.isMember("carol"));
        assertFalse(g.isFull());
        assertFalse(g.hasSupervisor());
        assertEquals(Arrays.asList("Ayesha Khan (leader)", "Bilal Ahmed"), g.describeMembers());
    }
}
