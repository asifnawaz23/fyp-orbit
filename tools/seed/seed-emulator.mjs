// FYP Orbit — seeds FICTIONAL development accounts into the LOCAL Firebase Emulator Suite only.
// No dependencies: uses the emulators' REST endpoints. Never point this at a real project.
//
// Usage (from the project root, with "firebase emulators:start" running):
//   node tools/seed/seed-emulator.mjs            (adds/updates the fictional accounts)
//   node tools/seed/seed-emulator.mjs --reset    (first wipes ALL emulator Auth + Firestore data)
//
// Staff roles can only be created here (trusted admin path). The app itself can only create students.

const PROJECT = 'demo-fyp-orbit';
const AUTH = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1';
const FIRESTORE = `http://127.0.0.1:8080/v1/projects/${PROJECT}/databases/(default)/documents`;
const DEV_PASSWORD = 'Orbit#Dev2026'; // emulator-only fictional password

// All names and emails are fictional examples (example.edu is a reserved domain).
const ACCOUNTS = [
  { email: 'student.a@example.edu', name: 'Ayesha Khan', role: 'student', skills: ['Java', 'Android'] },
  { email: 'student.b@example.edu', name: 'Bilal Ahmed', role: 'student', skills: ['Python', 'ML'] },
  { email: 'student.c@example.edu', name: 'Chand Bibi', role: 'student', skills: ['Web', 'React'] },
  { email: 'student.d@example.edu', name: 'Danish Ali', role: 'student', skills: ['Networks'] },
  { email: 'committee@example.edu', name: 'Dr. Sara Malik', role: 'committee' },
  { email: 'committee2@example.edu', name: 'Dr. Imran Shah', role: 'committee' },
  { email: 'supervisor1@example.edu', name: 'Dr. Usman Tariq', role: 'supervisor', maxGroups: 3,
    expertise: ['Artificial Intelligence', 'Mobile Applications'], available: true },
  { email: 'supervisor2@example.edu', name: 'Ms. Hina Raza', role: 'supervisor', maxGroups: 3,
    expertise: ['Web Development', 'Cyber Security'], available: true },
  { email: 'faculty@example.edu', name: 'Mr. Kamran Ali', role: 'faculty', expertise: ['Networks'], available: true },
  { email: 'coordinator@example.edu', name: 'Dr. Nadia Hussain', role: 'coordinator' },
];

async function post(url, body, headers = {}) {
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...headers },
    body: JSON.stringify(body),
  });
  const json = await res.json().catch(() => ({}));
  return { ok: res.ok, json };
}

async function ensureAuthUser(email) {
  const body = { email, password: DEV_PASSWORD, returnSecureToken: true };
  let r = await post(`${AUTH}/accounts:signUp?key=demo-api-key`, body);
  if (!r.ok && r.json?.error?.message?.startsWith('EMAIL_EXISTS')) {
    r = await post(`${AUTH}/accounts:signInWithPassword?key=demo-api-key`, body);
  }
  if (!r.ok) throw new Error(`Auth failed for ${email}: ${JSON.stringify(r.json)}`);
  // demo accounts count as verified (the emulator has no real inbox)
  await fetch(`${AUTH.replace('/v1', '/v1/projects/demo-fyp-orbit')}/accounts:update`, {
    method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner' },
    body: JSON.stringify({ localId: r.json.localId, emailVerified: true }),
  });
  return r.json.localId;
}

function toFields(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (typeof v === 'string') fields[k] = { stringValue: v };
    else if (typeof v === 'boolean') fields[k] = { booleanValue: v };
    else if (typeof v === 'number') fields[k] = { integerValue: String(v) };
    else if (Array.isArray(v)) fields[k] = { arrayValue: { values: v.map((s) => ({ stringValue: s })) } };
  }
  fields.createdAt = { timestampValue: new Date().toISOString() };
  return fields;
}

async function writeProfile(uid, account) {
  const { email, name, role, ...rest } = account;
  const doc = { role, name, email, active: true, ...rest };
  // "Bearer owner" is the emulator's admin bypass: it skips security rules, like a trusted server.
  // updateMask: touch only seeded fields, so re-seeding never erases a student's groupId.
  const fields = toFields(doc);
  const mask = Object.keys(fields).map((k) => `updateMask.fieldPaths=${encodeURIComponent(k)}`).join('&');
  const res = await fetch(`${FIRESTORE}/users/${uid}?${mask}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner' },
    body: JSON.stringify({ fields }),
  });
  if (!res.ok) throw new Error(`Profile write failed for ${email}: ${await res.text()}`);
}

// Supervisor capacity counter (trusted admin path). Created only if missing, so re-running the
// seed never wipes real assignments. cap = departmental default of 3 groups.
async function ensureLoad(uid, cap) {
  const url = `${FIRESTORE}/supervisorLoads/${uid}`;
  const existing = await fetch(url, { headers: { Authorization: 'Bearer owner' } });
  if (existing.ok) return 'kept';
  const res = await fetch(url, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner' },
    body: JSON.stringify({ fields: {
      supervisorUid: { stringValue: uid },
      cap: { integerValue: String(cap) },
      assignedCount: { integerValue: '0' },
      groupIds: { arrayValue: { values: [] } },
    } }),
  });
  if (!res.ok) throw new Error(`Load write failed for ${uid}: ${await res.text()}`);
  return 'created';
}

// ---- P5 archive: FICTIONAL past projects from archive-fixtures.json (shared with the unit tests) ----
const LANGUAGES = new Set(['java', 'kotlin', 'python', 'javascript', 'typescript', 'dart', 'c#', 'c++', 'c', 'php',
  'swift', 'go', 'solidity', 'r', 'sql', 'ruby', 'rust', 'matlab']); // same list as TechCatalog.java

async function seedArchive(uidByEmail) {
  const { readFile } = await import('node:fs/promises');
  const fixtures = JSON.parse(await readFile(new URL('./archive-fixtures.json', import.meta.url), 'utf8'));
  const str = (v) => ({ stringValue: v });
  const arr = (a) => ({ arrayValue: { values: a.map(str) } });
  for (const p of fixtures.projects) {
    const langs = p.technologies.filter((t) => LANGUAGES.has(t.toLowerCase()));
    const tools = p.technologies.filter((t) => !LANGUAGES.has(t.toLowerCase()));
    const fields = {
      title: str(p.title), year: { integerValue: String(p.year) }, domain: str(p.domain),
      summary: str(p.description.split(/(?<=[.!?])\s+/)[0]), description: str(p.description),
      technologies: arr(tools), languages: arr(langs),
      supervisorUid: str(uidByEmail[p.supervisorEmail] ?? ''), supervisorName: str(p.supervisorName),
      groupName: str(p.groupName), archivedBy: str(uidByEmail['coordinator@example.edu'] ?? ''),
      archivedAt: { timestampValue: new Date(Date.UTC(p.year, 6, 1)).toISOString() },
    };
    const res = await fetch(`${FIRESTORE}/archive/${p.id}`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner' },
      body: JSON.stringify({ fields }),
    });
    if (!res.ok) throw new Error(`Archive write failed for ${p.id}: ${await res.text()}`);
  }
  return fixtures.projects.length;
}

async function resetEmulator() {
  // Emulator-only admin endpoints; they do not exist on a real Firebase project.
  const fs = await fetch(`http://127.0.0.1:8080/emulator/v1/projects/${PROJECT}/databases/(default)/documents`, { method: 'DELETE' });
  const au = await fetch(`http://127.0.0.1:9099/emulator/v1/projects/${PROJECT}/accounts`, { method: 'DELETE' });
  if (!fs.ok || !au.ok) throw new Error(`Reset failed (firestore ${fs.status}, auth ${au.status})`);
  console.log('Emulator Auth + Firestore wiped.');
}

try {
  if (process.argv.includes('--reset')) await resetEmulator();
  const uidByEmail = {};
  for (const account of ACCOUNTS) {
    const uid = await ensureAuthUser(account.email);
    uidByEmail[account.email] = uid;
    await writeProfile(uid, account);
    let extra = '';
    if (account.role === 'supervisor') extra = `  (capacity record ${await ensureLoad(uid, account.maxGroups ?? 3)})`;
    console.log(`OK  ${account.role.padEnd(11)} ${account.email}${extra}`);
  }
  console.log(`OK  archive     ${await seedArchive(uidByEmail)} fictional past projects (2022-2025)`);
  console.log(`\nSeeded ${ACCOUNTS.length} fictional accounts. Password for all: see DEV_PASSWORD in this file.`);
} catch (e) {
  console.error('Seeding failed:', e.message);
  console.error('Is the emulator running?  firebase emulators:start --project demo-fyp-orbit');
  process.exit(1);
}
