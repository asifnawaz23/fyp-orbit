// Firestore rules tests for P1 profile ownership. Run: cd tools/rules-tests && npm install && npm test
import { readFileSync } from 'node:fs';
import { test, before, after, beforeEach } from 'node:test';
import {
  initializeTestEnvironment, assertSucceeds, assertFails,
} from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, updateDoc, serverTimestamp } from 'firebase/firestore';

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-fyp-orbit',
    firestore: { rules: readFileSync('../../firestore.rules', 'utf8'), host: '127.0.0.1', port: 8080 },
  });
});
after(async () => env.cleanup());
beforeEach(async () => env.clearFirestore());

const studentProfile = (email) => ({
  role: 'student', name: 'Ayesha Khan', email, skills: [], active: true, createdAt: serverTimestamp(),
});

test('student can create own student profile', async () => {
  const db = env.authenticatedContext('alice', { email: 'a@example.edu' }).firestore();
  await assertSucceeds(setDoc(doc(db, 'users/alice'), studentProfile('a@example.edu')));
});

test('student cannot self-assign committee role', async () => {
  const db = env.authenticatedContext('alice', { email: 'a@example.edu' }).firestore();
  await assertFails(setDoc(doc(db, 'users/alice'), { ...studentProfile('a@example.edu'), role: 'committee' }));
});

test('cannot create a profile for another uid', async () => {
  const db = env.authenticatedContext('alice', { email: 'a@example.edu' }).firestore();
  await assertFails(setDoc(doc(db, 'users/bob'), studentProfile('a@example.edu')));
});

test('cannot escalate role later with update', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'users/alice'), { ...studentProfile('a@example.edu'), createdAt: new Date() });
  });
  const db = env.authenticatedContext('alice', { email: 'a@example.edu' }).firestore();
  await assertFails(updateDoc(doc(db, 'users/alice'), { role: 'coordinator' }));
  await assertSucceeds(updateDoc(doc(db, 'users/alice'), { name: 'Ayesha K.' }));
});

test('user cannot read another profile; signed-out cannot read', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'users/bob'), { ...studentProfile('b@example.edu'), createdAt: new Date() });
  });
  const alice = env.authenticatedContext('alice', { email: 'a@example.edu' }).firestore();
  await assertFails(getDoc(doc(alice, 'users/bob')));
  await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'users/bob')));
});
