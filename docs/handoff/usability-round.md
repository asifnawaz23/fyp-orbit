# Handoff: usability round (free stack only)

Found by using the app as a real student, supervisor and coordinator on the phone (2026-12-12), then fixed.
Everything runs on free tools: Firebase Spark-compatible features (Auth, Firestore), Android WorkManager and the
phone's own calendar and email apps. No paid server, no Cloud Functions.

## 1. What changed, for whom
| Problem a real user hit | Fix | Who |
|---|---|---|
| No way to reset a forgotten password | **Forgot password?** on the sign-in screen (Firebase reset email; same answer for unknown emails) | everyone |
| A gmail address could register as "university email" | **University domain rule** in the app (`fypOrbit.emailDomains`, default `example.edu`) and in `firestore.rules` (`uniEmail()`); a verification email is sent at sign-up, with a quiet "Verify your email · Resend" banner | students |
| A long proposal was lost on back press | **Draft auto-save** per group and revision (restored with "Draft restored.") | leader |
| No warning about copying a past project until the committee checked | **Live similarity hint** under the description: "Close to a past project: 72% like …" (on-device TF-IDF) | leader |
| New students hit dead ends (Help Desk etc. said "join a group first" with no way out) | **Locked tiles** show "🔒 Join a group first" and open Group & Proposal | students |
| Every tile said only "Open" | **Live counts on tiles**: "1 late", "3 to do", "4 new" (chat), "2 to fix" (to-dos); staff: "3 waiting", "1 to review", "2 to assign", "1 this week" | everyone |
| Supervisor's 4 tiles opened the same screen | **To Review** inbox and **Late Work** list across all groups (oldest / most overdue first) | supervisor |
| "Ask Orbit" twice, quick tools repeating tiles, student orbit shown to staff, fixed focus line | Quick tools removed; orbit only for students; staff **Today's focus** shows the most urgent count ("Work to review: 1") | everyone |
| Invite code broke onto two lines | one line, auto-size | students |
| Could not leave a group, remove a member or change the leader | **Manage members** (before a supervisor is assigned for leave/remove; hand-over any time) | students |
| Wrong title or assignee meant deleting the task | **Edit task** (creator or supervisor; deadlines still move only through an approved extension) | group, supervisor |
| No roll number, program or skills | **My profile** (tap your avatar) | everyone |
| Nobody knew when something happened | **Updates** (🔔 with unread count) + phone notifications every ~15 min via WorkManager, written by whoever acts (task submitted / reviewed, proposal decision, supervisor assigned, meeting, Help Desk) | everyone |
| Deadlines and meetings lived only in the app | **Add to calendar** on tasks and meetings | everyone |
| Finding teammates happened on WhatsApp | **Group Finder**: "I need a group" and "<group> needs a member" cards with skills, and an Email button | students |
| Supervisors typed the same remarks again and again | **Quick remarks** chips in the review box | supervisor |
| Results could only be a PDF | **Export results CSV** (formula-safe) for Sheets/Excel | coordinator, committee |

## 2. One action traced: a supervisor approves, the student is told
`approveButton` → `TaskDetailViewModel.review()` → `FirestoreWorkspaceRepository.reviewTask()` (transaction) →
on success `Notify.person(...)` → `FirestoreNoticeRepository.send()` writes `users/{assignee}/notices/{id}` →
rules `match /users/{userId}/notices/{nid}` (sender is themself, recipient is in that group) → the student's
dashboard bell (`DashboardActivity.watchNotices`) shows "🔔 1"; `NoticeWorker` shows a phone notification;
**Updates** (`NoticesActivity`) lists "Approved: <task> · Good work." and marks it read.

## 3. Rules (server) added or changed
- `uniEmail()` on student/staff profile creation; profile self-edit now allows `rollNumber`, `program`, `about`, `skills`.
- Groups: one member leaves (not the leader) or the leader removes someone, only while no supervisor; hand-over to another member; a removed student may clear their own stale `groupId`.
- Tasks: creator or supervisor edits title/description/assignee (not approved, assignee must be a member).
- `users/{uid}/notices`: create only by a person in that group for a person in that group; owner reads/marks read.
- `teamPosts/{uid}`: students only, one card each, email must be their own, "member" cards only without a group.

## 4. Setup and free-hosting notes
- Set the real university domain: `fypOrbit.emailDomains=uet.edu.pk` in `gradle.properties` **and** the same regex in `firestore.rules` → `uniEmail()`.
- Firebase **Spark (free)** covers Auth and Firestore. New projects need the Blaze plan for Cloud Storage, so on a free project proposal/evidence uploads stay off (notes and links still work); everything else in this round is free.
- Notifications are polled by WorkManager (Android allows every 15 minutes at most); there is no instant push without a paid server. In the emulator the reset/verification emails appear in the Auth emulator UI (http://127.0.0.1:4000/auth).
- Seeds mark demo accounts verified, so the banner does not show for them.

## 5. Repeatable exercise
1. Sign-in → **Forgot password?** → any email → "If this email has an account…".
2. **New student? Create account** with `someone@gmail.com` → "Use your university email (@example.edu)".
3. New `@example.edu` student → dashboard: tiles that need a group show 🔒; tap one → Group & Proposal.
4. Create a group → **Submit proposal** → type, press back, reopen → "Draft restored."; type a near copy of an archived title → hint appears.
5. `hamza.raza@example.edu` → Workspace → submit his late task with a note.
6. `amna.siddiqui@example.edu` → 🔔 1, "Work to review: 1", **To Review** → open → tap "Good work." → **Approve**.
7. Back to Hamza → 🔔 → **Updates** shows the approval. **Group Finder** → post a card.

## 6. Viva questions (Roman Urdu)
1. **Notifications free kaise? (why this design?)** Jo kaam karta hai wahi doosre ke inbox (`users/{uid}/notices`) mein likhta hai; app khuli ho to live bell, band ho to WorkManager har ~15 minute check karke phone notification dikhata hai. Koi paid server ya Cloud Function nahi.
2. **Gmail se account kyun nahi banta?** App aur server rules dono university domain check karte hain; app ko badal kar bhi rules nahi tootte.
3. **Failure case: student group se nikal diya gaya to?** Uska purana `groupId` reh jata hai; app permission error dekh kar use khud saaf karti hai (rule c), phir wo naya group bana/join kar sakta hai.
4. **Supervisor inbox kaise banta hai?** Har assigned group ke tasks ka live listener; `ReviewInbox.build()` submitted tasks ko sab se purane pehle sort karta hai.
5. **Code kahan?** `core/analytics/DashboardSignals.java`, `core/analytics/ReviewInbox.java`, `data/repository/FirestoreNoticeRepository.java`, `ui/notice/NoticeWorker.java`, `ui/group/GroupFinderActivity.java`, `firestore.rules`.

## Round 2 (2026-12-12): chat photos and links, revision diff
| Feature | How (free) | Code |
|---|---|---|
| **Links in chat** are tappable; long-press copies a message | `autoLink="web"` | `item_chat_message.xml`, `ChatRowsAdapter` |
| **Photos in chat** | picked photo is shrunk to ≤ 1280 px and ≤ 250 KB JPEG (`PhotoShrinker`) and stored as bytes in Firestore `groups/{gid}/chatFiles/{id}` (no paid Storage); the message points to it (`imageId`); tap opens it full size | `FirestoreCommunicationRepository.sendPhoto/loadPhoto`, rules `match /chatFiles/{fid}` (members/supervisor, ≤ 300 KB, immutable; a message may only point at an existing photo) |
| **What changed v1 → v2** for the committee | word-level LCS diff of title, domain, description, objectives and technologies: green = added, red struck = removed, with counts | `core/text/WordDiff.java`, `ProposalDetailActivity.renderDiff()` |

An Urdu language option was built and then removed at the user's request.
Evidence: unit 130/130 (`WordDiffTest`), rules 52/52 (`CHAT photos`), lint clean. Pixel 7 emulator: link sent and
underlined, a test picture sent and shown in the bubble, committee dashboard counts. The diff card on a real
v1 → v2 proposal: **Pending** by hand (covered by unit tests).

## 7. Evidence and limitations
| Check | Result |
|---|---|
| Unit `.\gradlew.bat testDebugUnitTest` | 128/128 (`UsabilityTest` 6: domain rule, locks, counts, staff focus, inbox, CSV) |
| Rules `cd tools\rules-tests; npm test` | 51/51 (`ACCOUNT`, `GROUP`, `TASK`, `NOTICE`, `FINDER`) |
| Lint | No issues |
| Phone (Infinix X625C) | Forgot password message; Hamza: "1 late", bell, Group Finder card posted; Amna: bell 1, "Work to review: 1", "1 to review", "1 late", inbox → quick remark → approve; Hamza's Updates shows the approval |
| **Pending** | A background phone notification after 15 minutes (timing not observed); leave/remove/hand-over and task edit by hand on the phone (covered by rules tests); real email delivery (emulator only) |
