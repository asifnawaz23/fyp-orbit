# FYP Orbit | Complete development handbook

Single-file reading edition. Use the ZIP for the individual project files.

**README.md**

# FYP Orbit | Android development pack
Start here. Yeh files tumhare coding agent ko project ka scope, design aur testing ka tareeqa deti hain. Starting status sirf planning documents hai. App ka build, Firebase project aur phone test abhi karne hain.

1. ZIP extract karo. Jis Android project folder mein gradlew.bat aur app folder hain, usi mein pack ki files rakho. Naya project banana ho to SETUP kholo. Agar README ya AGENTS pehle se hai to uski instructions preserve karke dono merge karo.
2. Android Studio aur VS Code mein wahi folder kholo. Pehle Windows setup section aur Delivery plan section dekho.
3. VS Code ke Claude Code panel mein Claude Code prompts section se P0 paste karo. Agent files edit karega. Android Studio se Run dabao aur result Pixel par dekho.
4. Har phase ke baad Development log section mein actual build aur phone result record karo. Next session mein isi log se resume karo.

Source of scope is the SSUET Software Construction and Development proposal, “FYP Orbit – Complete FYP management ecosystem.” Group leader Muhammad Asif Nawaz, with Muhammad Fasih, Ali Zain and Syed Mudasir Akbar Shah. Proposed stack is native Android, Java, XML and Firebase. Exact screens, database paths and build order in this pack are implementation recommendations.

---

**AGENTS.md**

# Instructions for coding agents
Read README.md, PLAN.md, PROGRESS.md and the docs for the requested phase. Inspect existing Gradle wrapper, modules, namespace, dependencies and git status before editing. Keep unrelated work. If this is an empty folder, identify the missing Android scaffold and create or explain that prerequisite.

Use Java for Android application code and XML Views for screens. Preserve the existing Gradle DSL. Implement complete user actions including loading, empty, retry, permission-denied and success states. Derive access from authenticated identity. Use repositories to keep Firebase calls outside Activities. Validate privileged operations on the backend.

Run the wrapper from the project root. Report exact commands, outcomes, modified paths, anything requiring the user's Firebase console or device, and a short Roman Urdu phone test. Document untested features as unverified. Keep synthetic records restricted to the emulator or an explicitly identified development environment. Keep secrets outside commits and APKs. Update PROGRESS.md with evidence after each milestone.

---

**CLAUDE.md**

# Claude Code entry point
@AGENTS.md

Use PLAN.md for the phase order and docs/PROMPTS.md for implementation tasks. Start by reading PROGRESS.md and checking the current repository. If a phase already exists, verify it first and continue from the first missing acceptance check. Explain Gradle or Firebase errors in simple Roman Urdu with one concrete next action. Show a short summary of the diff for the student to review.

---

**PLAN.md**

# Delivery plan
| Phase | Deliverable | Move forward when |
|---|---|---|
| P0 | Java/XML scaffold, Material theme, login form | Debug build passes and empty email shows a field error on the phone |
| P1 | Firebase sign-in, five role profiles and session routing | Test accounts reach authorized destinations after sign-in and relaunch |
| P2 | Groups, versioned proposals, feedback, approval, assignment | Student revises, committee approves and supervisor sees assigned group; capacity test passes |
| P3 | Tasks, files, milestones, weekly remarks, charts | Supervisor reviews submitted work and student sees updated progress |
| P4 | Chat, invitations, calls, attendance, announcements | Invited group receives a meeting, joins it and can check its recorded summary |
| P5 | Coordinator archive and AI assistance | Coordinator filters archived projects and reviewer checks a near-match with source evidence |
| P6 | Defense, rubrics, workload, badges, analytics and PDF reports | Published assessment is visible to the correct group; totals match exported report |
| P7 | Integrated validation and handoff | Clean install and cross-role demonstration pass with reproducible evidence |

Optional extension after P2 is capacity-aware Gale–Shapley. Keep manual assignment available. Committee confirms all recommendations.

---

**PROGRESS.md**

# Development log
Initial state: documentation prepared. P0 through P7 pending verification. No app build, cloud deployment or device run recorded.

| Date | Phase / commit | Command or device action | Observed result | Remaining work |
|---|---|---|---|---|
| — | P0 | Pending | — | Inspect or create Android project |

For each session record the last working screen and the first failing check. Distinguish local emulator results, physical-device results and hosted-service results.

---

**docs/SETUP.md**

# Windows setup | Android Studio + VS Code
1. Android Studio kholo. New Project mein Empty Views Activity select karo. Name FYP Orbit, language Java aur proposed package com.fyporbit.app rakho. Existing app ho to usi ka package use karo. SDK defaults ko installed SDK aur required libraries ke saath verify karo. Finish karke Gradle sync complete hone do.
2. Project root mein pack rakho. VS Code → File → Open Folder se wahi root kholo. Claude Code chat mein docs/PROMPTS.md ka P0 paste karo.
3. Pixel 7 par Developer options aur USB debugging enable karo. Data cable lagao, phone par computer authorize karo. Android Studio device selector mein Pixel choose karke Run dabao.
4. Windows PowerShell se root mein build aur verification chalao.
```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```
5. Firebase Console mein development project banao. Android app register karte waqt app module ka applicationId copy karo. Matching google-services.json locally app/ mein rakho. Console ke Android setup se Google Services Gradle plugin aur Firebase BoM dependencies existing Gradle syntax mein add karo. Email/password provider enable karo. Firestore database create karo aur restrictive rules deploy/test karo.
6. Auth mein test users banao. Trusted admin setup se users/{uid} par role profile seed karo. Student signup sirf student profile bana sake. Committee, coordinator, supervisor aur faculty permissions trusted provisioning se milen.
7. Local development ke liye Firebase CLI se firebase init emulators chalao. Authentication, Firestore, Storage aur Realtime Database select karo. Server functions implement hon to Functions bhi add karo. Project ID sab clients par match karo. Emulator Suite start karne ke liye firebase emulators:start --project demo-fyp-orbit use karo. Debug build ko explicitly local services par point karo. Android emulator se host 10.0.2.2 hai. USB phone par har configured port ke liye adb reverse use karke app se 127.0.0.1 target karo. Example Auth ke default port ke liye adb reverse tcp:9099 tcp:9099 hai. Release build ko hosted configuration par rakho.
8. Cloud Storage for Firebase ke hosted bucket ke liye Blaze billing requirement pehle check karo. Billing enable karna owner ka decision hai. Local Storage emulator se PDF flow develop aur test kar sakte ho. Hosted delivery ko alag verify karo.

Firebase Android setup: https://firebase.google.com/docs/android/setup
Emulator setup: https://firebase.google.com/docs/emulator-suite/install_and_configure
Storage billing: https://firebase.google.com/docs/storage/faqs-storage-changes-announced-sept-2024

---

**docs/PRD.md**

# Product requirements
Students need one traceable record from group formation through defense. Committee members need revision history and workload-aware assignment. Supervisors need to see which deliverables are late and why. Coordinators need an archive they can filter and compare across cohorts.

| User | Primary action | Evidence of success |
|---|---|---|
| Student | Create or join group, submit proposal, act on remarks | Latest status and previous revision remain visible |
| Faculty | Maintain expertise and availability | Committee sees accurate assignment information |
| Committee | Evaluate, request changes, approve, assign | Reviewer, revision, decision and time are stored |
| Supervisor | Guide own groups, review work and host meetings | Student receives remarks linked to the correct item |
| Coordinator | Manage academic schedule, evaluation and archive | Historical report can be reproduced by year and group |

Faculty baseline permissions and grade publishing authority require department confirmation. Initial design gives the coordinator publishing responsibility. Default supervisor cap is three groups, configurable to departmental policy. AI outputs are advisory. Scope includes all modules in FEATURES.md; phase order controls delivery, not final scope.

---

**docs/FEATURES.md**

# Feature checklist
| Area | Implementation and acceptance |
|---|---|
| Groups | Create, invite, join and view roster. Retrying join preserves one membership. |
| Proposal | Capture title, domain, description, objectives, technologies and supporting documents. Revision keeps earlier submission and feedback. |
| Review and allocation | Committee records decision and assigns approved group according to expertise, domain and capacity. |
| Group workspace | Tasks, deadlines, shared files, discussion, group chat and completion updates are visible to members. |
| Supervision | Compare assigned groups using milestone, overdue and task statistics. Review files, approve tasks and leave weekly remarks. |
| Meetings | Group-specific invites, reminders, in-app audio/video, attendance, QR check-in, discussion summary and meeting history. |
| AI assistance | Summarize, classify, detect similar proposals, suggest skill-matched projects, supervisors, related projects and new ideas. Optional preference matching. |
| Archive | Coordinator filters by year, domain, supervisor, language and technology. Show trends with year and sample size. |
| Assessment | Deadline calendar, defense schedule, milestone evaluation, scored rubric and downloadable PDF. |
| Engagement | Role-based announcements, push notifications, completion badges and descriptive analytics. |

---

**docs/DESIGN.md**

# Native Android UI
Use Material components with XML, ViewBinding, RecyclerView for lists and ConstraintLayout where useful. Suggested palette is deep indigo for primary actions, neutral surfaces and a warm accent for approaching deadlines. Pair status colors with text and icons. Support dark theme, accessible text scaling, meaningful field labels and touch targets around 48dp.

| Screen | First thing the user should see | Primary action |
|---|---|---|
| Student home | Current proposal status, latest feedback, next milestone | Continue draft or revise |
| Committee queue | Pending submissions with domain, revision and submitted date | Open review |
| Supervisor home | Assigned groups, overdue tasks and upcoming meetings | Open group |
| Faculty profile | Expertise, availability and assigned responsibilities | Edit profile |
| Coordinator archive | Search, year and domain filters, matching project count | Inspect project |

Example: for Changes requested, show the actual remark and a Revise proposal action on the same card. Preserve form contents on rotation or upload failure. Disable repeated submit while saving, show progress, and display success after acknowledgement. For charts provide counts and dates alongside graphics. Test login with keyboard open and large text on a physical phone.

---

**docs/ARCHITECTURE.md**

# App architecture
Screen (Activity/Fragment + XML) observes a ViewModel. ViewModel calls a repository. Repository reads scoped Firebase records or invokes a trusted backend operation. UI renders observable success or failure. Group ID connects tasks, submissions and meetings.

Proposed packages: ui/auth, ui/student, ui/committee, ui/supervisor, ui/coordinator, ui/faculty, data/model and data/repository. Create packages as features arrive. Firebase Auth identifies users. Firestore owns project state. Storage owns file bytes. Realtime Database can own group chat. FCM signals that new records exist. The app fetches authoritative content after opening a notification.

Use a small trusted backend for privileged multi-record writes, notification dispatch and AI requests. Cloud Functions is one deployment option; local emulators support development. MPAndroidChart renders computed counts. Jitsi handles calls; verify selected SDK, meeting host and private-room configuration. Use Android file picker, PDF viewer/export library, ZXing for QR and optional AndroidX Biometric for local re-entry. Evaluate Room for intentional offline drafts and WorkManager for retryable uploads. Add Glide, Retrofit or Gson only where the feature requires them.

---

**docs/DATABASE.md**

# Proposed data model
| Path | Important fields |
|---|---|
| users/{uid} | role or authorized roles, name, skills, expertise, active; keep private profile fields scoped |
| groups/{gid} | cohort, leaderUid, memberUids, supervisorUid, proposalId, stage |
| proposals/{pid} | groupId, currentRevision, status, submittedAt, domain |
| proposals/{pid}/revisions/{rev} | title, objectives, description, technologies, storagePath, authorUid, createdAt |
| proposals/{pid}/reviews/{reviewId} | revision, reviewerUid, outcome, remark, createdAt |
| supervisorLoads/{cohortUid} | cohort, supervisorUid, cap, assignedCount |
| groups/{gid}/tasks/{tid} | assigneeUid, title, dueAt, status, evidencePath, reviewedBy |
| groups/{gid}/milestones/{mid} | title, dueAt, status, reviewedAt, weeklyRemarks reference |
| meetings/{id} | groupId, hostUid, startsAt, roomId, summary |
| meetings/{id}/attendance/{uid} | checkedAt, method |
| archive/{id} | approved fields, year, domain, languages, technologies, supervisorUid |
| defenses/{id}, evaluations/{id} | groupId, date/panel or rubricVersion, criteria, scores, publication state |
| users/{uid}/notifications/{id} | event type, record reference, createdAt, readAt |
| RTDB chats/{gid}/{messageId} | senderUid, text, createdAt |

Storage path example: groups/{gid}/proposals/{pid}/{rev}/proposal.pdf. Store a scoped object path and retrieve with authorized SDK access. Use server timestamps. Index observed query combinations such as proposal status + submittedAt, and archive year + domain. Design composite tag filtering with supported queries or a trusted search endpoint. Define progress as approved tasks / total tasks, show “No tasks yet” for zero. Keep milestone progress separately labeled.

---

**docs/API.md**

# Operation contracts
These are proposed application operations. Implement with Firebase SDK or callable trusted handlers as appropriate. Use Auth UID from the verified session for every actor.

| Operation | Input | Authorized effect |
|---|---|---|
| joinGroup | invite, requestId | Verify invite and cohort; add one membership |
| submitRevision | groupId, expectedRevision, fields, filePath, requestId | Validate membership and staged attachment; append revision and set Submitted |
| reviewProposal | proposalId, revision, outcome, feedback | Committee reviews current submitted revision; stale state returns conflict |
| assignSupervisor | groupId, supervisorUid, requestId | Committee assigns approved group in one transaction updating old/new loads |
| reviewTask | groupId, taskId, outcome, remarks | Assigned supervisor accepts submitted evidence or requests changes |
| scheduleMeeting | groupId, startsAt | Assigned supervisor creates meeting; dispatch one invite per recipient |
| checkIn | meetingId, short-lived QR token | Validate identity, membership and time window; upsert own attendance |
| analyzeProposal | proposalId, revision | Authorized backend returns summary, domain and related project IDs |
| publishEvaluation | evaluationId, expectedVersion | Authorized publisher validates rubric and totals; records publication |

Proposal states: Draft → Submitted → Changes requested → Submitted; Submitted → Approved or Rejected. Assignment stored separately after approval. Task states: Open → In progress → Submitted → Approved or Needs changes. Use stable request IDs across retries. Return validation, permission, conflict, capacity or unavailable errors explicitly. Keep proposal submission successful if a later AI job fails.

---

**docs/SECURITY.md**

# Access and privacy
Deny by default in Firestore, Realtime Database and Storage. Check group membership on every group-scoped read. A UI role selector cannot grant privileges. Server-side code using admin credentials must authorize every request itself.

Students write their own drafts, assigned work and chat within their group. Committee reviews and assigns. Supervisors access assigned groups and record remarks. Coordinator has exclusive archive access. A reviewer may receive an authorized similarity summary without a link to private archived documents. Faculty profile editing cannot change role, load cap or assignment. Validate fields and state transitions at write time.

RTDB rules cannot directly consult Firestore membership. Maintain a server-controlled membership mirror for chat, handle revocation, and deny until synchronized. Restrict Storage reads/writes to permitted paths, content types and configured sizes. Stage uploads and clean abandoned objects. Keep credentials, AI keys, server push credentials and signing keys outside source control. Store minimal personal data. In dev use fictional students and sanitized PDFs.

For QR attendance, use expiring meeting-scoped tokens and a unique meeting/user record. Authorize participation in the meeting service as well as the app. Tests must cover student self-promotion, unrelated-group access, old supervisor access after reassignment, protected files and unpublished grades.

---

**docs/AI.md**

# AI and matching
Input for summary and domain is the selected proposal revision. Extract readable text from student-supplied fields or authorized PDF, validate size, and remove unnecessary personal identifiers. The server calls the configured Gemini provider and validates the returned structure. Treat document text as input data. If extraction fails, use available form fields and identify the input used.

| Feature | Suggested first implementation | Verification |
|---|---|---|
| Summary and domain | Return short problem, objective, method and a label from department taxonomy; allow Unknown | Committee compares output with original |
| Similarity and related projects | Normalize title + abstract, TF-IDF cosine against authorized corpus, retain matched IDs | Compare near duplicates, same topic/different approach and unrelated samples |
| Skill-based recommendations | Rank projects using student skills and required technologies; show matched skills | Removing a skill changes the explanation |
| Supervisor suggestions | Filter by available capacity, then rank domain and expertise overlap | Full supervisors excluded |
| Idea generation | Generate candidate ideas from skills and domain, label as suggestions | User can edit or discard before submitting |

Cache by revision and model/version. Tune similarity threshold on labeled examples; a match starts review and never determines misconduct. A missing API key or quota error should show “AI currently unavailable” while manual review remains usable. For optional Gale–Shapley use ranked preferences and supervisor capacities, preserve human confirmation and report unassigned groups.

---

**docs/TESTING.md**

# Acceptance tests
Use fictional group A, unrelated group B, two supervisors, a reviewer, a coordinator and a general faculty account. Keep a fresh second account/device or switch accounts and confirm old profile data disappears.

| Scenario | Expected evidence |
|---|---|
| Sign in as each role, restart, sign out | Correct landing screen and cleared session |
| Student revises after feedback | New revision visible; old version and comment still linked |
| Double submit after slow network | One submitted revision; retry explains outcome |
| Two allocations contend for final slot | Only one succeeds; load count reconciles |
| Transfer assigned group | Previous supervisor loses access; new supervisor sees group |
| Fail PDF upload and retry | No submission references a missing file |
| Denied user opens group, file or archive | Backend denies access |
| Approve 2 of 5 tasks | Dashboard shows 40% approved tasks |
| Scan same attendance token twice | One record for that student |
| AI offline | Committee review and feedback still work |
| Publish rubric and export | Score within bounds, correct group and matching PDF total |

Run assembleDebug, testDebugUnitTest and lintDebug via the wrapper. Run connectedDebugAndroidTest once a device and instrumentation tests exist. Use emulator rules tests for allowed and denied operations. Record app commit, environment, fixture, command, observed output and pending checks in PROGRESS.md.

---

**docs/DEBUGGING.md**

# Troubleshooting on Windows
| Symptom | Check first | Next action |
|---|---|---|
| Gradle sync failed | First meaningful cause in Build Output | Match wrapper, Android Gradle plugin and Gradle JDK; use project versions |
| app not found by Firebase | applicationId and registered Firebase app | Put matching google-services.json in app/ and sync |
| Permission denied | Auth UID, role, group membership, requested path | Reproduce in emulator and fix narrow rule or query |
| Pixel missing | Run adb devices; look for unauthorized | Unlock phone, accept prompt, use data cable and check USB driver |
| Emulator works but Pixel cannot connect | Host and per-service port configuration | Use USB reverse for configured ports and debug-only host settings |
| PDF fails | Storage target, billing status for hosted bucket, rules and size | Verify small allowed PDF locally, then hosted bucket separately |
| UI shows another user's data | Auth listener, active subscriptions, local cache | Dispose subscriptions on sign-out and clear per-user UI state |
| No notification | In-app event, token registration and notification permission | Test actual phone and delivery separately from event creation |

Ask the agent: “Read the first real error and affected file. Explain the cause in Roman Urdu. Make the smallest compatible fix, rerun the same failing command and report the new result.” Never paste passwords or service keys in a screenshot.

---

**docs/RELEASE.md**

# Demo and delivery
Build from a clean checkout using its wrapper. Record app version, commit, configured development backend and tested phone. Separate test and department data. Verify rules and indexes, validate backup/restore with fictional records, and restrict coordinator access before importing an archive. Confirm any paid service with the project owner before enabling it.

Demo order: student creates group and submits proposal → committee requests a change → student resubmits → committee approves and allocates → supervisor reviews a task → student sees feedback. Show a meeting, archive filter, AI comparison and rubric PDF from the phases actually delivered. Keep a local emulator route for core flows and label features requiring internet. Record any limitations and final verification in PROGRESS.md.

---

**docs/PROMPTS.md**

# Claude Code prompts | Ek waqt mein ek phase
Paste the entry below for the phase in PLAN.md. Agent ko isi Android project ke root mein chalao. Har prompt ke saath common instruction do: “Read AGENTS.md, PLAN.md, PROGRESS.md and relevant docs. Inspect the repository, implement the requested phase, run the applicable checks and log real results. Explain the phone test in Roman Urdu.”

**P0 — Start here.** Inspect this FYP Orbit project. Reuse its Java/XML scaffold and existing Gradle setup. Build a Material login screen with accessible email/password fields, keyboard-safe layout and blank-field validation. Run gradlew.bat assembleDebug. Tell me which file to open and how to test the error on my Pixel 7.

**P1 — Auth.** Implement email/password sessions, protected role profiles and role-based home screens for all five roles. Supply development seed instructions, default-deny rules and tests for profile ownership. Handle a missing profile and logout/relaunch. Explain any Firebase Console steps I must perform.

**P2 — Proposal to assignment.** Implement create/join group, versioned PDF submission, review, revision and committee allocation. Use DATABASE.md and API.md. Test resubmission, duplicate requests, capacity and reassignments. Demonstrate one proposal across three accounts.

**P3 — Supervision.** Add task ownership, deadlines, evidence files, milestones, weekly remarks, task approval and charts. Demonstrate two approved of five, a late task and a group with zero tasks.

**P4 — Communication.** Implement group chat, announcements, meeting invitations, Jitsi calls, reminders, QR attendance and meeting history. Test unrelated-group denial and duplicate check-in. Record push and two-device call evidence separately.

**P5 — Archive and AI.** Build coordinator search and filters, topic trends and AI.md features. Use authorized records, report matching evidence and retain manual review during provider failure. Exercise skill matching, idea generation, domain classification and capacity filtering.

**P6 — Evaluation.** Add defense scheduling with panel/time conflict checks, versioned rubrics, milestone marks, publishing, badge criteria, faculty workload and PDF export. Compare displayed totals with exported results.

**P7 — Release.** Walk TESTING.md and RELEASE.md from a fresh build. Fix reproducible issues, report test evidence and identify physical-device, cloud or account checks still pending. Update README and PROGRESS with the exact demo route.

**Resume prompt.** Inspect the current diff and PROGRESS.md. Verify the last recorded milestone, then implement the first remaining acceptance check for the current phase. Preserve existing working features.
