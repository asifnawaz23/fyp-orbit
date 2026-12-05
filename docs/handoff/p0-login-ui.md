# Handoff — P0 Futuristic login screen and field validation

## 1. Problem, user and what they see
Every role enters FYP Orbit through one secure login. The user sees a dark "deep space" screen with a
3D animated orbit (glowing core, planets moving on tilted orbits, twinkling stars), the gradient
title **FYP ORBIT**, and a glass card that flips in with a 3D animation. The card tilts toward the
finger. Empty or invalid fields show an inline red error under the field and the card shakes.

## 2. One action traced end to end — tap **Sign in** with an empty email
| Step | Exact location |
|---|---|
| Widget | `signInButton` in `app/src/main/res/layout/activity_login.xml` |
| Click handler | `LoginActivity.setupForm()` → `submit()` in `app/src/main/java/com/fyporbit/app/ui/auth/LoginActivity.java` |
| Logic | `LoginViewModel.signIn()` in `ui/auth/LoginViewModel.java` |
| Validation | `InputValidator.validateLogin()` in `core/validation/InputValidator.java` returns `email → "Email is required"` |
| State | `AuthUiState.invalid(...)` (`ui/auth/AuthUiState.java`) |
| Render | `LoginActivity.render()` sets `emailLayout.setError(...)` and calls `Motion.shake(loginCard)` |
| Persisted record | None. Nothing is sent to Firebase when validation fails. |

## 3. Example (fictional)
- Before: email = `""`, password = `"anything"`.
- Transition: `IDLE → INVALID`.
- After: `emailLayout.error = "Email is required"`, password field has no error, no network call.
- Recovery: typing in the email field clears the error immediately (`ClearErrorWatcher`).
- Other checks: `"ayesha@"` → "Enter a valid email address"; password over 128 chars is refused.

## 4. Setup and behaviour
- Prerequisites: Android Studio (JBR 21), Android SDK 36. No Firebase needed for this check.
- Animations follow the phone setting *Developer options → Animator duration scale*. If that is
  "off", the orbit is a still picture and cards appear without the flip (`ui/widget/MotionPrefs.java`).
- Keyboard: `adjustResize` + `ScrollView` keep the card and button reachable with the keyboard open.
- Custom views: `ui/widget/OrbitView.java` (Canvas + 3D projection), `ui/widget/TiltCardView.java`
  (rotationX/Y with camera distance), `ui/widget/Motion.java` (flyIn, shake, gradient text).

## 5. Repeatable exercise (no agent needed)
1. Install `app/build/outputs/apk/debug/app-debug.apk` (or press Run in Android Studio).
2. Open FYP Orbit. Wait for the card to flip in.
3. Leave email empty, type `anything` in Password, tap **Sign in**.
4. Expected: red "Email is required" under the email field, card shakes, no spinner.
5. Type `ayesha@` and tap Sign in → "Enter a valid email address".
6. Touch and drag on the card → it tilts in 3D and springs back on release.

## 6. Viva questions (Roman Urdu answers)
1. **Validation Activity mein kyun nahi, `InputValidator` mein kyun hai? (why this design?)**
   Taake rule pure Java mein ho aur JUnit se PC par test ho sake; Activity sirf result dikhati hai (MVVM).
2. **Empty email par Firebase call hoti hai?** Nahi. `LoginViewModel.signIn()` validation fail hone par wahin ruk jata hai.
3. **3D effect kaise bana?** `OrbitView.onDraw()` mein har planet ka (x,y,z) nikal kar perspective `scale = F/(F−z)` lagate hain; qareeb planet bara aur roshan.
4. **Failure case: phone par animations off hon to?** `MotionPrefs.animationsEnabled()` false deta hai, orbit ek still frame ban jata hai, app normal chalti hai.
5. **Code kahan kholen?** `app/src/main/java/com/fyporbit/app/ui/widget/OrbitView.java` aur `ui/auth/LoginActivity.java`.

## 7. Evidence and limitations
| Check | Result |
|---|---|
| `.\gradlew.bat assembleDebug` | PASS, 2026-12-05, APK 11.4 MB at `app/build/outputs/apk/debug/app-debug.apk` |
| `.\gradlew.bat testDebugUnitTest` | PASS — `InputValidatorTest` 11/11 |
| `.\gradlew.bat lintDebug` | PASS — 0 errors, 0 warnings |
| `LoginActivityTest.emptyEmail_showsInlineError` (instrumented) | PASS on Pixel_7 AVD, Android 16 (2026-12-05) |
| Manual AVD check | Empty email → "Email is required"; malformed email → "Enter a valid email address"; form readable with keyboard open |
| Physical phone (Infinix X625C, Android 9, USB) | PASS 2026-12-05 — login screen renders, keyboard-safe layout confirmed |

Next action: repeat section 5 on the physical Pixel 7.
