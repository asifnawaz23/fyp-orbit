// FYP Orbit — OPTIONAL showcase data for demos and screenshots (LOCAL emulator only, all FICTIONAL).
// Builds one complete group "Orbit Coders" for the demo users of docs/DEMO_ACCOUNTS.md:
//   students Sana Iqbal (leader) + Hamza Raza, supervisor Dr. Amna Siddiqui,
//   approved proposal, 5 tasks (one late), 3 graded milestones, an upcoming meeting, chat messages,
//   a defense held yesterday (panel: Dr. Usman Tariq + Ms. Hina Raza) with marks, and a PUBLISHED result.
// Missing demo accounts are created first. Run after seed-emulator.mjs:
//   node tools/seed/seed-showcase.mjs
// Writes use the emulator's admin bypass ("Bearer owner"), like a trusted server. Never point this at a real project.

const PROJECT = 'demo-fyp-orbit';
const AUTH = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1';
const FS = `http://127.0.0.1:8080/v1/projects/${PROJECT}/databases/(default)/documents`;
const H = { 'Content-Type': 'application/json', Authorization: 'Bearer owner' };
const DEV_PASSWORD = 'Orbit#Dev2026'; // same emulator-only fictional password as seed-emulator.mjs
const GID = 'demo-orbit-coders';
const MIN = 60_000, HOUR = 60 * MIN, DAY = 24 * HOUR, SLOT = 30 * MIN;
const now = Date.now();

// ---------- Firestore REST value helpers ----------
const v = (x) => {
  if (x === null || x === undefined) return { nullValue: null };
  if (x instanceof Date) return { timestampValue: x.toISOString() };
  if (typeof x === 'string') return { stringValue: x };
  if (typeof x === 'boolean') return { booleanValue: x };
  if (typeof x === 'number') return Number.isInteger(x) ? { integerValue: String(x) } : { doubleValue: x };
  if (Array.isArray(x)) return { arrayValue: { values: x.map(v) } };
  return { mapValue: { fields: Object.fromEntries(Object.entries(x).map(([k, y]) => [k, v(y)])) } };
};
const at = (ms) => new Date(ms);
async function put(path, obj) {
  const fields = Object.fromEntries(Object.entries(obj).map(([k, y]) => [k, v(y)]));
  const r = await fetch(`${FS}/${path}`, { method: 'PATCH', headers: H, body: JSON.stringify({ fields }) });
  if (!r.ok) throw new Error(`${path}: ${await r.text()}`);
}
async function ensureAccount(email, password) {
  const body = { email, password, returnSecureToken: true };
  let r = await fetch(`${AUTH}/accounts:signUp?key=demo-api-key`, { method: 'POST', headers: H, body: JSON.stringify(body) });
  let j = await r.json();
  if (!r.ok && j?.error?.message?.startsWith('EMAIL_EXISTS')) {
    r = await fetch(`${AUTH}/accounts:signInWithPassword?key=demo-api-key`, { method: 'POST', headers: H, body: JSON.stringify(body) });
    j = await r.json();
  }
  if (!r.ok) throw new Error(`auth ${email}: ${JSON.stringify(j)}`);
  await fetch(`${AUTH.replace('/v1', '/v1/projects/demo-fyp-orbit')}/accounts:update`, {
    method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner' },
    body: JSON.stringify({ localId: j.localId, emailVerified: true }),
  });
  return j.localId;
}
async function uidOf(email) {
  const users = await (await fetch(`${FS}/users?pageSize=500`, { headers: H })).json();
  const d = (users.documents || []).find((x) => x.fields?.email?.stringValue === email);
  if (!d) throw new Error(`${email} not found: run node tools/seed/seed-emulator.mjs first`);
  return d.name.split('/').pop();
}

try {
  // ---------- people ----------
  const sana = await ensureAccount('sana.iqbal@example.edu', DEV_PASSWORD);
  const hamza = await ensureAccount('hamza.raza@example.edu', DEV_PASSWORD);
  const amna = await ensureAccount('amna.siddiqui@example.edu', DEV_PASSWORD);
  const usman = await uidOf('supervisor1@example.edu');
  const hina = await uidOf('supervisor2@example.edu');
  const coord = await uidOf('coordinator@example.edu');
  await put(`users/${sana}`, { role: 'student', name: 'Sana Iqbal', email: 'sana.iqbal@example.edu', skills: ['Java', 'Android'], active: true, groupId: GID, createdAt: at(now - 30 * DAY) });
  await put(`users/${hamza}`, { role: 'student', name: 'Hamza Raza', email: 'hamza.raza@example.edu', skills: ['Firebase'], active: true, groupId: GID, createdAt: at(now - 30 * DAY) });
  await put(`users/${amna}`, { role: 'supervisor', requestedRole: 'supervisor', status: 'approved', name: 'Dr. Amna Siddiqui',
    email: 'amna.siddiqui@example.edu', department: 'Computer Science', staffId: 'EMP-301', expertise: ['Mobile Applications', 'Cloud'],
    active: true, reviewedBy: coord, reviewedAt: at(now - 29 * DAY), createdAt: at(now - 29 * DAY) });
  await put(`supervisorLoads/${amna}`, { supervisorUid: amna, cap: 3, assignedCount: 1, groupIds: [GID] });

  // ---------- group + approved proposal ----------
  await put(`groups/${GID}`, { name: 'Orbit Coders', leaderUid: sana, memberUids: [sana, hamza],
    memberNames: { [sana]: 'Sana Iqbal', [hamza]: 'Hamza Raza' }, inviteCode: 'ORBT27', supervisorUid: amna,
    supervisorName: 'Dr. Amna Siddiqui', stage: 'assigned', maxMembers: 4, createdAt: at(now - 28 * DAY), updatedAt: at(now - 20 * DAY) });
  const title = 'Smart Campus Navigator';
  await put(`proposals/${GID}`, { groupId: GID, groupName: 'Orbit Coders', title, domain: 'Mobile Applications', status: 'approved',
    currentRevision: 1, submittedAt: at(now - 25 * DAY), updatedAt: at(now - 22 * DAY), lastRemark: '', lastReviewerName: 'Dr. Sara Malik',
    reviewedRevision: 1, lastRequestId: 'showcase-v1' });
  await put(`proposals/${GID}/revisions/1`, { revision: 1, title, domain: 'Mobile Applications',
    description: 'New students get lost between blocks and miss the first classes. The Android app shows indoor routes, room finder and live class reminders.',
    objectives: 'Room finder, step-by-step routes, class reminders', technologies: ['Java', 'Android', 'Firebase'],
    storagePath: null, fileName: null, fileSize: 0, authorUid: sana, authorName: 'Sana Iqbal', requestId: 'showcase-v1', createdAt: at(now - 25 * DAY) });

  // ---------- tasks: Sana delivered most of the approved work; Hamza has a late task ----------
  const task = (id, t, who, name, due, status, updated) => put(`groups/${GID}/tasks/${id}`, { title: t, description: '',
    assigneeUid: who, assigneeName: name, dueAt: at(due), status, evidencePath: null, evidenceName: null,
    evidenceNote: status === 'approved' || status === 'submitted' ? 'See shared folder' : null,
    reviewRemark: status === 'approved' ? 'Good work' : null, reviewerName: status === 'approved' ? 'Dr. Amna Siddiqui' : null,
    createdBy: sana, createdByName: 'Sana Iqbal', createdAt: at(now - 20 * DAY), updatedAt: at(updated) });
  await task('t1', 'Requirements & user stories', sana, 'Sana Iqbal', now - 15 * DAY, 'approved', now - 16 * DAY);
  await task('t2', 'Campus map data model', sana, 'Sana Iqbal', now - 9 * DAY, 'approved', now - 10 * DAY);
  await task('t3', 'Room finder screen', sana, 'Sana Iqbal', now - 3 * DAY, 'approved', now - 4 * DAY);
  await task('t4', 'Firebase sync for routes', hamza, 'Hamza Raza', now - 2 * DAY, 'in_progress', now - 9 * DAY);
  await task('t5', 'Class reminder notifications', hamza, 'Hamza Raza', now + 3 * DAY, 'open', now - 8 * DAY);

  // ---------- milestones: two done and graded, one coming up ----------
  await put(`groups/${GID}/milestones/m1`, { title: 'SRS signed off', dueAt: at(now - 18 * DAY), status: 'done', completedAt: at(now - 19 * DAY), createdBy: amna, createdAt: at(now - 24 * DAY), score: 9, scoredAt: at(now - 2 * DAY) });
  await put(`groups/${GID}/milestones/m2`, { title: 'Design review', dueAt: at(now - 6 * DAY), status: 'done', completedAt: at(now - 7 * DAY), createdBy: amna, createdAt: at(now - 24 * DAY), score: 8, scoredAt: at(now - 2 * DAY) });
  await put(`groups/${GID}/milestones/m3`, { title: 'Beta on two phones', dueAt: at(now - 2 * DAY), status: 'done', completedAt: at(now - 3 * DAY), createdBy: amna, createdAt: at(now - 24 * DAY), score: 9, scoredAt: at(now - 2 * DAY) });

  // ---------- upcoming meeting + chat ----------
  await put(`groups/${GID}/meetings/mt1`, { title: 'Weekly sync', agenda: 'Route sync bug, beta plan', startsAt: at(now + 2 * DAY),
    durationMin: 30, hostUid: amna, hostName: 'Dr. Amna Siddiqui', roomId: 'showcaseroom12345', status: 'scheduled', summary: '',
    qrToken: null, qrExpiresAt: null, createdAt: at(now - DAY) });
  const msgs = [
    [amna, 'Dr. Amna Siddiqui', 'Salam team, please share the room finder demo before Friday.', now - DAY - 3 * HOUR],
    [sana, 'Sana Iqbal', 'Salam ma\'am, uploaded the APK and the screen recording 📎', now - DAY - 2 * HOUR],
    [sana, 'Sana Iqbal', 'Room finder works on both test phones ✅', now - DAY - 2 * HOUR + 2 * MIN],
    [amna, 'Dr. Amna Siddiqui', 'Great work! Hamza, how is the Firebase sync task going?', now - 4 * HOUR],
    [hamza, 'Hamza Raza', 'Stuck on offline caching, can we discuss in the meeting?', now - 3 * HOUR],
  ];
  for (let i = 0; i < msgs.length; i++) {
    const [uid, name, text, t] = msgs[i];
    await put(`groups/${GID}/messages/showcase-${i}`, { senderUid: uid, senderName: name, text, clientSeq: i + 1, createdAt: at(t) });
  }

  // ---------- defense held yesterday, panel marks, published result ----------
  const start = Math.floor((now - DAY) / SLOT) * SLOT;
  const panel = [usman, hina];
  const slotKeys = [];
  for (let s = 0; s < 2; s++) {
    const idx = Math.floor(start / SLOT) + s;
    slotKeys.push(`room_lab3_${idx}`);
    for (const p of panel) slotKeys.push(`staff_${p}_${idx}`);
  }
  await put(`defenses/${GID}`, { groupName: 'Orbit Coders', projectTitle: title, supervisorUid: amna, startsAt: at(start),
    durationMinutes: 60, room: 'Lab 3', panelUids: panel, panelNames: ['Dr. Usman Tariq', 'Ms. Hina Raza'], slotKeys,
    createdBy: coord, createdAt: at(now - 5 * DAY) });
  for (const k of slotKeys) await put(`bookings/${k}`, { defenseId: GID, createdAt: at(now - 5 * DAY) });
  const marks = (x) => ({ problem: x, design: x, implementation: x, testing: x - 1, presentation: x, viva: x });
  await put(`gradeSheets/${GID}`, { panel: { [usman]: marks(8), [hina]: marks(9) }, updatedAt: at(now - DAY + HOUR) });
  // Same numbers GradeCalculator produces from the marks above: rubric 50/60 + milestones 26/30 = 76/90 (84.4%) = A-
  await put(`results/${GID}`, { groupName: 'Orbit Coders', projectTitle: title, points: 76, max: 90, percent: 84.4, letter: 'A-',
    rubric: { 'Problem & objectives': '8.5/10', 'Design & architecture': '8.5/10', 'Implementation quality': '8.5/10',
      'Testing & validation': '7.5/10', 'Presentation & demo': '8.5/10', 'Viva answers': '8.5/10' },
    milestones: { 'SRS signed off': '9/10', 'Design review': '8/10', 'Beta on two phones': '9/10' },
    publishedBy: coord, publishedByName: 'Dr. Nadia Hussain', publishedAt: at(now - 2 * HOUR) });

  console.log('Showcase ready: group "Orbit Coders" (Sana + Hamza, supervisor Dr. Amna), defense held, result published.');
  console.log('Sign in with the demo accounts from docs/DEMO_ACCOUNTS.md (password: DEV_PASSWORD in seed-emulator.mjs).');
} catch (e) {
  console.error('Showcase failed:', e.message);
  process.exit(1);
}
