# FYP Orbit: test results

All tests use **fictional data** on the **local Firebase Emulator Suite** (project `demo-fyp-orbit`); nothing ran
against a hosted Firebase project. Dates are when the check was last run. The detailed log is in [PROGRESS.md](PROGRESS.md).

## Automated
| Suite | Command (project root unless noted) | Last result | Date |
|---|---|---|---|
| Unit tests (JVM) | `.\gradlew.bat testDebugUnitTest` | **130 / 130 pass** | 2026-12-12 |
| Firestore + Storage security rules | `cd tools\rules-tests; npm test` (starts its own emulator on ports 8180/9299) | **52 / 52 pass** | 2026-12-09 |
| Lint | `.\gradlew.bat lintDebug` | **No issues** | 2026-12-09 |
| Debug build | `.\gradlew.bat assembleDebug` | BUILD SUCCESSFUL → `app/build/outputs/apk/debug/app-debug.apk` | 2026-12-09 |
| Device tests | `.\gradlew.bat connectedDebugAndroidTest -PfypOrbit.emulatorHost=127.0.0.1` (needs `adb reverse` 9099/8080/9199 for a USB phone) | see below | |

### Device test history
| Device | Tests | Result | Date |
|---|---|---|---|
| Infinix X625C (Android 9) | Login, P2, P3, P4, P5 | **5/5 pass** (0 skipped) | 2026-12-06 |
| Pixel 7 emulator (Android 16) | Login, P2, P3, P4, P5 (P2/P3 with their own supervisors) | **5/5 pass** (0 skipped) | 2026-12-08 |
| Pixel 7 emulator (Android 16) | P6FlowTest | **1/1 pass** | 2026-12-08 |
| Infinix X625C (Android 9) | Login, P2, P3, P4, P5, P6 (after the emulator restart) | **6/6 pass** (0 skipped, 2 m 32 s) | 2026-12-09 |
| Infinix X625C (Android 9) | Login, P2–P6 + **UsabilityFlowTest** (leave, hand-over, remove, stale link cleared, task edit, outsider refused, notice delivered and marked read) | **7/7 pass** (0 skipped, 2 m 10 s) | 2026-12-12 |
| Infinix X625C (Android 9) | all 6 | **Not valid: environment.** The Firebase CLI hosting the Auth and Storage emulators had stopped (Firestore kept running), so 5 tests failed with "UNKNOWN" at sign-in. **Re-run Pending** after restarting the emulators (see README → Setup) | 2026-12-08 |

### What the automated tests prove (selection)
| Requirement (CLAUDE.md) | Proof |
|---|---|
| Empty email shows an inline error | `LoginActivityTest` |
| Only the group leader submits / revises the proposal and uploads its PDF | rules `P2 leader-only`, `NewToolsTest.onlyTheLeaderMaySubmitTheProposal` |
| Student cannot self-assign committee rights | rules tests P1, `UserFactoryTest` |
| v1 → remark → v2 → approval, both revisions kept; last slot race respects cap 3 | `P2FlowTest`, rules "last-slot race (exactly one wins)" |
| 2 approved of 5 = 40 % approved tasks | `WorkspaceModelTest`, `P3FlowTest` |
| Repeat QR scan gives one attendance record | `ConcurrencyLabTest` (64 threads → 1), rules P4, `P4FlowTest` |
| Near match vs unrelated project with source and reason | `InsightEngineTest` (81 % vs 7 %), `P5FlowTest` |
| Overlapping panel bookings surface a conflict | `P6AndFeaturesTest`, rules P6 defense, `P6FlowTest` (server CONFLICT) |
| 8/10 + 9/10 export as 17/20 | `P6AndFeaturesTest.equalPointScoresExportAsSeventeenOutOfTwenty` |
| Student cannot move own deadline; extension approval moves it only to the requested date | rules `HELP extension` |
| Viva answers coached from the student's own proposal | `NewToolsTest` |
| Unpublished grades stay restricted | rules P6 grades (student cannot read `gradeSheets/`), `P6FlowTest` (PERMISSION_DENIED) |

## Manual checks
| Check | Device | Result |
|---|---|---|
| Login, sign-up, staff request → approval live | Infinix | Done (see `docs/DEMO_ACCOUNTS.md`) |
| Splash on every app start (cold + warm) | Infinix | Done |
| P5 Idea Lab / archive / insights | Infinix | Done |
| P6 defense list, grade sheet 76/90 A-, PDF transcript opened | Infinix | Done (`docs/samples/transcript-orbit-coders.pdf`) |
| Assistant, chat, radar, results (Aurora UI) | Pixel 7 emulator | Done |
| Viva Coach (typed answers 4% → 92%, follow-up, next question), Help Desk (stuck → reply & resolve; Hamza's extension → Amna approves → task due Dec 7 ➡️ Dec 12 in Workspace; to-do → Sana marks fixed), supervisor list "🆘 2 in Help Desk", Auto Planner (held defense, 6 phases) | Infinix | Done 2026-12-09 (`docs/screenshots/09-viva-coach.png`, `06-help-desk.png`, `07-planner.png`) |
| Viva Coach spoken answer | Infinix | **Pending**: the Speak button opens Google speech, which needs internet (phone was offline) and a person speaking |
| Usability round (forgot password, counts, bell, Group Finder, supervisor inbox, quick remarks, Updates) | Infinix | Done 2026-12-12 |
| Chat link + photo, committee counts | Pixel 7 emulator | Done 2026-12-12 |
| Revision diff card on a real v1 → v2 proposal | Infinix | Done 2026-12-12 (`docs/screenshots/19-proposal-diff.png`) |
| Scrolling speed after the lite-motion pass | Infinix | Done 2026-12-12: median frame 81 ms → 34 ms; cold start 1.7–1.9 s |
| Background phone notification | Infinix | Done 2026-12-12: app sent to background 21:05:19, notification shown 21:19:02 (WorkManager, ~14 min) |
| Fast demo build (`assembleDemo`, R8, not debuggable) | Infinix | Done 2026-12-12: 4 MB APK, cold start ~0.4 s, scroll median frame 12 ms, every student screen opened with no crash |
| Fresh clone of the GitHub repo, build + unit tests | Laptop | Done 2026-12-12: builds once `local.properties` exists (README now says so); 130/130 unit tests |
| Proposal PDF picked through the phone's file picker | — | **Pending** |
| Two-device Jitsi call | — | **Pending** (needs two phones) |
| QR attendance scanned with the real camera | — | **Pending** |
| Push notifications (FCM) | — | **Pending** (needs hosted Firebase + Cloud Functions) |
| Second team member repeats setup + student → committee → supervisor flow from README | — | **Pending** (owner: a teammate) |
| Hosted Firebase project (`google-services.json`) | — | **Pending** (owner decision: Blaze plan) |

## Still to do by hand (needs people or hardware)
| Check | How | Owner |
|---|---|---|
| Two-phone video call | Two phones signed in to the same group → Meetings → the live meeting → **Join video call** on both (needs internet) | team member with a second phone |
| QR attendance with the real camera | Supervisor phone: open a live meeting → **Start attendance QR**; student phone: **Scan attendance QR** and point the camera at it; scan again → still one record | two phones |
| Spoken Viva answer | WiFi on → Viva Coach → **Speak** → answer aloud → **Check my answer** | any student |
| Hosted Firebase (examiners install on their own phone) | Create a free Firebase project, add `app/google-services.json`, deploy `firestore.rules`; file uploads need the Blaze plan | project owner |
| A teammate repeats the README setup on their laptop | Follow README → *Run it on your phone* and the 5-minute flow in DEMO.md | team member |
