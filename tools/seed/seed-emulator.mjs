// FYP Orbit — seeds FICTIONAL development accounts into the LOCAL Firebase Emulator Suite only.
// No dependencies: uses the emulators' REST endpoints. Never point this at a real project.
//
// Usage (from the project root, with "firebase emulators:start" running):
//   node tools/seed/seed-emulator.mjs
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
  { email: 'committee@example.edu', name: 'Dr. Sara Malik', role: 'committee' },
  { email: 'supervisor1@example.edu', name: 'Dr. Usman Tariq', role: 'supervisor', maxGroups: 3 },
  { email: 'supervisor2@example.edu', name: 'Ms. Hina Raza', role: 'supervisor', maxGroups: 3 },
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
  const res = await fetch(`${FIRESTORE}/users/${uid}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner' },
    body: JSON.stringify({ fields: toFields(doc) }),
  });
  if (!res.ok) throw new Error(`Profile write failed for ${email}: ${await res.text()}`);
}

try {
  for (const account of ACCOUNTS) {
    const uid = await ensureAuthUser(account.email);
    await writeProfile(uid, account);
    console.log(`OK  ${account.role.padEnd(11)} ${account.email}`);
  }
  console.log(`\nSeeded ${ACCOUNTS.length} fictional accounts. Password for all: see DEV_PASSWORD in this file.`);
} catch (e) {
  console.error('Seeding failed:', e.message);
  console.error('Is the emulator running?  firebase emulators:start --project demo-fyp-orbit');
  process.exit(1);
}
