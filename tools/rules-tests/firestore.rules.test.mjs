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
  doc, getDoc, setDoc, updateDoc, writeBatch, runTransaction, serverTimestamp, collection, query, where, getDocs, arrayUnion,
} from 'firebase/firestore';
import { ref, uploadBytes, getBytes } from 'firebase/storage';

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-fyp-orbit',
    firestore: { rules: readFileSync('../../firestore.rules', 'utf8'), host: '127.0.0.1', port: 8080 },
    storage: { rules: readFileSync('../../storage.rules', 'utf8'), host: '127.0.0.1', port: 9199 },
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
