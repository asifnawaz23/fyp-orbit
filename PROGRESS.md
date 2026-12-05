# Development log

Current state: **P0, P1 and P2 implemented and verified** on the PC, the Firebase Emulator Suite and the
Android emulator (Pixel_7 AVD, Android 16). On a physical phone (Infinix X625C, Android 9) login and dashboard are verified; the P2 flow by hand and hosted Firebase remain Pending.
Next work: P3 (group workspace, tasks, milestones, weekly remarks, task review, live charts).

| Date | Phase | Command or action | Observed result | Remaining work |
|---|---|---|---|---|
| 2026-12-05 | Setup | Scaffolded Java/XML app `com.fyporbit.app`, Gradle 8.11.1 wrapper, AGP 8.9.1, compileSdk 36, minSdk 24, JDK = Android Studio JBR 21 | Gradle sync OK | — |
| 2026-12-05 | P0 | `.\gradlew.bat assembleDebug` | BUILD SUCCESSFUL, `app/build/outputs/apk/debug/app-debug.apk` (11.4 MB) | Phone check |
| 2026-12-05 | P0/P1 | `.\gradlew.bat testDebugUnitTest` | 28 tests, 0 failures | — |
| 2026-12-05 | P0/P1 | `.\gradlew.bat lintDebug` | 0 errors, 0 warnings (after fixing 1 RecyclerView error and 3 warnings) | — |
| 2026-12-05 | P1 | `cd tools/rules-tests; npm test` (Firestore emulator 1.19.8) | 5/5 rules tests pass | — |
| 2026-12-05 | P1 | `node tools/seed/seed-emulator.mjs` on local Auth + Firestore emulators | 7 fictional accounts seeded | — |
| 2026-12-05 | P1 | REST checks against emulator with real ID tokens | committee reads own profile 200 (role=committee); student reads committee profile 403; student PATCH role→committee 403; wrong password 400 INVALID_PASSWORD | — |
| 2026-12-05 | P0 | Start Android emulator `Pixel_7` | **FAILED**: "not enough disk space" — C: drive has 1.2 GB free | Free space (≈8 GB) or use the physical Pixel 7 |
| 2026-12-05 | P0 | `.\gradlew.bat connectedDebugAndroidTest` (`LoginActivityTest`) | Pending at that time (no device) → later PASS on AVD, see below | — |
| 2026-12-05 | P1 | Hosted Firebase project | **Pending** — owner creates project and `google-services.json` | — |
| 2026-12-05 | P2 | Rules tests `cd tools/rules-tests; npm test` (Firestore + Storage emulators) | 19/19 pass: profiles, create/join group, invite listing denied, full group, v1→changes→v2→approve, revisions immutable, stale review refused, self-approval refused, group isolation, assignment, cap enforced, last-slot race (exactly one wins), reassignment revokes old supervisor, PDF type/size/outsider/frozen rules | — |
| 2026-12-05 | P2 | `.\gradlew.bat testDebugUnitTest` | 49 tests, 0 failures (new: ProposalModelTest 12, ProposalValidatorTest 9) | — |
| 2026-12-05 | P2 | `.\gradlew.bat lintDebug` | 0 errors, 0 warnings (fixed DefaultLocale ×2, UselessParent ×3, TooDeepLayout ×1) | — |
| 2026-12-05 | P0+P2 | Android emulator started after disk space rose to 2.6 GB (`emulator -avd Pixel_7 -read-only`) | Booted Android 16 | — |
| 2026-12-05 | P0+P2 | `.\gradlew.bat connectedDebugAndroidTest` on Pixel_7 AVD + local Firebase emulators + seed | 2/2 pass: `LoginActivityTest.emptyEmail_showsInlineError`, `P2FlowTest.studentCommitteeSupervisorFlow` (2 new students, join retry, v1 with PDF, duplicate refused, changes requested, v2, stale review refused, approve, assign within cap, supervisor sees group) | — |
| 2026-12-05 | P2 | Manual walk-through on the AVD via adb (screenshots taken) | Login 3D screen, inline errors, student dashboard, create group, proposal form validation, submit v1, committee queue → request changes, student sees remark + Revise (pre-filled) → v2, committee approve → allocation dialog with live loads (0/3, 1/3) → assign → supervisor2 sees group | — |
| 2026-12-05 | P2 | Bug found in walk-through: "You are not allowed to do this." right after creating a group | Cause: listener reacted to the local unconfirmed write. Fixed in `FirestoreGroupRepository.observeMyGroup` (ignore pending writes, listen with `MetadataChanges.INCLUDE`); re-verified on AVD, error gone | — |
| 2026-12-05 | P0+P1 | **Physical phone** Infinix X625C, Android 9 (API 28), USB: `adb reverse` 9099/8080/9199, `.\gradlew.bat installDebug -PfypOrbit.emulatorHost=127.0.0.1` | Installed; 3D login renders; with keyboard open email, password and Sign in stay visible; `student.a@example.edu` signs in through the laptop's emulators and reaches the Student dashboard; no crash in logcat | Full P2 flow by hand on the phone |
| 2026-12-05 | P2 | PDF chosen through the phone's file picker | **Pending** manual check (upload path covered by `P2FlowTest` with a file URI) | Teammate on a phone |

Last working screen: supervisor2 → Assigned groups → "Web Wizards 2" (AVD).
First failing check: none open. Pending: P2 flow by hand on the physical phone, PDF picker by hand, hosted Firebase/Storage (Blaze decision by owner).
Environments: local PC builds, Firebase Emulator Suite (demo-fyp-orbit), Android emulator. Physical phone: Infinix X625C (Android 9) over USB. No hosted service used yet.
