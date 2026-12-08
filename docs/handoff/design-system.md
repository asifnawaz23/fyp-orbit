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

### Splash on every app start (fixed 2026-12-06)
Problem seen on the phone: the orbit splash showed only on a *cold* start. When the app was still in memory, tapping
its icon brought back the last screen (Android's normal behaviour) and skipped the splash.
Fix: `WelcomeActivity` is now `launchMode="singleTask"` and stays at the **bottom of the task** instead of finishing.
- Tapping the icon delivers `onNewIntent()` → screens above are cleared → the intro plays again → Dashboard or Login.
- Opening from **Recents** still returns to the exact screen the user left.
- Back on the first screen finishes WelcomeActivity too, so the app closes normally.
- Sign in, sign up, staff request and sign out use `WelcomeActivity.route(...)`, which rebuilds this root and forwards
  at once (no intro), so the root is always there.
Verified on the Infinix: cold start → Welcome 3 s → Dashboard; Archive open → Home → icon → Welcome → Dashboard;
Back on the Dashboard → app closed (0 activities left).

### "Aurora" motion and colour update (2026-12-08)
Goal: the app should feel alive, not like a static document. Every effect is opt-out through Android's own
"Remove animations" setting (`MotionPrefs`).

| Effect | Where | Code |
|---|---|---|
| Animated aurora background (4 soft colour lights drifting) | every screen | `ui/widget/AuroraBackgroundView.java`, placed by `SecureActivity.setContentView()` |
| Vivid palette, frosted glass cards | both themes | `res/values/colors.xml`, `res/values-night/colors.xml` (`aurora_*`, `grad_*`, `tile_*`) |
| Gradient pill buttons (violet → pink → amber) | all primary buttons | `res/drawable/bg_button_gradient.xml` |
| Flowing gradient headline | welcome, login, dashboard greeting | `Motion.flowingGradientText()` |
| Springy press + haptic tick | every Button (auto) and card | `Motion.makePressable()`, `TiltCardView` |
| Screen transitions (rise in / sink back) | every screen change | `FypOrbit.ScreenTransitions` in `themes.xml`, `res/anim/screen_*.xml` |
| Rows rise in one after another | every list | `res/anim/layout_rise_in.xml`, `RecordListActivity.showItems()` |
| Insight cards rise in | P5 screens | `Motion.riseIn()` in `InsightScreenActivity.addCard()` |
| Donut number counts up (0 → 40%) | workspace, pipeline | `DonutChartView` |
| Colourful gradient icon per module | dashboard | `TileAdapter.ICON_GRADIENTS` |
| Three-colour orbit particles | welcome, dashboard | `OrbitView` (`tone[]`) |
| Confetti burst | group created/joined, proposal submitted/approved, task submitted/approved, QR check-in, archived, staff approved, supervisor assigned | `ConfettiView.celebrate()` |

Performance rules kept: no object allocation in any `onDraw` (aurora shaders built once per size; confetti in
pre-allocated arrays), aurora capped at ~30 fps and stopped when the screen is hidden, confetti removes itself after 2.2 s.
Verified on the Pixel 7 emulator (Android 16): aurora frames differ 4 s apart (moving), confetti burst after creating a
group, lint clean, device suite 5/5. Pending: same check on the Infinix phone (it was unplugged).

## 3. Rules for new screens
- Use semantic colours only (`space_900`, `glass_fill`, `text_primary`, `orbit_cyan` = violet accent, `button_bg`). Never hard-code hex values in layouts, so both themes keep working.
- Primary action: `Widget.FypOrbit.GradientButton` (pill). Secondary: `PillButton` on an `AppCompatButton`, because a plain `Button` gets a Material tint.
- Labels: `TextAppearance.FypOrbit.Overline` (monospace, uppercase). Headlines: `Display`.
- Avoid unusual glyphs in monospace text; some phone fonts lack them (an arrow rendered as "ʼn" on the Infinix).

## 4. Evidence
Screenshots on Infinix X625C (Android 9): welcome, compact login, dark dashboard with "1 GROUP" highlighted, light dashboard. Lint 0 issues.
Pending: screenshots on a large/tablet screen.

## 5. Viva questions (Roman Urdu)
00. **Aurora background battery nahi khata?** Shaders size badalne par ek dafa bante hain, har frame sirf canvas move hota hai, ~30 fps cap hai, aur screen chhupte hi loop ruk jata hai. Animations off hon to static draw hota hai. Code: `AuroraBackgroundView.updateLoop()`.
0. **Splash har dafa kyun nahi aata tha?** App memory mein ho to Android icon dabane par purani screen wapas laata hai. Ab `WelcomeActivity` task ka root (`singleTask`) hai, is liye icon dabane par `onNewIntent` aata hai aur intro dobara chalta hai; Recents se khole to wahi screen milti hai.
1. **Particles ko Canvas par khud kyun draw kiya? (why this design?)** Koi heavy animation library nahi chahiye thi; ek `drawPoints` call mein 2400 points, `onDraw` mein koi allocation nahi, is liye purane phone par bhi smooth chalta hai.
2. **Dark mode kaise kaam karta hai?** Same colour names `values` aur `values-night` mein alag values rakhte hain; `AppCompatDelegate` mode badalta hai.
3. **Failure case: system splash welcome screen ka time kha jaye?** Timer pehle draw ke baad `root.post()` se shuru hota hai, is liye poore 2.8 s dikhta hai.
4. **Orbit par stage kaise pata chalta hai?** `JourneyStage.of(group, proposal)` pure Java hai aur unit test mein checked hai.
5. **Code kahan?** `ui/widget/OrbitView.java`, `ui/auth/WelcomeActivity.java`, `ui/common/ThemePrefs.java`.
