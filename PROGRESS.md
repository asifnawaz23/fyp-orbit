# Development log

Current state: **P0 and P1 implemented in code and verified on the PC.** Phone/emulator checks pending.
Next work: P2 (groups, proposals, revisions, committee review, supervisor assignment).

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
| 2026-12-05 | P0 | `.\gradlew.bat connectedDebugAndroidTest` (`LoginActivityTest`) | **Pending** — no device available | Run after a device is connected |
| 2026-12-05 | P1 | Hosted Firebase project | **Pending** — owner creates project and `google-services.json` | — |

Last working screen: not yet observed on a device (APK built).
First failing check: Android emulator start (disk space), not an app failure.
Environments: local PC builds and Firebase Emulator Suite only. No hosted service or physical device used yet.
