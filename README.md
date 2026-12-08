# FYP Orbit

Native Android app (Java + XML + Firebase) that follows one university Final Year Project from
group formation to defense and archive. Roles: Student, Committee, Supervisor, Faculty, Coordinator.

**Status:** P0 (3D animated login), P1 (auth, five roles, session security) and P2 (groups, invite codes,
versioned proposals with PDFs, committee review, capacity-safe supervisor allocation) and P3 (workspace, tasks with
evidence, milestones, weekly remarks, live donut/bar charts) are built and verified on the Android emulator and a
physical phone (Infinix X625C) with the local Firebase Emulator Suite. **P4** (group chat, announcements, meetings
with Jitsi calls, reminders, rotating-QR attendance, summaries), the **staff registration portal** and the
**redesign** (welcome splash, student-orbit logo, light/dark mode) are built; `P4FlowTest` passes on the phone.
**P5** (archive with filters, topic trends, explained similarity and supervisor recommendations, Idea Lab, advisory
Gale–Shapley matching; on-device, no AI provider) is built; the device suite passes 5/5 on the phone.
Java lab topics (threads, synchronization, wait/notifyAll, executors, optimization) are mapped in
[docs/JAVA_LAB_CONCEPTS.md](docs/JAVA_LAB_CONCEPTS.md). See [PROGRESS.md](PROGRESS.md).

| Document | Purpose |
|---|---|
| [PROGRESS.md](PROGRESS.md) | What is done, actual test results, where to resume |
| [docs/DEMO_ACCOUNTS.md](docs/DEMO_ACCOUNTS.md) | Users signed up live through the app, and how to repeat the sign-up demo |
| [docs/HANDOFF_INDEX.md](docs/HANDOFF_INDEX.md) | One handoff per feature: code trace, exercise, viva questions |
| [CLAUDE.md](CLAUDE.md) | Phase plan and rules for the coding agent |
| [FYP_Orbit_Handbook.md](FYP_Orbit_Handbook.md) | Full requirements, data model, security and AI plan |
| TEST_RESULTS.md, VIVA.md, DEMO.md | Added at P7 |

APK (after building): `app/build/outputs/apk/debug/app-debug.apk`

## Current look: "Aurora" UI (Pixel 7 emulator, Android 16 · fictional data)
Animated aurora background on every screen, gradient headlines that slowly flow, vivid gradient buttons and module icons,
springy press on every button and card, rise-in lists, smooth screen transitions, count-up charts and confetti on
success (group created, proposal/task approved, QR check-in, archive, staff approval). Animations follow the phone's
own "remove animations" setting.

| Login (light) | Dashboard (light) | Dashboard (dark) | Modules (dark) | Archive (dark) | Confetti on success |
|---|---|---|---|---|---|
| <img src="docs/screenshots/aurora-login-light.png" width="130"> | <img src="docs/screenshots/aurora-dashboard-light.png" width="130"> | <img src="docs/screenshots/aurora-dashboard-dark.png" width="130"> | <img src="docs/screenshots/aurora-modules-dark.png" width="130"> | <img src="docs/screenshots/aurora-archive-dark.png" width="130"> | <img src="docs/screenshots/aurora-confetti.png" width="130"> |

## More screens (physical phone Infinix X625C, Android 9 · fictional data)
Layouts are current; these were captured just before the Aurora colour update (flat background, black buttons).

### Start, sign in and sign up
| Welcome splash | Login (dark) | Login (light) | Student sign-up | New student's dashboard |
|---|---|---|---|---|
| <img src="docs/screenshots/redesign-welcome.png" width="150"> | <img src="docs/screenshots/login-dark.png" width="150"> | <img src="docs/screenshots/redesign-login-light.png" width="150"> | <img src="docs/screenshots/signup-student.png" width="150"> | <img src="docs/screenshots/signup-student-dashboard.png" width="150"> |

### Staff portal and dashboards
| Teacher requests access | Coordinator approves | Approved supervisor (light) | Coordinator dashboard | Student dashboard (light) |
|---|---|---|---|---|
| <img src="docs/screenshots/staff-request-form.png" width="150"> | <img src="docs/screenshots/staff-requests-coordinator.png" width="150"> | <img src="docs/screenshots/supervisor-dashboard-light.png" width="150"> | <img src="docs/screenshots/coordinator-dashboard.png" width="150"> | <img src="docs/screenshots/redesign-dashboard-light.png" width="150"> |

### P2-P4: proposals, allocation, workspace, chat
| Proposal pipeline | Supervisor allocation | Supervisor comparison | Workspace donut (40%) | Task list | Group chat |
|---|---|---|---|---|---|
| <img src="docs/screenshots/pipeline-donut.png" width="130"> | <img src="docs/screenshots/allocation.png" width="130"> | <img src="docs/screenshots/supervisor-groups-bars.png" width="130"> | <img src="docs/screenshots/workspace-donut.png" width="130"> | <img src="docs/screenshots/task-list.png" width="130"> | <img src="docs/screenshots/group-chat.png" width="130"> |

### P5: archive and explained insights
| Idea Lab near match | Starter ideas | Archive filter | Topic Trends | Proposal insights | Supervisor fit | Advisory matching |
|---|---|---|---|---|---|---|
| <img src="docs/screenshots/p5-idea-lab-near-match.png" width="115"> | <img src="docs/screenshots/p5-idea-lab-ideas.png" width="115"> | <img src="docs/screenshots/p5-archive-filter.png" width="115"> | <img src="docs/screenshots/p5-topic-trends.png" width="115"> | <img src="docs/screenshots/p5-insights-similarity.png" width="115"> | <img src="docs/screenshots/p5-insights-supervisors.png" width="115"> | <img src="docs/screenshots/p5-advisory-matching.png" width="115"> |

The logo is a student in a graduation cap with an orbit ring around them: the project circles the student from
GROUP to ARCHIVE, and the dashboard orbit highlights the stage the student is on. The orbit splash plays every time
the app is opened from its icon (see `ui/auth/WelcomeActivity.java`).

## Tech stack
Java 17 · XML Views · Material 3 · ViewBinding · ViewModel + LiveData · Firebase Auth + Firestore ·
Firebase Emulator Suite for local development · JUnit · Espresso · Node rules tests.

## Project layout (OOP)
```
app/src/main/java/com/fyporbit/app/
  FypOrbitApp.java            Firebase start-up (emulator or hosted)
  core/                       ServiceLocator (singleton), SessionManager, AppError, Callback
  core/validation/            InputValidator, ValidationResult  (pure Java, unit tested)
  core/security/              LoginAttemptLimiter, SessionGuard, Clock, AttemptStore
  data/model/                 abstract User → Student, Supervisor, Faculty, CommitteeMember, Coordinator; Role; UserFactory
  data/model/ (P2)            Group, Proposal, ProposalRevision, ProposalReview, ProposalStatus, SupervisorLoad …
  data/repository/            Auth / User / Group / Proposal / Allocation interfaces + Firebase implementations
  ui/base/SecureActivity      shared security for every screen
  ui/auth/                    LoginActivity, SignUpActivity, ViewModels, AuthUiState
  ui/dashboard/               DashboardActivity, TileAdapter, ModuleRouter
  ui/group, ui/proposal       GroupActivity, ProposalFormActivity, ProposalDetailActivity (+ ViewModels)
  ui/committee, ui/supervisor ReviewQueueActivity, AllocationActivity, SupervisedGroupsActivity
  ui/faculty, ui/common       ExpertiseActivity; RecordListActivity (template), RecordAdapter, ActionState
  ui/workspace/               WorkspaceActivity, TaskDetailActivity (+ ViewModels), TaskAdapter
  ui/chart/                   ChartView (abstract, Template Method) → DonutChartView, BarChartView
  ui/widget/                  OrbitView (particle orbit + journey stages), TiltCardView, Motion
  core/concurrent/            PeriodicWorker (Thread), MeetingCountdown, QrTokenRotator, AttendanceRegister
                              (synchronized), ChatOutbox (wait/notifyAll), AppExecutors (thread pool)
  ui/auth/ (staff)            WelcomeActivity (launcher), StaffRegisterActivity; ui/coordinator/StaffRequestsActivity
  ui/chat, ui/meetings        ChatActivity/ViewModel, MeetingsActivity, MeetingDetailActivity, QrBitmaps, MeetingReminders
  ui/announcements            AnnouncementsActivity (audience-scoped)
  core/insight/               TfIdfIndex, SimilarityChecker, DomainClassifier, ExtractiveSummarizer, TopicTrends,
                              SupervisorRecommender, ProjectRecommender, IdeaGenerator, StableMatcher, ArchiveFilter
  ui/insight/                 InsightScreenActivity (template) → Archive, ArchiveDetail, ProposalInsights, Trends, Ideas, Matching
```

## Setup on Windows
1. Install Android Studio. Open this folder. Let Gradle sync.
2. Build and test from the project root:
```powershell
.\gradlew.bat assembleDebug
```
```powershell
.\gradlew.bat testDebugUnitTest
```
```powershell
.\gradlew.bat lintDebug
```
3. Local Firebase (no cloud account needed). Needs Node.js and Java:
```powershell
cd tools\rules-tests; npm install; npm test; cd ..\..
```
```powershell
npx --prefix tools/rules-tests firebase emulators:start --only auth,firestore,storage --project demo-fyp-orbit
```
   In a second terminal:
```powershell
node tools/seed/seed-emulator.mjs
```
   (`--reset` first wipes the emulator data, e.g. after running the rules tests.)
4. Run the app on the Android emulator (it reaches the PC at 10.0.2.2). For a USB phone:
```powershell
adb reverse tcp:9099 tcp:9099; adb reverse tcp:8080 tcp:8080; adb reverse tcp:9199 tcp:9199
```
   and set `fypOrbit.emulatorHost=127.0.0.1` in `gradle.properties`.
5. Device tests (emulator + Firebase emulators running and seeded):
```powershell
.\gradlew.bat connectedDebugAndroidTest
```
6. Hosted Firebase: see section 5 of [docs/handoff/p1-auth-roles.md](docs/handoff/p1-auth-roles.md).
   Never commit `app/google-services.json`.

All accounts and records in the seed script are fictional (`example.edu`).
