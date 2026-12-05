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
| [docs/HANDOFF_INDEX.md](docs/HANDOFF_INDEX.md) | One handoff per feature: code trace, exercise, viva questions |
| [CLAUDE.md](CLAUDE.md) | Phase plan and rules for the coding agent |
| [FYP_Orbit_Handbook.md](FYP_Orbit_Handbook.md) | Full requirements, data model, security and AI plan |
| TEST_RESULTS.md, VIVA.md, DEMO.md | Added at P7 |

APK (after building): `app/build/outputs/apk/debug/app-debug.apk`

## Redesign on a physical phone (Infinix X625C, Android 9)
| Welcome splash | Login (light) | Dashboard (dark) | Dashboard (light) |
|---|---|---|---|
| <img src="docs/screenshots/redesign-welcome.png" width="160"> | <img src="docs/screenshots/redesign-login-light.png" width="160"> | <img src="docs/screenshots/redesign-dashboard-dark.png" width="160"> | <img src="docs/screenshots/redesign-dashboard-light.png" width="160"> |

The logo is a student in a graduation cap with an orbit ring around them: the project circles the student from
GROUP to ARCHIVE, and the dashboard orbit highlights the stage the student is on.

### P5 on the phone
| Idea Lab near match | Archive filter | Topic Trends | Proposal insights | Supervisor fit |
|---|---|---|---|---|
| <img src="docs/screenshots/p5-idea-lab-near-match.png" width="150"> | <img src="docs/screenshots/p5-archive-filter.png" width="150"> | <img src="docs/screenshots/p5-topic-trends.png" width="150"> | <img src="docs/screenshots/p5-insights-similarity.png" width="150"> | <img src="docs/screenshots/p5-insights-supervisors.png" width="150"> |

## Earlier screens (Android emulator, before the redesign)
| Login | Student dashboard | Changes requested | History | Allocation |
|---|---|---|---|---|
| <img src="docs/screenshots/login.png" width="160"> | <img src="docs/screenshots/student-dashboard.png" width="160"> | <img src="docs/screenshots/changes-requested.png" width="160"> | <img src="docs/screenshots/proposal-history.png" width="160"> | <img src="docs/screenshots/allocation.png" width="160"> |

### P3 live charts on a physical phone (Infinix X625C, Android 9)
| Workspace donut | Task list | Supervisor comparison | Committee pipeline |
|---|---|---|---|
| <img src="docs/screenshots/phone-workspace-donut.png" width="160"> | <img src="docs/screenshots/phone-task-list.png" width="160"> | <img src="docs/screenshots/phone-supervisor-bars.png" width="160"> | <img src="docs/screenshots/phone-pipeline.png" width="160"> |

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
