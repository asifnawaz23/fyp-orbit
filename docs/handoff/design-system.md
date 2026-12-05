# Handoff: Design system, welcome splash, logo and light/dark mode

## 1. Problem, users and what they see
The first UI felt heavy. The redesign follows a clean edtech style: flat warm background, large display type, pill buttons, a monospace accent and a particle orbit around a student.

| Screen | What the user sees |
|---|---|
| `WelcomeActivity` (launcher) | Particle orbit around the student mark, vertical "FYP.Orbit", "Your project, in orbit", a progress bar; after 2.8 s (or a tap) it opens the dashboard if signed in, otherwise the login page |
| `LoginActivity` | One compact screen: logo, theme pill, "Welcome back.", email/password card, **Create student account**, **Staff access** |
| `DashboardActivity` | Avatar, theme pill, greeting, the orbit with 8 project stages (GROUP → ARCHIVE). The student's current stage is highlighted, followed by the focus card and module grid. |

**Logo meaning:** a student with a graduation cap, with an orbit ring passing behind and in front of them and a small planet on the ring. The project circles the student from group to archive. Files: `res/drawable/ic_logo.xml`, `res/drawable/ic_launcher_foreground.xml`.

## 2. Trace: the theme button
`themeButton` (`activity_login.xml` / `activity_dashboard.xml`) → `ThemePrefs.cycle()` (`ui/common/ThemePrefs.java`) moves System → Light → Dark, saves the choice in SharedPreferences and calls `AppCompatDelegate.setDefaultNightMode()`. The activity is recreated with `values/colors.xml` or `values-night/colors.xml`. `FypOrbitApp.onCreate` applies the saved mode at start.

Journey highlight: `DashboardActivity.watchJourney()` → `JourneyStage.of(group, proposal)` → `OrbitView.setActiveStage(i)`.

## 3. Rules for new screens
- Use semantic colours only (`space_900`, `glass_fill`, `text_primary`, `orbit_cyan` = violet accent, `button_bg`). Never hard-code hex values in layouts, so both themes keep working.
- Primary action: `Widget.FypOrbit.GradientButton` (pill). Secondary: `PillButton` on an `AppCompatButton`, because a plain `Button` gets a Material tint.
- Labels: `TextAppearance.FypOrbit.Overline` (monospace, uppercase). Headlines: `Display`.
- Avoid unusual glyphs in monospace text; some phone fonts lack them (an arrow rendered as "ʼn" on the Infinix).

## 4. Evidence
Screenshots on Infinix X625C (Android 9): welcome, compact login, dark dashboard with "1 GROUP" highlighted, light dashboard. Lint 0 issues.
Pending: screenshots on a large/tablet screen.

## 5. Viva questions (Roman Urdu)
1. **Particles ko Canvas par khud kyun draw kiya? (why this design?)** Koi heavy animation library nahi chahiye thi; ek `drawPoints` call mein 2400 points, `onDraw` mein koi allocation nahi, is liye purane phone par bhi smooth chalta hai.
2. **Dark mode kaise kaam karta hai?** Same colour names `values` aur `values-night` mein alag values rakhte hain; `AppCompatDelegate` mode badalta hai.
3. **Failure case: system splash welcome screen ka time kha jaye?** Timer pehle draw ke baad `root.post()` se shuru hota hai, is liye poore 2.8 s dikhta hai.
4. **Orbit par stage kaise pata chalta hai?** `JourneyStage.of(group, proposal)` pure Java hai aur unit test mein checked hai.
5. **Code kahan?** `ui/widget/OrbitView.java`, `ui/auth/WelcomeActivity.java`, `ui/common/ThemePrefs.java`.
