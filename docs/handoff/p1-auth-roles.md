# Handoff — P1 Authentication, five role profiles, session and security

## 1. Problem, user and what they see
Each person must land on the right dashboard and must not be able to give themselves more power.
Students can self-register (student role only). Committee, supervisor, faculty and coordinator
accounts are created by a trusted admin. After sign-in the user sees a dashboard with their
initials, greeting, role chip, a "Today's focus" line and module cards that belong to their role.
Cards for modules not built yet say "Arrives in P2/P3…" and do not pretend to work.

## 2. One action traced — committee member signs in
| Step | Exact location |
|---|---|
| Widget | `signInButton` in `app/src/main/res/layout/activity_login.xml` |
| Activity | `LoginActivity.submit()` → `LoginViewModel.signIn()` |
| Repository | `AuthRepository.signIn()` implemented by `data/repository/FirebaseAuthRepository.java` → Firebase Auth `signInWithEmailAndPassword` |
| Profile read | `FirestoreUserRepository.loadProfile()` reads Firestore `users/{uid}` |
| OOP | `UserFactory.fromMap()` returns a `CommitteeMember` (subclass of abstract `User`) |
| Session | `SessionManager.start(user)` (LiveData) |
| Next screen | `DashboardActivity.render()` calls `user.getDashboardTiles()` / `user.getFocusLine()` — polymorphism, no if/else on role |

## 3. Example records (fictional)
`users/Xy12` before: does not exist. Student sign-up writes:
```json
{ "role": "student", "name": "Ayesha Khan", "email": "student.a@example.edu",
  "skills": [], "active": true, "createdAt": "<server time>" }
```
- Permission check: the same request with `"role": "committee"` is **rejected** by `firestore.rules`
  (verified by `tools/rules-tests`, test "student cannot self-assign committee role").
- Later update `{ "role": "coordinator" }` is rejected; `{ "name": "Ayesha K." }` is allowed.
- Missing profile → `ProfileException.MISSING`, the app signs the account out and shows a message.
- `active: false` → "This account has been deactivated by the department."

## 4. Security built in
| Threat | Protection | Code |
|---|---|---|
| Student makes self committee | Firestore rules allow create only with role `student`; role is immutable | `firestore.rules` |
| Reading other people's profiles | Rules: `get` only if `request.auth.uid == uid`; `list` denied | `firestore.rules` |
| Password guessing | 5 wrong tries → lock 30 s, then 60 s, 120 s … max 15 min; survives app restart. Firebase also throttles server-side | `core/security/LoginAttemptLimiter.java` |
| Finding which emails exist | Wrong password and unknown user show the same message | `data/repository/FirebaseErrorMapper.java` |
| Phone left unlocked | Auto sign-out after 15 min without touch | `core/security/SessionGuard.java`, `ui/base/SecureActivity.java` |
| Data left for next account | Firestore memory-only cache; `SessionManager.clear()` on logout; tasks cleared | `FypOrbitApp.java`, `SecureActivity.signOutAndGoToLogin()` |
| Screenshots / recent-apps preview | `FLAG_SECURE` in release builds | `SecureActivity.onCreate()` |
| Plain HTTP sniffing | HTTPS only in release; HTTP only to emulator hosts in debug | `res/xml/network_security_config.xml`, `src/debug/res/xml/...` |
| Backup extraction | `allowBackup=false`, backup rules exclude everything | `AndroidManifest.xml` |
| Reverse engineering | R8 minify + resource shrinking, debug logs stripped in release | `app/build.gradle`, `proguard-rules.pro` |
| Secrets in git | `google-services.json`, keystores, service accounts ignored | `.gitignore` |
| Half-created accounts | If profile write fails after sign-up, the Auth user is deleted | `FirebaseAuthRepository.signUpStudent()` |
| Duplicate taps | ViewModel ignores Sign in while a request is running; button disabled | `LoginViewModel.signIn()` |

## 5. Setup — local (no cloud) vs hosted
**Local (default for debug):** `gradle.properties` → `fypOrbit.useEmulator=true`.
1. `cd tools/rules-tests` then `npm install` (once; installs Firebase CLI locally).
2. From the project root: `npx --prefix tools/rules-tests firebase emulators:start --only auth,firestore --project demo-fyp-orbit`
3. In a second terminal: `node tools/seed/seed-emulator.mjs` → creates 7 fictional accounts (password in `DEV_PASSWORD` inside that file).
4. Android emulator reaches the PC at `10.0.2.2` (default). For a USB phone:
   `adb reverse tcp:9099 tcp:9099`, `adb reverse tcp:8080 tcp:8080`, and set `fypOrbit.emulatorHost=127.0.0.1`.
5. Emulator UI: http://127.0.0.1:4000 shows Auth users and Firestore documents.

**Hosted:** create a Firebase project, register Android app `com.fyporbit.app`, put `google-services.json`
in `app/` (never commit it), enable Email/Password, create Firestore, deploy rules with
`npx --prefix tools/rules-tests firebase deploy --only firestore:rules --project <id>`,
set `fypOrbit.useEmulator=false`. Staff profiles must be created by a trusted admin (Console or Admin SDK).

Recovery: "No connection" → check emulator is running / host setting; "Profile incomplete" → fix the
document in the Emulator UI; locked login → wait for the countdown.

## 6. Repeatable exercise
Accounts (fictional, from `tools/seed/seed-emulator.mjs`): `student.a@example.edu`, `committee@example.edu`,
`supervisor1@example.edu`, `faculty@example.edu`, `coordinator@example.edu`.
1. Start emulators and seed (section 5).
2. Sign in as `committee@example.edu` → expect chip **Committee**, first card **Review Queue**.
3. Tap the sign-out icon → confirm → back on login.
4. Sign in as `student.a@example.edu` → chip **Student**, first card **My Group**; no committee data visible.
5. Close the app fully and reopen → splash, then straight to the student dashboard (session restored).
6. Sign out, enter a wrong password 5 times → countdown "Try again in 30 s".
7. Tap "Create an account", register `new.student@example.edu` → lands as **Student**. Check Emulator UI
   → Firestore `users/<uid>.role == "student"`.

## 7. Viva questions (Roman Urdu answers)
1. **Role Firestore mein kyun aur rules kyun? App mein dropdown kyun nahi? (why this design?)**
   App ko hacker modify kar sakta hai; asal faisla server ke rules karte hain. Sign-up par role hamesha "student".
2. **OOP kahan hai?** `User` abstract class; `Student`, `Supervisor`, `Faculty`, `CommitteeMember`, `Coordinator` inherit karte hain; `getDashboardTiles()` har class ka apna (polymorphism); fields private (encapsulation); `UserFactory` factory pattern.
3. **Failure case: profile document hi na ho to?** `UserFactory` `ProfileException.MISSING` deta hai, repository sign-out karti hai, login par message aata hai.
4. **Account switch par purana data kyun nahi dikhta?** Firestore memory cache, logout par `SessionManager.clear()` aur activity stack clear.
5. **Code kahan kholen?** `firestore.rules`, `app/src/main/java/com/fyporbit/app/data/model/UserFactory.java`, `core/security/LoginAttemptLimiter.java`.

## 8. Evidence and limitations
| Check | Result |
|---|---|
| `.\gradlew.bat testDebugUnitTest` | PASS (28 P1 tests within the 49 total) |
| Firestore rules tests `cd tools/rules-tests; npm test` | PASS (4 P1 profile tests within the 19 total) |
| `.\gradlew.bat lintDebug` | PASS, 0 issues |
| Seed script against emulator | see PROGRESS.md |
| Sign-in on Android emulator | PASS — student, committee and supervisor accounts reached their dashboards; sign-out returned to login (Pixel_7 AVD) |
| Physical phone (Infinix X625C, Android 9, USB) | PASS 2026-12-05 — student signs in via `adb reverse` to laptop emulators and reaches dashboard |
| Hosted Firebase project | **Pending** — owner must create it |

Limitations: staff cannot yet read other users (added with P2 needs). Faculty profile editing UI
arrives in P2. Password reset email is not built yet.
