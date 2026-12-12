<p align="center">
  <img src="docs/assets/hero.svg" alt="FYP Orbit: from idea to defense, in one orbit" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-Java%2017%20%2B%20XML-7c3aed?style=for-the-badge&logo=android&logoColor=white" alt="Android Java">
  <img src="https://img.shields.io/badge/Firebase-Auth%20%C2%B7%20Firestore%20%C2%B7%20Storage-f59e0b?style=for-the-badge&logo=firebase&logoColor=white" alt="Firebase">
  <img src="https://img.shields.io/badge/Material-3-ec4899?style=for-the-badge&logo=materialdesign&logoColor=white" alt="Material 3">
  <br>
  <img src="https://img.shields.io/badge/unit%20tests-130%20pass-22c55e?style=flat-square" alt="130 unit tests">
  <img src="https://img.shields.io/badge/security%20rules%20tests-52%20pass-22c55e?style=flat-square" alt="52 rules tests">
  <img src="https://img.shields.io/badge/device%20tests-7%2F7%20on%20phone-22c55e?style=flat-square" alt="7 device tests">
  <img src="https://img.shields.io/badge/lint-clean-22c55e?style=flat-square" alt="lint clean">
  <img src="https://img.shields.io/badge/phases-P0%E2%86%92P7%20done-8b5cf6?style=flat-square" alt="P0 to P7">
</p>

<p align="center">
  <b>FYP Orbit</b> follows one university Final Year Project from <b>group formation</b> to <b>defense</b> and <b>archive</b>:<br>
  students, committee, supervisors, faculty and the coordinator work in one native Android app.
</p>

<p align="center">
  <a href="#-whats-inside">What's inside</a> ·
  <a href="#-screenshots">Screenshots</a> ·
  <a href="#-run-it-on-your-phone">Run it</a> ·
  <a href="#-demo-accounts">Demo accounts</a> ·
  <a href="#-architecture">Architecture</a> ·
  <a href="#-tests-and-evidence">Tests</a> ·
  <a href="#-documents">Documents</a>
</p>

---

## 🪐 The journey

<p align="center"><img src="docs/assets/journey.svg" alt="Group → Proposal → Review → Supervisor → Tasks → Meetings → Defense → Archive" width="100%"></p>

| Phase | What was built | Proof |
|:---:|---|---|
| **P0–P1** | Login with inline validation, 5 role profiles, session restore, staff access requests approved by the coordinator | A student can never give themselves committee rights (rules test) |
| **P2** | Groups with invite codes, versioned proposals + PDF (the group leader submits), committee remarks, supervisor assignment with a cap of 3 | v1 → remark → v2 → approved, both revisions kept; the last free slot goes to exactly one committee member |
| **P3** | Workspace: tasks with evidence, supervisor review, milestones, weekly remarks, live charts | 2 approved of 5 tasks shows 40 % |
| **P4** | Group chat (works offline), announcements, meetings with Jitsi call, rotating QR attendance | A repeated QR scan still gives one record |
| **P5** | Archive with filters, topic trends, explained similarity, supervisor and project suggestions, Idea Lab, Gale–Shapley matching | Near match 81 % vs unrelated 7 %, each with its reason |
| **P6** | Clash-proof defense scheduling, rubric + milestone grades, publish/unpublish, results, workload, badges, PDF reports | Panel clash refused by the server; 8/10 + 9/10 = 17/20; drafts hidden from students |
| **P7** | Reproducible build, test results, viva bank, 5-minute demo, showcase data | [TEST_RESULTS.md](TEST_RESULTS.md) · [VIVA.md](VIVA.md) · [DEMO.md](DEMO.md) |

---

## ✨ What's inside

### Problem-solving tools (beyond the syllabus)

| | Tool | The problem it solves |
|:---:|---|---|
| 🎤 | **Viva Coach** | Questions built from *your own* proposal. Type or **speak** the answer; get a score, confidence bar, tips ("drop *I think*"), and a panel-style follow-up on what you skipped. Retry and watch your score climb. |
| 🆘 | **Help Desk** | **I'm stuck** goes straight to the supervisor (red after 3 days) · **More time** asks for a deadline extension; approval moves the deadline, and nobody else can · **To-dos** keep a supervisor's remark open until it is fixed and verified. |
| 🗓️ | **Auto Planner** | Plans six phases backwards from the defense date and forecasts: *"About 8 weeks late at this pace"*. The supervisor turns it into milestones in one tap. |
| 🤖 | **Orbit Assistant** | "How may I help you?" chat in English **and Roman Urdu**, answered from your own live data, with buttons to the right screen. |
| 📡 | **This-week radar** | Late work first, then everything due in 7 days, on the dashboard. |
| ⚖️ | **Fair-share meter** | Each member's share of *approved* work; anyone below half a fair share is flagged. |
| 🚨 | **Risk triage** | Supervisors see their riskiest group first, with the reason (late tasks, quiet weeks, stuck students). |
| 🛡️ | **Readiness & badges** | A 7-point defense checklist and 9 badges earned from real records. |

| 🔔 | **Updates** | Free notifications: the bell counts what happened to you (reviews, decisions, replies, meetings) and the phone shows them, with no paid server. |
| 🤝 | **Group Finder** | "I need a group" and "We need a member" cards with skills and an Email button. |
| 📥 | **Supervisor inbox** | All submitted work and all late work across your groups, oldest first, with quick remarks. |
| 🖼️ | **Chat photos and links** | Send a photo (shrunk and stored free in the database) or a tappable link. |
| 🔍 | **What changed v1 → v2** | The committee sees the revised proposal with added words in green and removed words struck out in red. |
| 🔢 | **Live tile counts** | "1 late", "3 new", "2 to fix", "3 waiting": the dashboard tells you where to go. |

> All smart tools run **on the phone** and are clearly labelled *not AI*: every number can be explained and is unit tested.

### 👥 Five roles, one app

| Role | Main screens |
|---|---|
| 🎓 **Student** (8 tiles) | Group & Proposal · Group Finder · Workspace (with Help Desk and Planner) · Viva Coach · Meetings · Chat · Ideas & Archive · Results & Badges |
| 🧑‍⚖️ **Committee** | Review queue · Allocation · Pipeline · Similarity check · Matching · Defense panels · Grades |
| 👩‍🏫 **Supervisor** (7 tiles) | My Groups (by risk) · To Review · Late Work · Defense Panels · Workload · Expertise · Archive |
| 📚 **Faculty** | Expertise & availability · Panels · Workload |
| 🗂️ **Coordinator** | Staff requests · Defense schedule · Publish grades · Archive · Announcements · Staff workload |

---

## 📱 Screenshots

Taken on a real budget phone (Infinix X625C, Android 9) with fictional data on the local Firebase emulator.

### 🎓 Student
| Sign in | Dashboard | This week | 8 tiles, live counts |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/01-login.png" width="170" alt="Sign in"> | <img src="docs/screenshots/02-student-dashboard.png" width="170" alt="Dashboard"> | <img src="docs/screenshots/03-this-week.png" width="170" alt="This week"> | <img src="docs/screenshots/04-student-tiles.png" width="170" alt="8 tiles, live counts"> |

| Workspace | Help Desk | Auto Planner | Group chat (photo + link) |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/05-workspace.png" width="170" alt="Workspace"> | <img src="docs/screenshots/06-help-desk.png" width="170" alt="Help Desk"> | <img src="docs/screenshots/07-planner.png" width="170" alt="Auto Planner"> | <img src="docs/screenshots/08-group-chat.png" width="170" alt="Group chat (photo + link)"> |

| Viva Coach | Results & badges | Group Finder | Ideas & Archive |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/09-viva-coach.png" width="170" alt="Viva Coach"> | <img src="docs/screenshots/10-results.png" width="170" alt="Results & badges"> | <img src="docs/screenshots/11-group-finder.png" width="170" alt="Group Finder"> | <img src="docs/screenshots/12-ideas.png" width="170" alt="Ideas & Archive"> |

| Updates | Orbit Assistant | My profile |
|:---:|:---:|:---:|
| <img src="docs/screenshots/13-updates.png" width="170" alt="Updates"> | <img src="docs/screenshots/14-assistant.png" width="170" alt="Orbit Assistant"> | <img src="docs/screenshots/15-profile.png" width="170" alt="My profile"> |

### 👩‍🏫 Supervisor · 🧑‍⚖️ Committee · 🗂️ Coordinator
| Supervisor dashboard | My groups (riskiest first) | What changed v1 to v2 | Proposal pipeline |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/16-supervisor-dashboard.png" width="170" alt="Supervisor dashboard"> | <img src="docs/screenshots/17-my-groups.png" width="170" alt="My groups (riskiest first)"> | <img src="docs/screenshots/19-proposal-diff.png" width="170" alt="What changed v1 to v2"> | <img src="docs/screenshots/20-pipeline.png" width="170" alt="Proposal pipeline"> |

| Coordinator dashboard | Defense schedule | Grades & reports |
|:---:|:---:|:---:|
| <img src="docs/screenshots/21-coordinator-dashboard.png" width="170" alt="Coordinator dashboard"> | <img src="docs/screenshots/22-defense-schedule.png" width="170" alt="Defense schedule"> | <img src="docs/screenshots/23-grades.png" width="170" alt="Grades & reports"> |

📄 A PDF transcript generated on the phone: [docs/samples/transcript-orbit-coders.pdf](docs/samples/transcript-orbit-coders.pdf)

---

## 🚀 Run it on your phone

<details open>
<summary><b>One-time setup</b></summary>

1. Install **Android Studio** (it brings the Android SDK and `adb`) and **Node.js**, then **open this folder once in
   Android Studio** and let Gradle sync. That writes `local.properties` with your SDK path; without it a
   command-line build stops with *"SDK location not found"*. (Or create `local.properties` yourself with one line:
   `sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk`.)
2. On the phone: *Settings → About phone →* tap **Build number** 7 times, then turn on **USB debugging**.
3. Install the Firebase tools once:
```powershell
cd tools\rules-tests; npm install; cd ..\..
```
</details>

**Every time** (PowerShell, in the project folder):

**1 · Start the local Firebase emulators.** Keep this terminal open.
```powershell
npx --prefix tools/rules-tests firebase emulators:start --only auth,firestore,storage --project demo-fyp-orbit
```
**2 · Load the demo data** (second terminal; repeat after every emulator start, because emulator data is not kept):
```powershell
node tools/seed/seed-emulator.mjs
```
```powershell
node tools/seed/seed-showcase.mjs
```
**3 · Connect the phone by USB** and forward the emulator ports (tap *Allow* on the phone). Repeat after re-plugging.
```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
```
```powershell
foreach ($p in 9099,8080,9199) { & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:$p tcp:$p }
```
**4 · Install and open** the app (icon: *FYP Orbit*):
```powershell
.\gradlew.bat installDebug -PfypOrbit.emulatorHost=127.0.0.1
```
**For the viva demo, use the fast build** (optimised like a release, about 4× smaller, opens in ~0.4 s on a budget phone):
```powershell
.\gradlew.bat installDemo -PfypOrbit.emulatorHost=127.0.0.1
```
The APK is `app/build/outputs/apk/demo/app-demo.apk`.
On the Android Studio emulator, skip step 3 and the `-P` flag (it reaches the PC at `10.0.2.2`).
The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

<details>
<summary><b>Troubleshooting</b></summary>

| Problem | Fix |
|---|---|
| "Something went wrong" at sign-in | The emulator terminal was closed: start step 1 again, then step 3 |
| Phone missing in `adb devices` | Try another cable; set USB mode to *File transfer* |
| Port 8080 already in use | An old Firestore emulator is still running: stop it, then repeat step 1 (command below) |
| 🎤 Speak in Viva Coach says "Network not connected" | Google speech needs internet: turn on WiFi |

```powershell
Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -like "*cloud-firestore-emulator*" } | ForEach-Object { Stop-Process -Id $_.ProcessId }
```
</details>

---

## 💸 Free to run

Everything uses free tools: the local Firebase Emulator Suite for development, and on a hosted project the free
**Spark** plan covers sign-in and the database. Notifications use Android WorkManager (no paid server), calendar and
email open the phone's own apps. Only file uploads (proposal PDF, task evidence) need Cloud Storage, which new
Firebase projects get only on the Blaze plan; without it, use notes and links. Set your university email domain in
`gradle.properties` (`fypOrbit.emailDomains=uet.edu.pk`) and in `firestore.rules` (`uniEmail()`).

## 🔑 Demo accounts

Fictional accounts that exist only in the local emulator. **Password for all:** the `DEV_PASSWORD` value on line 13 of
[`tools/seed/seed-emulator.mjs`](tools/seed/seed-emulator.mjs) (emulator only, never a real password).

| Role | Email | Best for showing |
|---|---|---|
| 🎓 Student · showcase | `sana.iqbal@example.edu` | Group leader, Viva Coach, Help Desk, result 76/90 A- |
| 🎓 Student · showcase | `hamza.raza@example.edu` | Late task, extension request, flagged in fair share |
| 👩‍🏫 Supervisor · showcase | `amna.siddiqui@example.edu` | Risk triage, Help Desk approvals, Auto Planner, grade sheet |
| 🎓 Students | `student.a@` · `student.b@` · `student.c@` · `student.d@example.edu` | New group, proposal v1 → v2 |
| 🧑‍⚖️ Committee | `committee@example.edu` · `committee2@example.edu` | Review, allocation, similarity, matching |
| 👩‍🏫 Supervisors | `supervisor1@example.edu` · `supervisor2@example.edu` | Panels, marks |
| 📚 Faculty | `faculty@example.edu` | Expertise, workload |
| 🗂️ Coordinator | `coordinator@example.edu` | Staff approval, defense schedule, publish grades |

The 5-minute role-switching demo is in [DEMO.md](DEMO.md).

---

## 🧱 Architecture

<p align="center"><img src="docs/assets/architecture.svg" alt="UI → ViewModel → Core → Repositories → Firebase" width="100%"></p>

- **OOP:** abstract `User` → `Student`, `Supervisor`, `Faculty`, `CommitteeMember`, `Coordinator` (each builds its own dashboard) · `UserFactory` (Factory) · `ServiceLocator` (Singleton) · `RecordListActivity`, `InsightScreenActivity`, `ChartView` (Template Method) · repository interfaces (abstraction).
- **Concurrency (Java lab):** `ChatOutbox` (wait/notifyAll producer–consumer) · `PeriodicWorker` threads · `synchronized` attendance · `AppExecutors` thread pool · Firestore transactions for capacity, bookings and extensions.
- **Security on the server:** `firestore.rules` and `storage.rules` enforce roles, ownership, supervisor capacity, defense bookings, grade publication and deadline changes; a modified app cannot bypass them.
- **No secrets in the app:** no `google-services.json`, keys or keystores in git; everything runs on the local emulator.

<details>
<summary><b>Project layout</b></summary>

```
app/src/main/java/com/fyporbit/app/
  core/             ServiceLocator, SessionManager, AppError, Callback
    validation/     input, proposal, task and defense validators (pure Java)
    security/       login attempt limiter, session guard
    concurrent/     ChatOutbox, PeriodicWorker, QR token rotation, attendance, thread pool
    insight/        TF-IDF similarity, domain classifier, summaries, trends, recommenders, Gale–Shapley
    schedule/       DefenseScheduler (30-minute slots, clash detection)
    grading/        Criterion, GradeCalculator (17/20 rule, letter scale)
    analytics/      deadline radar, readiness, badges, fair share, risk triage, workload
    assistant/      Orbit Assistant intents, Smart tools
    chat/           chat timeline (day separators, grouped bubbles)
    viva/           Viva Coach: question bank, answer coach, session
    support/        Help Desk policy (who may do what)
    plan/           Auto Planner (phases + pace forecast)
  data/model/       User hierarchy, Group, Proposal(+Revision/Review), Task, Milestone, Defense, SupportItem …
  data/repository/  interfaces + Firestore implementations
  ui/               auth · dashboard · group · proposal · committee · supervisor · faculty · coordinator ·
                    workspace · chat · meetings · announcements · insight · grading · report (PDF) ·
                    assistant · viva · help · plan · chart · widget (Aurora motion) · common · base
tools/seed/         emulator seed + showcase data (fictional)
tools/rules-tests/  Firestore + Storage security rules tests (own emulator, never wipes dev data)
```
</details>

---

## ✅ Tests and evidence

| Check | Command | Result |
|---|---|---|
| Unit tests | `.\gradlew.bat testDebugUnitTest` | **130 / 130** |
| Security rules | `cd tools\rules-tests; npm test` | **52 / 52** |
| Device tests (phone) | `.\gradlew.bat connectedDebugAndroidTest -PfypOrbit.emulatorHost=127.0.0.1` | **7 / 7** on Infinix X625C |
| Lint | `.\gradlew.bat lintDebug` | **No issues** |

Still pending (needs a second phone, a person or a hosted project): two-phone video call, camera QR scan,
a spoken Viva answer, hosted Firebase, a teammate repeating the setup. Steps for each are in TEST_RESULTS.md. Details and dates: [TEST_RESULTS.md](TEST_RESULTS.md).

---

## 📚 Documents

| Document | What it is for |
|---|---|
| [DEMO.md](DEMO.md) | 5-minute role-switching demo and one exercise per module |
| [VIVA.md](VIVA.md) | Viva question bank with Roman Urdu answers and the file to open |
| [TEST_RESULTS.md](TEST_RESULTS.md) | Every automated and manual check, with dates and what is pending |
| [PROGRESS.md](PROGRESS.md) | Phase-by-phase log and where to resume |
| [docs/HANDOFF_INDEX.md](docs/HANDOFF_INDEX.md) | One handoff per feature: code trace, exercise, viva questions |
| [docs/JAVA_LAB_CONCEPTS.md](docs/JAVA_LAB_CONCEPTS.md) | Where each Java lab topic (threads, OOP, patterns) lives in the code |
| [docs/DEMO_ACCOUNTS.md](docs/DEMO_ACCOUNTS.md) | How to repeat the live sign-up and staff-approval demo |
| [FYP_Orbit_Handbook.md](FYP_Orbit_Handbook.md) | Requirements, data model, security and AI plan |
| [CLAUDE.md](CLAUDE.md) | Phase plan and working rules for the coding agent |

<p align="center"><sub>All names, emails and records are fictional (<code>example.edu</code>). Built with Java, XML and Firebase.</sub></p>
