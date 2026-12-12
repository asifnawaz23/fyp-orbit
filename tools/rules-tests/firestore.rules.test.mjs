// FYP Orbit security rules tests (Firestore + Storage), run on the local emulators.
//   cd tools/rules-tests && npm install && npm test
// All accounts and records are fictional.
import { readFileSync } from 'node:fs';
import { test, before, after, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import {
  initializeTestEnvironment, assertSucceeds, assertFails,
} from '@firebase/rules-unit-testing';
import {
  doc, getDoc, setDoc, updateDoc, writeBatch, runTransaction, serverTimestamp, collection, query, where, getDocs, arrayUnion, deleteDoc, Timestamp, deleteField, Bytes,
} from 'firebase/firestore';
import { ref, uploadBytes, getBytes } from 'firebase/storage';

let env;
// The tests use their OWN emulator instance (firebase.rules-tests.json at the project root: ports 8180/9299, project
// demo-fyp-orbit-rules) because clearFirestore() runs before every test.
const hostPort = (value, fallback) => {
  const [host, port] = (value || fallback).split(':');
  return { host, port: Number(port) };
};

before(async () => {
  env = await initializeTestEnvironment({
    // Separate emulator project: clearFirestore() before each test must never wipe the app's own
    // development data (seeded accounts, archive, users signed up live) in project demo-fyp-orbit.
    projectId: 'demo-fyp-orbit-rules',
    firestore: { rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8'), ...hostPort(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8180') },
    storage: { rules: readFileSync(new URL('../../storage.rules', import.meta.url), 'utf8'), ...hostPort(process.env.FIREBASE_STORAGE_EMULATOR_HOST, '127.0.0.1:9299') },
  });
});
after(async () => env.cleanup());
beforeEach(async () => {
  await env.clearFirestore();
  await env.clearStorage();
  await seedPeople();
});

// ---------- fixtures ----------
const PEOPLE = {
  alice: { role: 'student', name: 'Ayesha Khan' },
  bob: { role: 'student', name: 'Bilal Ahmed' },
  carol: { role: 'student', name: 'Chand Bibi' },
  dan: { role: 'student', name: 'Danish Ali' },
  comm: { role: 'committee', name: 'Dr. Sara Malik' },
  comm2: { role: 'committee', name: 'Dr. Imran Shah' },
  sup1: { role: 'supervisor', name: 'Dr. Usman Tariq' },
  sup2: { role: 'supervisor', name: 'Ms. Hina Raza' },
  coord: { role: 'coordinator', name: 'Dr. Nadia Hussain' },
};

async function seedPeople() {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    for (const [id, p] of Object.entries(PEOPLE)) {
      await setDoc(doc(db, `users/${id}`), { ...p, email: `${id}@example.edu`, active: true, createdAt: new Date() });
    }
    await setDoc(doc(db, 'supervisorLoads/sup1'), { supervisorUid: 'sup1', cap: 3, assignedCount: 0, groupIds: [] });
    await setDoc(doc(db, 'supervisorLoads/sup2'), { supervisorUid: 'sup2', cap: 3, assignedCount: 0, groupIds: [] });
  });
}

const as = (id) => env.authenticatedContext(id, { email: `${id}@example.edu` }).firestore();
const storageAs = (id) => env.authenticatedContext(id, { email: `${id}@example.edu` }).storage();

function createGroupBatch(db, leader, gid, code) {
  const b = writeBatch(db);
  b.set(doc(db, `groups/${gid}`), {
    name: 'Team Orbit', leaderUid: leader, memberUids: [leader], memberNames: { [leader]: PEOPLE[leader].name },
    inviteCode: code, supervisorUid: null, supervisorName: null, stage: 'forming', maxMembers: 4,
    createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
  });
  b.set(doc(db, `invites/${code}`), { groupId: gid, createdBy: leader, active: true, createdAt: serverTimestamp() });
  b.update(doc(db, `users/${leader}`), { groupId: gid });
  return b.commit();
}

// Mirrors FirestoreGroupRepository.joinGroup(): a non-member cannot read the group, so the join is a
// blind batch using arrayUnion; the rules check the resulting list is exactly old + me.
async function joinBatch(db, me, code, asName = me, gidOverride = null) {
  const inv = await getDoc(doc(db, `invites/${code}`));
  const gid = gidOverride || inv.data().groupId;
  const b = writeBatch(db);
  b.update(doc(db, `groups/${gid}`), {
    memberUids: arrayUnion(asName),
    [`memberNames.${asName}`]: PEOPLE[asName].name,
    lastJoinCode: code, updatedAt: serverTimestamp(),
  });
  b.update(doc(db, `users/${me}`), { groupId: gid });
  return b.commit();
}

const revisionFields = (n, me, extra = {}) => ({
  revision: n, title: `Smart Attendance v${n}`, domain: 'Mobile Applications',
  description: 'QR based attendance system for university classes with analytics.',
  objectives: 'Reduce proxy attendance and save time.', technologies: ['Java', 'Firebase'],
  storagePath: null, fileName: null, fileSize: 0, authorUid: me, authorName: PEOPLE[me].name,
  requestId: `req-${n}`, createdAt: serverTimestamp(), ...extra,
});

function submitFirst(db, me, gid, extra = {}) {
  const b = writeBatch(db);
  b.set(doc(db, `proposals/${gid}/revisions/1`), revisionFields(1, me, extra));
  b.set(doc(db, `proposals/${gid}`), {
    groupId: gid, groupName: 'Team Orbit', title: 'Smart Attendance v1', domain: 'Mobile Applications',
    status: 'submitted', currentRevision: 1, submittedAt: serverTimestamp(), updatedAt: serverTimestamp(),
    lastRequestId: 'req-1',
  });
  return b.commit();
}

function resubmit(db, me, gid, n) {
  const b = writeBatch(db);
  b.set(doc(db, `proposals/${gid}/revisions/${n}`), revisionFields(n, me));
  b.update(doc(db, `proposals/${gid}`), {
    title: `Smart Attendance v${n}`, domain: 'Mobile Applications', status: 'submitted', currentRevision: n,
    submittedAt: serverTimestamp(), updatedAt: serverTimestamp(), lastRequestId: `req-${n}`,
  });
  return b.commit();
}

function review(db, reviewer, gid, revision, outcome, remark, reviewId) {
  const b = writeBatch(db);
  b.set(doc(db, `proposals/${gid}/reviews/${reviewId}`), {
    revision, reviewerUid: reviewer, reviewerName: PEOPLE[reviewer].name, outcome, remark, createdAt: serverTimestamp(),
  });
  b.update(doc(db, `proposals/${gid}`), {
    status: outcome, lastRemark: remark, lastReviewerName: PEOPLE[reviewer].name, lastReviewId: reviewId,
    reviewedRevision: revision, updatedAt: serverTimestamp(),
  });
  return b.commit();
}

// Mirrors FirestoreAllocationRepository.assign(): one transaction for group + old load + new load.
function assignTx(db, gid, supId) {
  return runTransaction(db, async (tx) => {
    const gRef = doc(db, `groups/${gid}`);
    const g = (await tx.get(gRef)).data();
    const newRef = doc(db, `supervisorLoads/${supId}`);
    const nl = (await tx.get(newRef)).data();
    const oldId = g.supervisorUid;
    const ol = oldId && oldId !== supId ? (await tx.get(doc(db, `supervisorLoads/${oldId}`))).data() : null;
    if (nl.groupIds.length >= nl.cap) throw new Error('CAPACITY');
    tx.update(gRef, { supervisorUid: supId, supervisorName: PEOPLE[supId].name, stage: 'assigned', updatedAt: serverTimestamp() });
    const ids = [...nl.groupIds, gid];
    tx.update(newRef, { groupIds: ids, assignedCount: ids.length, lastGroupId: gid, updatedAt: serverTimestamp() });
    if (ol) {
      const left = ol.groupIds.filter((x) => x !== gid);
      tx.update(doc(db, `supervisorLoads/${oldId}`), { groupIds: left, assignedCount: left.length, lastGroupId: gid, updatedAt: serverTimestamp() });
    }
  });
}

async function approvedGroup(gid, leader) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `groups/${gid}`), {
      name: `Group ${gid}`, leaderUid: leader, memberUids: [leader], memberNames: { [leader]: PEOPLE[leader].name },
      inviteCode: 'ZZZZZZ', supervisorUid: null, supervisorName: null, stage: 'forming', maxMembers: 4,
    });
    await setDoc(doc(db, `users/${leader}`), { ...PEOPLE[leader], email: `${leader}@example.edu`, active: true, groupId: gid });
    await setDoc(doc(db, `proposals/${gid}`), { groupId: gid, status: 'approved', currentRevision: 1, title: 't' });
  });
}

// ================= P1: profiles =================
test('P1 student can create own student profile', async () => {
  const db = env.authenticatedContext('newbie', { email: 'newbie@example.edu' }).firestore();
  await assertSucceeds(setDoc(doc(db, 'users/newbie'), {
    role: 'student', name: 'New Student', email: 'newbie@example.edu', skills: [], active: true, createdAt: serverTimestamp(),
  }));
});

test('P1 student cannot self-assign committee role', async () => {
  const db = env.authenticatedContext('newbie', { email: 'newbie@example.edu' }).firestore();
  await assertFails(setDoc(doc(db, 'users/newbie'), {
    role: 'committee', name: 'New Student', email: 'newbie@example.edu', skills: [], active: true, createdAt: serverTimestamp(),
  }));
});

test('P1 cannot escalate role or set groupId freely', async () => {
  await assertFails(updateDoc(doc(as('alice'), 'users/alice'), { role: 'coordinator' }));
  await assertFails(updateDoc(doc(as('alice'), 'users/alice'), { groupId: 'someone-elses-group' }));
  await assertSucceeds(updateDoc(doc(as('alice'), 'users/alice'), { name: 'Ayesha K.' }));
});

test('P1 students cannot read other profiles; committee can', async () => {
  await assertFails(getDoc(doc(as('alice'), 'users/bob')));
  await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'users/bob')));
  await assertSucceeds(getDoc(doc(as('comm'), 'users/bob')));
});

// ================= P2: groups =================
test('P2 student creates a group with invite; second group refused', async () => {
  await assertSucceeds(createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234'));
  await assertFails(createGroupBatch(as('alice'), 'alice', 'g2', 'XYZ234'));
});

test('P2 join with valid code adds one membership; retry/second group refused', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  await assertSucceeds(joinBatch(as('bob'), 'bob', 'ABC234'));
  const g = (await getDoc(doc(as('bob'), 'groups/g1'))).data();
  assert.deepEqual(g.memberUids, ['alice', 'bob']);
  await assertFails(joinBatch(as('bob'), 'bob', 'ABC234')); // retry: already a member, no duplicate entry
});

test('P2 cannot add another student, or join with a code of a different group', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  await createGroupBatch(as('carol'), 'carol', 'g2', 'CDE234');
  // bob tries to push dan into g1 (dan's profile would not change, so the rules refuse)
  await assertFails(joinBatch(as('bob'), 'bob', 'ABC234', 'dan'));
  // bob uses g2's code to enter g1
  await assertFails(joinBatch(as('bob'), 'bob', 'CDE234', 'bob', 'g1'));
  // a full group (4 members) refuses a 5th
  await joinBatch(as('bob'), 'bob', 'ABC234');
  await joinBatch(as('dan'), 'dan', 'ABC234');
  await env.withSecurityRulesDisabled(async (ctx) => {
    await updateDoc(doc(ctx.firestore(), 'groups/g1'), { memberUids: ['alice', 'bob', 'dan', 'eve'] });
    await setDoc(doc(ctx.firestore(), 'users/frank'), { role: 'student', name: 'Farah Naz', email: 'frank@example.edu', active: true });
  });
  PEOPLE.frank = { role: 'student', name: 'Farah Naz' };
  await assertFails(joinBatch(as('frank'), 'frank', 'ABC234'));
});

test('P2 invites cannot be listed (no code guessing)', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  await assertFails(getDocs(collection(as('bob'), 'invites')));
  await assertSucceeds(getDoc(doc(as('bob'), 'invites/ABC234')));
});

// ================= P2: proposal revisions and review =================
test('P2 full flow: v1 → changes requested → v2 → approved; both revisions persist', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  await assertSucceeds(submitFirst(as('alice'), 'alice', 'g1'));
  // duplicate tap: another submission while waiting for review is refused
  await assertFails(resubmit(as('alice'), 'alice', 'g1', 2));
  await assertSucceeds(review(as('comm'), 'comm', 'g1', 1, 'changes_requested', 'Narrow the scope to one campus.', 'r1'));
  await assertSucceeds(resubmit(as('alice'), 'alice', 'g1', 2));
  // stale decision on revision 1 after v2 arrived is refused
  await assertFails(review(as('comm2'), 'comm2', 'g1', 1, 'approved', '', 'r-stale'));
  await assertSucceeds(review(as('comm'), 'comm', 'g1', 2, 'approved', '', 'r2'));

  const db = as('alice');
  assert.equal((await getDoc(doc(db, 'proposals/g1'))).data().status, 'approved');
  assert.ok((await getDoc(doc(db, 'proposals/g1/revisions/1'))).exists());
  assert.ok((await getDoc(doc(db, 'proposals/g1/revisions/2'))).exists());
  assert.equal((await getDoc(doc(db, 'proposals/g1/reviews/r1'))).data().revision, 1);
});

test('P2 leader-only: a member who is not the leader cannot submit, revise or upload the proposal PDF', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  await assertSucceeds(joinBatch(as('bob'), 'bob', 'ABC234'));
  await assertFails(submitFirst(as('bob'), 'bob', 'g1'));                                   // member, not leader
  await assertFails(uploadBytes(ref(storageAs('bob'), 'groups/g1/proposals/1/req-9.pdf'), PDF, { contentType: 'application/pdf' }));
  await assertSucceeds(submitFirst(as('alice'), 'alice', 'g1'));                            // the leader
  await assertSucceeds(review(as('comm'), 'comm', 'g1', 1, 'changes_requested', 'Narrow the scope.', 'r1'));
  await assertFails(resubmit(as('bob'), 'bob', 'g1', 2));
  await assertSucceeds(resubmit(as('alice'), 'alice', 'g1', 2));
  assert.ok((await getDoc(doc(as('bob'), 'proposals/g1/revisions/2'))).exists());          // members still read it
});

test('P2 revisions are immutable and skipping numbers is refused', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  await submitFirst(as('alice'), 'alice', 'g1');
  await assertFails(updateDoc(doc(as('alice'), 'proposals/g1/revisions/1'), { title: 'Rewritten history' }));
  await review(as('comm'), 'comm', 'g1', 1, 'changes_requested', 'Fix it', 'r1');
  await assertFails(resubmit(as('alice'), 'alice', 'g1', 3));
});

test('P2 student cannot approve own proposal; changes need a remark', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  await submitFirst(as('alice'), 'alice', 'g1');
  await assertFails(review(as('alice'), 'alice', 'g1', 1, 'approved', '', 'self'));
  await assertFails(review(as('comm'), 'comm', 'g1', 1, 'changes_requested', '', 'empty'));
});

test('P2 unrelated student cannot read group, proposal or revisions', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  await submitFirst(as('alice'), 'alice', 'g1');
  const db = as('carol');
  await assertFails(getDoc(doc(db, 'groups/g1')));
  await assertFails(getDoc(doc(db, 'proposals/g1')));
  await assertFails(getDoc(doc(db, 'proposals/g1/revisions/1')));
  await assertFails(getDocs(collection(db, 'proposals')));
});

// ================= P2: supervisor assignment =================
test('P2 committee assigns approved group; load updated atomically', async () => {
  await approvedGroup('g1', 'alice');
  await assertSucceeds(assignTx(as('comm'), 'g1', 'sup1'));
  const load = (await getDoc(doc(as('comm'), 'supervisorLoads/sup1'))).data();
  assert.deepEqual(load.groupIds, ['g1']);
  assert.equal(load.assignedCount, 1);
  await assertSucceeds(getDocs(query(collection(as('sup1'), 'groups'), where('supervisorUid', '==', 'sup1'))));
});

test('P2 student cannot assign; unapproved group cannot be assigned', async () => {
  await approvedGroup('g1', 'alice');
  await assertFails(assignTx(as('alice'), 'g1', 'sup1'));
  await env.withSecurityRulesDisabled(async (ctx) => {
    await updateDoc(doc(ctx.firestore(), 'proposals/g1'), { status: 'submitted' });
  });
  await assertFails(assignTx(as('comm'), 'g1', 'sup1'));
});

test('P2 cap is enforced by rules even if the app skips its own check', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await updateDoc(doc(ctx.firestore(), 'supervisorLoads/sup1'), { groupIds: ['x1', 'x2', 'x3'], assignedCount: 3 });
  });
  await approvedGroup('g1', 'alice');
  const db = as('comm');
  const b = writeBatch(db); // malicious client: no capacity check
  b.update(doc(db, 'groups/g1'), { supervisorUid: 'sup1', supervisorName: 'x', stage: 'assigned', updatedAt: serverTimestamp() });
  b.update(doc(db, 'supervisorLoads/sup1'), { groupIds: ['x1', 'x2', 'x3', 'g1'], assignedCount: 4, lastGroupId: 'g1', updatedAt: serverTimestamp() });
  await assertFails(b.commit());
  // and a load that lies about its count is refused too
  await approvedGroup('g2', 'bob');
  const b2 = writeBatch(db);
  b2.update(doc(db, 'groups/g2'), { supervisorUid: 'sup2', supervisorName: 'x', stage: 'assigned', updatedAt: serverTimestamp() });
  b2.update(doc(db, 'supervisorLoads/sup2'), { groupIds: ['g2'], assignedCount: 0, lastGroupId: 'g2', updatedAt: serverTimestamp() });
  await assertFails(b2.commit());
});

test('P2 two committee members race for the LAST slot: exactly one wins', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await updateDoc(doc(ctx.firestore(), 'supervisorLoads/sup1'), { groupIds: ['x1', 'x2'], assignedCount: 2 });
  });
  await approvedGroup('g1', 'alice');
  await approvedGroup('g2', 'bob');
  const results = await Promise.allSettled([assignTx(as('comm'), 'g1', 'sup1'), assignTx(as('comm2'), 'g2', 'sup1')]);
  const wins = results.filter((r) => r.status === 'fulfilled').length;
  assert.equal(wins, 1, JSON.stringify(results.map((r) => r.status)));
  const load = (await getDoc(doc(as('comm'), 'supervisorLoads/sup1'))).data();
  assert.equal(load.groupIds.length, 3);
  assert.equal(load.assignedCount, 3);
});

test('P2 reassignment: old supervisor loses access, new one gains it, both loads reconcile', async () => {
  await approvedGroup('g1', 'alice');
  await assignTx(as('comm'), 'g1', 'sup1');
  await assertSucceeds(getDoc(doc(as('sup1'), 'proposals/g1')));
  await assertSucceeds(assignTx(as('comm'), 'g1', 'sup2'));
  await assertFails(getDoc(doc(as('sup1'), 'groups/g1')));
  await assertFails(getDoc(doc(as('sup1'), 'proposals/g1')));
  await assertSucceeds(getDoc(doc(as('sup2'), 'proposals/g1')));
  const l1 = (await getDoc(doc(as('comm'), 'supervisorLoads/sup1'))).data();
  const l2 = (await getDoc(doc(as('comm'), 'supervisorLoads/sup2'))).data();
  assert.deepEqual([l1.assignedCount, l2.assignedCount], [0, 1]);
});

// ================= P2: Storage PDFs =================
const PDF = new Uint8Array([0x25, 0x50, 0x44, 0x46, 0x2d, 0x31, 0x2e, 0x34]); // "%PDF-1.4"

test('P2 storage: member uploads a PDF; non-PDF and outsiders refused; committee reads', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  const path = 'groups/g1/proposals/1/req-1.pdf';
  await assertSucceeds(uploadBytes(ref(storageAs('alice'), path), PDF, { contentType: 'application/pdf' }));
  await assertFails(uploadBytes(ref(storageAs('alice'), 'groups/g1/proposals/1/req-2.pdf'), PDF, { contentType: 'image/png' }));
  await assertFails(uploadBytes(ref(storageAs('carol'), 'groups/g1/proposals/1/req-3.pdf'), PDF, { contentType: 'application/pdf' }));
  await assertFails(getBytes(ref(storageAs('carol'), path)));
  await assertSucceeds(getBytes(ref(storageAs('comm'), path)));
});

test('P2 storage: file is frozen once its revision is submitted', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  const path = 'groups/g1/proposals/1/req-1.pdf';
  await uploadBytes(ref(storageAs('alice'), path), PDF, { contentType: 'application/pdf' });
  await assertSucceeds(submitFirst(as('alice'), 'alice', 'g1', { storagePath: path, fileName: 'p.pdf', fileSize: 8 }));
  await assertFails(uploadBytes(ref(storageAs('alice'), path), PDF, { contentType: 'application/pdf' }));
});

// ================= P3: workspace (tasks, milestones, weekly remarks, evidence) =================

async function workspaceGroup(gid = 'w1') {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `groups/${gid}`), {
      name: 'Team Orbit', leaderUid: 'alice', memberUids: ['alice', 'bob'],
      memberNames: { alice: 'Ayesha Khan', bob: 'Bilal Ahmed' }, inviteCode: 'ZZZZZZ',
      supervisorUid: 'sup1', supervisorName: 'Dr. Usman Tariq', stage: 'assigned', maxMembers: 4,
    });
  });
}

const newTask = (by, assignee, extra = {}) => ({
  title: 'Design database', description: 'ER diagram and Firestore paths', assigneeUid: assignee,
  assigneeName: PEOPLE[assignee].name, dueAt: Timestamp.fromMillis(Date.now() + 86400000), status: 'open',
  evidencePath: null, evidenceName: null, evidenceNote: null, createdBy: by, createdByName: PEOPLE[by].name,
  reviewedBy: null, reviewerName: null, reviewRemark: null, reviewedAt: null,
  createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...extra,
});

const move = (db, gid, tid, status, extra = {}) =>
  updateDoc(doc(db, `groups/${gid}/tasks/${tid}`), { status, updatedAt: serverTimestamp(), ...extra });

const reviewTask = (db, gid, tid, status, remark, by = 'sup1') =>
  updateDoc(doc(db, `groups/${gid}/tasks/${tid}`), {
    status, reviewedBy: by, reviewerName: PEOPLE[by].name, reviewRemark: remark,
    reviewedAt: serverTimestamp(), updatedAt: serverTimestamp(),
  });

test('P3 member creates a task for a member; outsiders and foreign assignees refused', async () => {
  await workspaceGroup();
  await assertSucceeds(setDoc(doc(as('alice'), 'groups/w1/tasks/t1'), newTask('alice', 'bob')));
  await assertSucceeds(setDoc(doc(as('sup1'), 'groups/w1/tasks/t2'), newTask('sup1', 'alice')));
  await assertFails(setDoc(doc(as('carol'), 'groups/w1/tasks/t3'), newTask('carol', 'alice')));
  await assertFails(setDoc(doc(as('alice'), 'groups/w1/tasks/t4'), newTask('alice', 'carol')));
  await assertFails(setDoc(doc(as('alice'), 'groups/w1/tasks/t5'), newTask('alice', 'bob', { status: 'approved' })));
});

test('P3 full task cycle; student cannot approve; changes need a remark; submit needs evidence', async () => {
  await workspaceGroup();
  const a = as('alice');
  await setDoc(doc(a, 'groups/w1/tasks/t1'), newTask('alice', 'alice'));
  await assertFails(move(a, 'w1', 't1', 'approved'));
  await assertSucceeds(move(a, 'w1', 't1', 'in_progress'));
  await assertFails(move(a, 'w1', 't1', 'submitted')); // no note and no file
  await assertSucceeds(move(a, 'w1', 't1', 'submitted', { evidenceNote: 'Diagram in the shared drive v1' }));
  await assertFails(reviewTask(as('alice'), 'w1', 't1', 'approved', '', 'alice'));
  await assertFails(reviewTask(as('sup1'), 'w1', 't1', 'needs_changes', ''));
  await assertSucceeds(reviewTask(as('sup1'), 'w1', 't1', 'needs_changes', 'Add indexes'));
  await assertSucceeds(move(a, 'w1', 't1', 'submitted', { evidenceNote: 'Indexes added' }));
  await assertSucceeds(reviewTask(as('sup1'), 'w1', 't1', 'approved', ''));
  await assertFails(move(a, 'w1', 't1', 'in_progress')); // approved is final
  await assertFails(deleteDoc(doc(a, 'groups/w1/tasks/t1')));
});

test('P3 acceptance data: 2 approved of 5 tasks reads back as 40%', async () => {
  await workspaceGroup();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const statuses = ['approved', 'approved', 'submitted', 'in_progress', 'open'];
    for (let i = 0; i < statuses.length; i++) {
      await setDoc(doc(db, `groups/w1/tasks/k${i}`), { ...newTask('alice', 'alice'), status: statuses[i], createdAt: new Date(), updatedAt: new Date() });
    }
  });
  const snap = await getDocs(collection(as('sup1'), 'groups/w1/tasks'));
  const approved = snap.docs.filter((d) => d.data().status === 'approved').length;
  assert.equal(Math.round((approved * 100) / snap.size), 40);
});

test('P3 unrelated student and old supervisor cannot read tasks', async () => {
  await workspaceGroup();
  await setDoc(doc(as('alice'), 'groups/w1/tasks/t1'), newTask('alice', 'bob'));
  await assertFails(getDocs(collection(as('carol'), 'groups/w1/tasks')));
  await assertFails(getDoc(doc(as('sup2'), 'groups/w1/tasks/t1')));
  await assertSucceeds(getDocs(collection(as('sup1'), 'groups/w1/tasks')));
  await assertSucceeds(getDocs(collection(as('comm'), 'groups/w1/tasks')));
});

test('P3 milestones: supervisor only; students read', async () => {
  await workspaceGroup();
  const m = { title: 'Requirements done', dueAt: Timestamp.fromMillis(Date.now() + 7 * 86400000), status: 'pending',
    completedAt: null, createdAt: serverTimestamp() };
  await assertFails(setDoc(doc(as('alice'), 'groups/w1/milestones/m1'), { ...m, createdBy: 'alice' }));
  await assertSucceeds(setDoc(doc(as('sup1'), 'groups/w1/milestones/m1'), { ...m, createdBy: 'sup1' }));
  await assertSucceeds(updateDoc(doc(as('sup1'), 'groups/w1/milestones/m1'), { status: 'done', completedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as('alice'), 'groups/w1/milestones/m1'), { status: 'pending', completedAt: null }));
  await assertSucceeds(getDoc(doc(as('bob'), 'groups/w1/milestones/m1')));
});

test('P3 weekly remarks: supervisor writes once, students read, nobody edits', async () => {
  await workspaceGroup();
  const r = { week: '2026-W49', text: 'Good progress; finish the ER diagram.', authorName: 'Dr. Usman Tariq', createdAt: serverTimestamp() };
  await assertFails(setDoc(doc(as('alice'), 'groups/w1/remarks/r1'), { ...r, authorUid: 'alice' }));
  await assertSucceeds(setDoc(doc(as('sup1'), 'groups/w1/remarks/r1'), { ...r, authorUid: 'sup1' }));
  await assertFails(updateDoc(doc(as('sup1'), 'groups/w1/remarks/r1'), { text: 'changed' }));
  await assertSucceeds(getDoc(doc(as('alice'), 'groups/w1/remarks/r1')));
});

test('P3 storage evidence: member uploads image/PDF; other types, outsiders and approved tasks refused', async () => {
  await workspaceGroup();
  await setDoc(doc(as('alice'), 'groups/w1/tasks/t1'), newTask('alice', 'alice'));
  const PNG = new Uint8Array([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
  await assertSucceeds(uploadBytes(ref(storageAs('alice'), 'groups/w1/tasks/t1/e1.png'), PNG, { contentType: 'image/png' }));
  await assertFails(uploadBytes(ref(storageAs('alice'), 'groups/w1/tasks/t1/e2.pdf'), PNG, { contentType: 'application/zip' }));
  await assertFails(uploadBytes(ref(storageAs('carol'), 'groups/w1/tasks/t1/e3.png'), PNG, { contentType: 'image/png' }));
  await assertSucceeds(getBytes(ref(storageAs('sup1'), 'groups/w1/tasks/t1/e1.png')));
  await env.withSecurityRulesDisabled(async (ctx) => {
    await updateDoc(doc(ctx.firestore(), 'groups/w1/tasks/t1'), { status: 'approved' });
  });
  await assertFails(uploadBytes(ref(storageAs('alice'), 'groups/w1/tasks/t1/e4.png'), PNG, { contentType: 'image/png' }));
});

// ================= Staff portal: teacher registration + coordinator approval =================
const staffRequest = (email, extra = {}) => ({
  role: 'pending', requestedRole: 'supervisor', status: 'pending', name: 'Dr. New Teacher', email,
  department: 'Computer Science', staffId: 'EMP-204', expertise: ['AI'], active: true,
  createdAt: serverTimestamp(), ...extra,
});
const teacherDb = () => env.authenticatedContext('teach', { email: 'teach@example.edu' }).firestore();

async function pendingTeacher(extra = {}) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'users/teach'), { ...staffRequest('teach@example.edu'), createdAt: new Date(), ...extra });
  });
}

function approve(db, uid, role, withLoad) {
  const b = writeBatch(db);
  b.update(doc(db, `users/${uid}`), { role, status: 'approved', active: true, reviewedBy: 'coord', reviewedAt: serverTimestamp() });
  if (withLoad) {
    b.set(doc(db, `supervisorLoads/${uid}`), { supervisorUid: uid, cap: 3, assignedCount: 0, groupIds: [], createdAt: serverTimestamp() });
  }
  return b.commit();
}

test('STAFF teacher can only request access, never self-assign a staff role', async () => {
  await assertSucceeds(setDoc(doc(teacherDb(), 'users/teach'), staffRequest('teach@example.edu')));
  await env.clearFirestore();
  await seedPeople();
  await assertFails(setDoc(doc(teacherDb(), 'users/teach'), { ...staffRequest('teach@example.edu'), role: 'supervisor' }));
  await assertFails(setDoc(doc(teacherDb(), 'users/teach'), staffRequest('teach@example.edu', { requestedRole: 'coordinator' })));
  await assertFails(setDoc(doc(teacherDb(), 'users/teach'), staffRequest('teach@example.edu', { status: 'approved' })));
});

test('STAFF pending teacher cannot promote themself and has no data access', async () => {
  await pendingTeacher();
  await assertFails(updateDoc(doc(teacherDb(), 'users/teach'), { role: 'supervisor' }));
  await assertFails(getDocs(collection(teacherDb(), 'proposals')));
  await assertFails(getDocs(collection(teacherDb(), 'users')));
});

test('STAFF coordinator approves exactly the requested role; supervisor needs a fresh load record', async () => {
  await pendingTeacher();
  const c = as('coord');
  await assertFails(approve(c, 'teach', 'committee', false));   // not the requested role
  await assertFails(approve(c, 'teach', 'supervisor', false));  // supervisor without capacity record
  await assertFails(approve(as('comm'), 'teach', 'supervisor', true)); // committee cannot approve
  await assertSucceeds(approve(c, 'teach', 'supervisor', true));
  const u = (await getDoc(doc(c, 'users/teach'))).data();
  assert.equal(u.role, 'supervisor');
  const load = (await getDoc(doc(c, 'supervisorLoads/teach'))).data();
  assert.deepEqual([load.cap, load.assignedCount], [3, 0]);
});

test('STAFF coordinator cannot create a load with a bigger cap or for a non-supervisor', async () => {
  await pendingTeacher({ requestedRole: 'faculty' });
  const c = as('coord');
  const b = writeBatch(c);
  b.update(doc(c, 'users/teach'), { role: 'faculty', status: 'approved', active: true, reviewedBy: 'coord', reviewedAt: serverTimestamp() });
  b.set(doc(c, 'supervisorLoads/teach'), { supervisorUid: 'teach', cap: 9, assignedCount: 0, groupIds: [], createdAt: serverTimestamp() });
  await assertFails(b.commit());
  await assertSucceeds(approve(c, 'teach', 'faculty', false));
});

test('STAFF rejection deactivates the request', async () => {
  await pendingTeacher();
  await assertSucceeds(updateDoc(doc(as('coord'), 'users/teach'), {
    status: 'rejected', active: false, reviewedBy: 'coord', reviewedAt: serverTimestamp(),
  }));
  await assertFails(updateDoc(doc(as('coord'), 'users/teach'), {
    role: 'supervisor', status: 'approved', active: true, reviewedBy: 'coord', reviewedAt: serverTimestamp(),
  }));
});

// ================= P4: chat, announcements, meetings, QR attendance =================
const msg = (by, extra = {}) => ({ senderUid: by, senderName: PEOPLE[by].name, text: 'Salam, meeting at 3?', clientSeq: 1, createdAt: serverTimestamp(), ...extra });

test('P4 chat: members and supervisor post; outsiders, impersonation and edits refused', async () => {
  await workspaceGroup();
  await assertSucceeds(setDoc(doc(as('alice'), 'groups/w1/messages/c1'), msg('alice')));
  await assertSucceeds(setDoc(doc(as('sup1'), 'groups/w1/messages/c2'), msg('sup1')));
  await assertFails(setDoc(doc(as('carol'), 'groups/w1/messages/c3'), msg('carol')));
  await assertFails(setDoc(doc(as('bob'), 'groups/w1/messages/c4'), msg('bob', { senderUid: 'alice' })));
  await assertFails(setDoc(doc(as('alice'), 'groups/w1/messages/c1'), msg('alice', { text: 'edited' }))); // retry/overwrite
  await assertFails(getDocs(collection(as('carol'), 'groups/w1/messages')));
});

const meetingDoc = (extra = {}) => ({
  title: 'Weekly sync', agenda: 'Review ER diagram', startsAt: Timestamp.fromMillis(Date.now() + 3600000), durationMin: 30,
  hostUid: 'sup1', hostName: 'Dr. Usman Tariq', roomId: 'room-abcdef123456', status: 'scheduled', summary: '',
  qrToken: null, qrExpiresAt: null, createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...extra,
});

test('P4 meetings: only the assigned supervisor schedules; group reads; outsiders cannot', async () => {
  await workspaceGroup();
  await assertFails(setDoc(doc(as('alice'), 'groups/w1/meetings/m1'), meetingDoc({ hostUid: 'alice' })));
  await assertFails(setDoc(doc(as('sup2'), 'groups/w1/meetings/m1'), meetingDoc({ hostUid: 'sup2' })));
  await assertSucceeds(setDoc(doc(as('sup1'), 'groups/w1/meetings/m1'), meetingDoc()));
  await assertSucceeds(getDoc(doc(as('bob'), 'groups/w1/meetings/m1')));
  await assertFails(getDoc(doc(as('carol'), 'groups/w1/meetings/m1')));
});

async function liveMeeting(token = 'TOKEN-abcdefghijklmn', expiresIn = 60000) {
  await workspaceGroup();
  await setDoc(doc(as('sup1'), 'groups/w1/meetings/m1'), meetingDoc());
  await updateDoc(doc(as('sup1'), 'groups/w1/meetings/m1'), {
    status: 'live', qrToken: token, qrExpiresAt: Timestamp.fromMillis(Date.now() + expiresIn), updatedAt: serverTimestamp(),
  });
}
const checkIn = (who, token) => setDoc(doc(as(who), `groups/w1/meetings/m1/attendance/${who}`), {
  token, method: 'qr', name: PEOPLE[who].name, checkedAt: serverTimestamp(),
});

test('P4 QR attendance: valid token once; repeat scan, wrong token, other student refused', async () => {
  await liveMeeting();
  await assertFails(checkIn('alice', 'WRONG-token-zzzzzzzz'));
  await assertSucceeds(checkIn('alice', 'TOKEN-abcdefghijklmn'));
  await assertFails(checkIn('alice', 'TOKEN-abcdefghijklmn'));               // duplicate scan → still one record
  await assertFails(setDoc(doc(as('bob'), 'groups/w1/meetings/m1/attendance/alice'), {
    token: 'TOKEN-abcdefghijklmn', method: 'qr', name: 'x', checkedAt: serverTimestamp(),
  }));                                                                       // marking someone else
  await assertFails(checkIn('carol', 'TOKEN-abcdefghijklmn'));               // not a member
  const all = await getDocs(collection(as('sup1'), 'groups/w1/meetings/m1/attendance'));
  assert.equal(all.size, 1);
});

test('P4 QR attendance: expired token and ended meeting refused; token lifetime capped', async () => {
  await liveMeeting('TOKEN-abcdefghijklmn', -1000);                          // already expired
  await assertFails(checkIn('bob', 'TOKEN-abcdefghijklmn'));
  await assertFails(updateDoc(doc(as('sup1'), 'groups/w1/meetings/m1'), {     // a 1-hour QR is refused
    status: 'live', qrToken: 'TOKEN-abcdefghijklmn', qrExpiresAt: Timestamp.fromMillis(Date.now() + 3600000), updatedAt: serverTimestamp(),
  }));
  await assertSucceeds(updateDoc(doc(as('sup1'), 'groups/w1/meetings/m1'), {
    status: 'ended', qrToken: null, summary: 'Agreed on the ER diagram.', updatedAt: serverTimestamp(),
  }));
  await assertFails(checkIn('bob', 'TOKEN-abcdefghijklmn'));
});

const notice = (by, audience, extra = {}) => ({
  title: 'Proposal deadline', body: 'Submit by Friday.', audience, authorUid: by, authorName: PEOPLE[by].name,
  authorRole: PEOPLE[by].role, createdAt: serverTimestamp(), ...extra,
});

test('P4 announcements: coordinator/committee post; audience-scoped reading', async () => {
  await assertSucceeds(setDoc(doc(as('coord'), 'announcements/a1'), notice('coord', 'students')));
  await assertSucceeds(setDoc(doc(as('comm'), 'announcements/a2'), notice('comm', 'staff')));
  await assertSucceeds(setDoc(doc(as('coord'), 'announcements/a3'), notice('coord', 'all')));
  await assertFails(setDoc(doc(as('alice'), 'announcements/x'), notice('alice', 'all')));
  await assertFails(setDoc(doc(as('sup1'), 'announcements/y'), notice('sup1', 'all')));
  await assertFails(setDoc(doc(as('coord'), 'announcements/z'), notice('coord', 'all', { authorRole: 'student' })));
  await assertSucceeds(getDoc(doc(as('alice'), 'announcements/a1')));
  await assertFails(getDoc(doc(as('alice'), 'announcements/a2')));          // staff-only notice
  await assertSucceeds(getDoc(doc(as('sup1'), 'announcements/a2')));
  await assertSucceeds(getDocs(query(collection(as('alice'), 'announcements'), where('audience', 'in', ['all', 'students']))));
  await assertFails(getDocs(collection(as('alice'), 'announcements')));       // unfiltered query refused
});

// ---------- P5 archive ----------
const archiveDoc = (by, gid, extra = {}) => ({
  title: 'Smart Bus Tracker', year: 2026, domain: 'Mobile Applications',
  summary: 'Students miss buses.', description: 'Students miss university buses because timings change without notice.',
  technologies: ['Android', 'Firebase'], languages: ['Java'], supervisorUid: 'sup1', supervisorName: 'Dr. Usman Tariq',
  groupName: 'Team Orbit', sourceGroupId: gid, archivedBy: by, archivedAt: serverTimestamp(), ...extra,
});

async function proposalsForArchive() {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'proposals/g1'), { groupId: 'g1', status: 'approved', currentRevision: 2 });
    await setDoc(doc(db, 'proposals/g2'), { groupId: 'g2', status: 'submitted', currentRevision: 1 });
    await setDoc(doc(db, 'archive/old1'), { ...archiveDoc('coord', 'old1'), year: 2023, archivedAt: new Date() });
    await setDoc(doc(db, 'users/pend'), { role: 'pending', status: 'pending', requestedRole: 'supervisor',
      name: 'Dr. Waiting', email: 'pend@example.edu', active: true, createdAt: new Date() });
  });
}

test('P5 archive: every active role reads; pending staff cannot', async () => {
  await proposalsForArchive();
  for (const who of ['alice', 'sup1', 'comm', 'coord']) {
    await assertSucceeds(getDocs(collection(as(who), 'archive')));
  }
  await assertFails(getDocs(collection(as('pend'), 'archive')));
  await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'archive/old1')));
});

test('P5 archive: only the coordinator archives, only approved projects, once, immutable', async () => {
  await proposalsForArchive();
  await assertFails(setDoc(doc(as('alice'), 'archive/g1'), archiveDoc('alice', 'g1')));      // student
  await assertFails(setDoc(doc(as('comm'), 'archive/g1'), archiveDoc('comm', 'g1')));        // committee
  await assertFails(setDoc(doc(as('coord'), 'archive/g2'), archiveDoc('coord', 'g2')));      // not approved yet
  await assertFails(setDoc(doc(as('coord'), 'archive/x9'), archiveDoc('coord', 'g1')));      // id ≠ group
  await assertFails(setDoc(doc(as('coord'), 'archive/g1'), archiveDoc('coord', 'g1', { archivedBy: 'comm' })));
  await assertFails(setDoc(doc(as('coord'), 'archive/g1'), archiveDoc('coord', 'g1', { year: '2026' })));
  await assertFails(setDoc(doc(as('coord'), 'archive/g1'), archiveDoc('coord', 'g1', { grade: 'A' })));
  await assertSucceeds(setDoc(doc(as('coord'), 'archive/g1'), archiveDoc('coord', 'g1')));
  await assertFails(setDoc(doc(as('coord'), 'archive/g1'), archiveDoc('coord', 'g1')));      // second time = update
  await assertFails(updateDoc(doc(as('coord'), 'archive/old1'), { title: 'Rewritten history' }));
  await assertFails(deleteDoc(doc(as('coord'), 'archive/old1')));
});

// ---------- P6 defense, grading, publishing ----------
const SLOT = 30 * 60 * 1000;
const futureSlot = (hoursAhead = 48) => Math.ceil((Date.now() + hoursAhead * 3600000) / SLOT) * SLOT;
function slotKeys(startMs, minutes, room, panel) {
  const keys = [];
  const first = Math.floor(startMs / SLOT);
  for (let s = 0; s < minutes / 30; s++) {
    keys.push(`room_${room}_${first + s}`);
    for (const u of panel) keys.push(`staff_${u}_${first + s}`);
  }
  return keys;
}
function defenseDoc(startMs, minutes, room, panel, extra = {}) {
  return {
    groupName: 'Team Orbit', projectTitle: 'Smart Library Seats', supervisorUid: 'sup1',
    startsAt: Timestamp.fromMillis(startMs), durationMinutes: minutes, room, panelUids: panel,
    panelNames: panel.map((p) => PEOPLE[p].name), slotKeys: slotKeys(startMs, minutes, room, panel),
    createdBy: 'coord', createdAt: serverTimestamp(), ...extra,
  };
}
// Mirrors FirestoreDefenseRepository.schedule(): defense + one booking per slot key, in one batch.
function scheduleBatch(db, gid, data) {
  const b = writeBatch(db);
  b.set(doc(db, `defenses/${gid}`), data);
  for (const k of data.slotKeys) b.set(doc(db, `bookings/${k}`), { defenseId: gid, createdAt: serverTimestamp() });
  return b.commit();
}

test('P6 defense: coordinator books; a clashing panel member or room is refused; no booking-less defense', async () => {
  await workspaceGroup('w1');
  await workspaceGroup('w2');
  const t = futureSlot();
  await assertFails(scheduleBatch(as('alice'), 'w1', defenseDoc(t, 60, 'lab2', ['comm', 'sup2'])));          // student
  await assertFails(scheduleBatch(as('coord'), 'w1', defenseDoc(t, 60, 'lab2', ['comm', 'sup1'])));          // own supervisor
  await assertFails(scheduleBatch(as('coord'), 'w1', defenseDoc(t, 60, 'lab2', ['comm'])));                  // panel of 1
  await assertFails(setDoc(doc(as('coord'), 'defenses/w1'), defenseDoc(t, 60, 'lab2', ['comm', 'sup2']))); // no bookings
  const short = defenseDoc(t, 60, 'lab2', ['comm', 'sup2']);
  short.slotKeys = short.slotKeys.slice(0, 2);                                                            // hides slots
  await assertFails(scheduleBatch(as('coord'), 'w1', short));
  await assertSucceeds(scheduleBatch(as('coord'), 'w1', defenseDoc(t, 60, 'lab2', ['comm', 'sup2'])));
  // w2 overlaps 30 minutes later with the same committee member -> booking key already taken -> refused
  await assertFails(scheduleBatch(as('coord'), 'w2', defenseDoc(t + SLOT, 60, 'room5', ['comm', 'comm2'], { supervisorUid: 'sup1' })));
  // same time, different room and panel -> fine
  await assertSucceeds(scheduleBatch(as('coord'), 'w2', defenseDoc(t, 60, 'room5', ['comm2', 'coord'])));
  await assertSucceeds(getDoc(doc(as('alice'), 'defenses/w1')));       // the group sees its defense
  await assertSucceeds(getDoc(doc(as('sup2'), 'defenses/w1')));        // a panel member sees it
  await assertFails(getDoc(doc(as('carol'), 'defenses/w1')));          // an outsider does not
});

test('P6 grades: panel members write only their own marks; students never read the draft', async () => {
  await workspaceGroup('w1');
  await scheduleBatch(as('coord'), 'w1', defenseDoc(futureSlot(), 60, 'lab2', ['comm', 'sup2']));
  const marks = { problem: 8, design: 9, implementation: 8, testing: 7, presentation: 9, viva: 8 };
  await assertSucceeds(setDoc(doc(as('comm'), 'gradeSheets/w1'), { panel: { comm: marks }, updatedAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(doc(as('sup2'), 'gradeSheets/w1'), { 'panel.sup2': marks, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as('sup2'), 'gradeSheets/w1'), { 'panel.comm': { ...marks, viva: 10 }, updatedAt: serverTimestamp() })); // someone else's
  await assertFails(updateDoc(doc(as('sup2'), 'gradeSheets/w1'), { 'panel.sup2': { ...marks, viva: 11 }, updatedAt: serverTimestamp() })); // > 10
  await assertFails(updateDoc(doc(as('sup2'), 'gradeSheets/w1'), { 'panel.sup2': { ...marks, bonus: 5 }, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as('comm2'), 'gradeSheets/w1'), { 'panel.comm2': marks, updatedAt: serverTimestamp() }));  // not on panel
  await assertFails(getDoc(doc(as('alice'), 'gradeSheets/w1')));       // unpublished: hidden from students
  await assertSucceeds(getDoc(doc(as('sup1'), 'gradeSheets/w1')));     // the group's supervisor may see it
});

const resultDoc = (extra = {}) => ({
  groupName: 'Team Orbit', projectTitle: 'Smart Library Seats', points: 68, max: 80, percent: 85, letter: 'A',
  rubric: { 'Viva answers': '8.5/10' }, milestones: { SRS: '9/10' }, publishedBy: 'coord',
  publishedByName: 'Dr. Nadia Hussain', publishedAt: serverTimestamp(), ...extra,
});

test('P6 publish: only the coordinator publishes; members then read; outsiders never', async () => {
  await workspaceGroup('w1');
  await assertFails(setDoc(doc(as('coord'), 'results/w1'), resultDoc()));            // no grade sheet yet
  await scheduleBatch(as('coord'), 'w1', defenseDoc(futureSlot(), 60, 'lab2', ['comm', 'sup2']));
  await setDoc(doc(as('comm'), 'gradeSheets/w1'), { panel: { comm: { viva: 8 } }, updatedAt: serverTimestamp() });
  await assertFails(setDoc(doc(as('comm'), 'results/w1'), resultDoc({ publishedBy: 'comm' })));   // committee
  await assertFails(setDoc(doc(as('coord'), 'results/w1'), resultDoc({ points: 90 })));          // above max
  await assertSucceeds(setDoc(doc(as('coord'), 'results/w1'), resultDoc()));
  await assertSucceeds(getDoc(doc(as('alice'), 'results/w1')));
  await assertFails(getDoc(doc(as('carol'), 'results/w1')));
  await assertFails(setDoc(doc(as('alice'), 'results/w1'), resultDoc({ publishedBy: 'alice', letter: 'A' })));
  await assertSucceeds(deleteDoc(doc(as('coord'), 'results/w1')));                               // unpublish
});

test('P6 milestone marks: supervisor grades a done milestone 0-10; nobody else', async () => {
  await workspaceGroup('w1');
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'groups/w1/milestones/m1'), { title: 'SRS signed off', status: 'done', dueAt: new Date(), completedAt: new Date() });
    await setDoc(doc(ctx.firestore(), 'groups/w1/milestones/m2'), { title: 'Design', status: 'pending', dueAt: new Date(), completedAt: null });
  });
  await assertSucceeds(updateDoc(doc(as('sup1'), 'groups/w1/milestones/m1'), { score: 9, scoredAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as('sup1'), 'groups/w1/milestones/m1'), { score: 11, scoredAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as('sup1'), 'groups/w1/milestones/m2'), { score: 7, scoredAt: serverTimestamp() })); // not done
  await assertFails(updateDoc(doc(as('alice'), 'groups/w1/milestones/m1'), { score: 10, scoredAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as('sup2'), 'groups/w1/milestones/m1'), { score: 10, scoredAt: serverTimestamp() }));
});

// ================= Help Desk: stuck / extension / to-do =================

const DAY = 86400000;
const helpDoc = (by, kind, extra = {}) => ({
  kind, status: 'open', text: 'Login crashes on Android 9', createdBy: by, createdByName: PEOPLE[by].name,
  createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...extra,
});
const helpStep = (db, sid, data) =>
  updateDoc(doc(db, `groups/w1/support/${sid}`), { updatedAt: serverTimestamp(), ...data });

test('HELP stuck: member raises, outsider cannot; only the student or the supervisor closes it', async () => {
  await workspaceGroup();
  await assertSucceeds(setDoc(doc(as('alice'), 'groups/w1/support/s1'), helpDoc('alice', 'stuck')));
  await assertFails(setDoc(doc(as('carol'), 'groups/w1/support/s2'), helpDoc('carol', 'stuck')));
  await assertFails(setDoc(doc(as('bob'), 'groups/w1/support/s3'), helpDoc('alice', 'stuck')));      // impersonation
  await assertFails(setDoc(doc(as('alice'), 'groups/w1/support/s4'), helpDoc('alice', 'todo')));     // students cannot add to-dos
  await assertFails(getDoc(doc(as('carol'), 'groups/w1/support/s1')));
  await assertFails(helpStep(as('bob'), 's1', { status: 'resolved', resolvedAt: serverTimestamp() })); // not Bob's
  await assertFails(helpStep(as('sup1'), 's1', { status: 'resolved', resolvedAt: serverTimestamp(), reply: '', replyByName: 'x' }));
  await assertSucceeds(helpStep(as('sup1'), 's1', { status: 'resolved', resolvedAt: serverTimestamp(),
    reply: 'Check the null intent extra', replyByName: 'Dr. Usman Tariq' }));
  await assertFails(helpStep(as('alice'), 's1', { status: 'open' }));                                  // closed stays closed
});

test('HELP extension: approval moves the deadline only to the requested date, in the same write', async () => {
  await workspaceGroup();
  const due = Timestamp.fromMillis(Date.now() + DAY);
  const asked = Timestamp.fromMillis(Date.now() + 4 * DAY);
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'groups/w1/tasks/t1'), newTask('alice', 'alice', { dueAt: due }));
  });
  const ext = (extra) => helpDoc('alice', 'extension', { taskId: 't1', taskTitle: 'Design database',
    currentDue: due, requestedDue: asked, ...extra });
  await assertFails(setDoc(doc(as('alice'), 'groups/w1/support/x0'),
    ext({ requestedDue: Timestamp.fromMillis(Date.now() + 30 * DAY) })));                               // > 14 days
  await assertSucceeds(setDoc(doc(as('alice'), 'groups/w1/support/x1'), ext({})));
  // the student cannot approve it, nor push their own deadline
  await assertFails(helpStep(as('alice'), 'x1', { status: 'approved', resolvedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as('alice'), 'groups/w1/tasks/t1'), { dueAt: asked, updatedAt: serverTimestamp() }));
  // the supervisor cannot move the deadline without approving, or further than asked
  await assertFails(updateDoc(doc(as('sup1'), 'groups/w1/tasks/t1'),
    { dueAt: asked, extensionId: 'x1', updatedAt: serverTimestamp() }));
  const sdb = as('sup1');
  const tooFar = writeBatch(sdb);
  tooFar.update(doc(sdb, 'groups/w1/support/x1'), { status: 'approved', resolvedAt: serverTimestamp(), updatedAt: serverTimestamp() });
  tooFar.update(doc(sdb, 'groups/w1/tasks/t1'), { dueAt: Timestamp.fromMillis(Date.now() + 9 * DAY), extensionId: 'x1', updatedAt: serverTimestamp() });
  await assertFails(tooFar.commit());
  const ok = writeBatch(sdb);
  ok.update(doc(sdb, 'groups/w1/support/x1'), { status: 'approved', resolvedAt: serverTimestamp(), updatedAt: serverTimestamp() });
  ok.update(doc(sdb, 'groups/w1/tasks/t1'), { dueAt: asked, extensionId: 'x1', updatedAt: serverTimestamp() });
  await assertSucceeds(ok.commit());
  const t = await getDoc(doc(as('alice'), 'groups/w1/tasks/t1'));
  assert.equal(t.data().dueAt.toMillis(), asked.toMillis());
  // a rejection needs a reason
  await assertSucceeds(setDoc(doc(as('alice'), 'groups/w1/support/x2'), ext({ currentDue: asked,
    requestedDue: Timestamp.fromMillis(asked.toMillis() + DAY) })));
  await assertFails(helpStep(as('sup1'), 'x2', { status: 'rejected', resolvedAt: serverTimestamp() }));
  await assertSucceeds(helpStep(as('sup1'), 'x2', { status: 'rejected', resolvedAt: serverTimestamp(),
    reply: 'Demo is on Monday', replyByName: 'Dr. Usman Tariq' }));
});

test('HELP to-do: supervisor adds, group fixes with a note, supervisor verifies or reopens', async () => {
  await workspaceGroup();
  await assertSucceeds(setDoc(doc(as('sup1'), 'groups/w1/support/d1'), helpDoc('sup1', 'todo')));
  await assertFails(helpStep(as('sup1'), 'd1', { status: 'resolved', resolvedAt: serverTimestamp() }));  // not fixed yet
  await assertFails(helpStep(as('bob'), 'd1', { status: 'fixed' }));                                      // needs a note
  await assertFails(helpStep(as('carol'), 'd1', { status: 'fixed', fixNote: 'Added validation' }));
  await assertSucceeds(helpStep(as('bob'), 'd1', { status: 'fixed', fixNote: 'Added validation' }));
  await assertFails(helpStep(as('bob'), 'd1', { status: 'resolved', resolvedAt: serverTimestamp() }));  // cannot verify own fix
  await assertSucceeds(helpStep(as('sup1'), 'd1', { status: 'open', reply: 'Email field still empty-OK', replyByName: 'Dr. Usman Tariq' }));
  await assertSucceeds(helpStep(as('alice'), 'd1', { status: 'fixed', fixNote: 'Email now required' }));
  await assertSucceeds(helpStep(as('sup1'), 'd1', { status: 'resolved', resolvedAt: serverTimestamp(), reply: 'Good', replyByName: 'Dr. Usman Tariq' }));
  await assertFails(deleteDoc(doc(as('sup1'), 'groups/w1/support/d1')));
});

// ================= Usability round: university email, group changes, task edit, notices, Group Finder =================

test('ACCOUNT only a university email can create a student profile; profile details are self-editable', async () => {
  const gmail = env.authenticatedContext('zed', { email: 'zed@gmail.com' }).firestore();
  await assertFails(setDoc(doc(gmail, 'users/zed'), { role: 'student', name: 'Zed Khan', email: 'zed@gmail.com',
    skills: [], active: true, createdAt: serverTimestamp() }));
  const uni = env.authenticatedContext('zee', { email: 'zee@example.edu' }).firestore();
  await assertSucceeds(setDoc(doc(uni, 'users/zee'), { role: 'student', name: 'Zee Khan', email: 'zee@example.edu',
    skills: [], active: true, createdAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(doc(uni, 'users/zee'), { rollNumber: 'FA22-BSE-001', program: 'BSE 2022',
    skills: ['Java', 'Firebase'], about: 'Android and backend' }));
  await assertFails(updateDoc(doc(uni, 'users/zee'), { role: 'committee' }));
});

test('GROUP a member leaves, the leader removes and hands over; nobody else can, and not after a supervisor', async () => {
  await createGroupBatch(as('alice'), 'alice', 'g1', 'ABC234');
  await joinBatch(as('bob'), 'bob', 'ABC234');
  await joinBatch(as('carol'), 'carol', 'ABC234');
  const leave = (db, me) => {
    const b = writeBatch(db);
    b.update(doc(db, 'groups/g1'), { memberUids: ['alice', me === 'bob' ? 'carol' : 'bob'],
      [`memberNames.${me}`]: deleteField(), updatedAt: serverTimestamp() });
    b.update(doc(db, `users/${me}`), { groupId: null });
    return b.commit();
  };
  await assertSucceeds(leave(as('bob'), 'bob'));
  // the leader cannot leave without handing over; an outsider cannot remove anyone
  await assertFails(updateDoc(doc(as('alice'), 'groups/g1'), { memberUids: ['carol'],
    'memberNames.alice': deleteField(), updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as('dan'), 'groups/g1'), { memberUids: ['alice'],
    'memberNames.carol': deleteField(), updatedAt: serverTimestamp() }));
  // hand over, then the new leader removes the old one
  await assertFails(updateDoc(doc(as('carol'), 'groups/g1'), { leaderUid: 'carol', updatedAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(doc(as('alice'), 'groups/g1'), { leaderUid: 'carol', updatedAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(doc(as('carol'), 'groups/g1'), { memberUids: ['carol'],
    'memberNames.alice': deleteField(), updatedAt: serverTimestamp() }));
  // the removed student clears the stale link and can start again
  await assertSucceeds(updateDoc(doc(as('alice'), 'users/alice'), { groupId: null }));
  // once a supervisor is assigned, members are fixed
  await workspaceGroup('w9');
  await assertFails(updateDoc(doc(as('alice'), 'groups/w9'), { memberUids: ['alice'],
    'memberNames.bob': deleteField(), updatedAt: serverTimestamp() }));
});

test('TASK the creator or supervisor edits details; others and approved tasks cannot; deadlines stay locked', async () => {
  await workspaceGroup();
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'groups/w1/tasks/t1'), newTask('alice', 'alice'));
    await setDoc(doc(ctx.firestore(), 'groups/w1/tasks/t2'), newTask('alice', 'alice', { status: 'approved' }));
  });
  const edit = (db, tid, extra = {}) => updateDoc(doc(db, `groups/w1/tasks/${tid}`), { title: 'ER diagram v2',
    description: 'Updated', assigneeUid: 'bob', assigneeName: 'Bilal Ahmed', updatedAt: serverTimestamp(), ...extra });
  await assertSucceeds(edit(as('alice'), 't1'));
  await assertSucceeds(edit(as('sup1'), 't1', { title: 'ER diagram v3' }));
  await assertFails(edit(as('bob'), 't1', { title: 'Not my task' }));          // not the creator
  await assertFails(edit(as('alice'), 't2'));                                     // approved
  await assertFails(edit(as('alice'), 't1', { dueAt: Timestamp.fromMillis(Date.now() + 9 * DAY) }));
  await assertFails(edit(as('alice'), 't1', { assigneeUid: 'carol', assigneeName: 'Chand Bibi' }));  // outsider
});

test('NOTICE group people notify each other; strangers cannot; only the owner reads and marks read', async () => {
  await workspaceGroup();
  const notice = (from, extra = {}) => ({ title: 'Approved: ER diagram', body: 'Good work', groupId: 'w1',
    senderUid: from, senderName: PEOPLE[from].name, read: false, createdAt: serverTimestamp(), ...extra });
  await assertSucceeds(setDoc(doc(as('sup1'), 'users/alice/notices/n1'), notice('sup1')));
  await assertSucceeds(setDoc(doc(as('alice'), 'users/sup1/notices/n2'), notice('alice')));
  await assertFails(setDoc(doc(as('carol'), 'users/alice/notices/n3'), notice('carol')));     // not in the group
  await assertFails(setDoc(doc(as('sup1'), 'users/carol/notices/n4'), notice('sup1')));       // recipient outside
  await assertFails(setDoc(doc(as('sup1'), 'users/alice/notices/n5'), notice('bob')));        // impersonation
  await assertFails(getDoc(doc(as('bob'), 'users/alice/notices/n1')));
  await assertSucceeds(getDoc(doc(as('alice'), 'users/alice/notices/n1')));
  await assertSucceeds(updateDoc(doc(as('alice'), 'users/alice/notices/n1'), { read: true }));
  await assertFails(updateDoc(doc(as('alice'), 'users/alice/notices/n1'), { title: 'changed' }));
});

test('FINDER students post one card each; staff cannot read; a member card needs no group', async () => {
  await workspaceGroup();
  await env.withSecurityRulesDisabled(async (ctx) => {
    await updateDoc(doc(ctx.firestore(), 'users/alice'), { groupId: 'w1' });
  });
  const card = (who, extra = {}) => ({ kind: 'member', name: PEOPLE[who].name, email: `${who}@example.edu`,
    about: 'Android and ML, looking for a team', skills: ['Java'], groupName: null, updatedAt: serverTimestamp(), ...extra });
  await assertSucceeds(setDoc(doc(as('carol'), 'teamPosts/carol'), card('carol')));
  await assertFails(setDoc(doc(as('carol'), 'teamPosts/dan'), card('dan')));                  // someone else's card
  await assertFails(setDoc(doc(as('alice'), 'teamPosts/alice'), card('alice')));              // alice has a group
  await assertSucceeds(setDoc(doc(as('alice'), 'teamPosts/alice'), card('alice', { kind: 'team', groupName: 'Team Orbit' })));
  await assertSucceeds(getDoc(doc(as('dan'), 'teamPosts/carol')));
  await assertFails(getDoc(doc(as('sup1'), 'teamPosts/carol')));
});

test('CHAT photos: members post a small photo with its message; strangers, big files and edits refused', async () => {
  await workspaceGroup();
  const small = Bytes.fromUint8Array(new Uint8Array(50 * 1024));
  const big = Bytes.fromUint8Array(new Uint8Array(400 * 1024));
  const photo = (db, who, fid, data) => {
    const b = writeBatch(db);
    b.set(doc(db, `groups/w1/chatFiles/${fid}`), { data, senderUid: who, createdAt: serverTimestamp() });
    b.set(doc(db, `groups/w1/messages/m-${fid}`), { senderUid: who, senderName: PEOPLE[who].name, text: 'Photo',
      clientSeq: 1, imageId: fid, createdAt: serverTimestamp() });
    return b.commit();
  };
  await assertSucceeds(photo(as('alice'), 'alice', 'f1', small));
  await assertSucceeds(photo(as('sup1'), 'sup1', 'f2', small));
  await assertFails(photo(as('carol'), 'carol', 'f3', small));                 // not in the group
  await assertFails(photo(as('alice'), 'alice', 'f4', big));                   // over 300 KB
  await assertFails(setDoc(doc(as('alice'), 'groups/w1/messages/m-ghost'), { senderUid: 'alice', senderName: 'Ayesha Khan',
    text: 'Photo', clientSeq: 1, imageId: 'missing', createdAt: serverTimestamp() }));   // points at nothing
  await assertSucceeds(getDoc(doc(as('bob'), 'groups/w1/chatFiles/f1')));
  await assertFails(getDoc(doc(as('carol'), 'groups/w1/chatFiles/f1')));
  await assertFails(updateDoc(doc(as('alice'), 'groups/w1/chatFiles/f1'), { data: small }));
});
