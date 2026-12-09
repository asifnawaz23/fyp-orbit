# Demo accounts created live through the app (local emulator, fictional)

These users were registered on 2026-12-06 on the physical phone (Infinix X625C) through the app's own screens,
not through the seed script. They exist only in the **local Firebase emulator**. The password is the
emulator-only `DEV_PASSWORD` from `tools/seed/seed-emulator.mjs`. All names and emails are fictional (`example.edu`).

| Name | Email | How it was created | Role now |
|---|---|---|---|
| Sana Iqbal | sana.iqbal@example.edu | Login → *New student? Create account* | Student (Orbit Coders after the showcase seed) |
| Hamza Raza | hamza.raza@example.edu | Login → *New student? Create account* | Student (Orbit Coders after the showcase seed) |
| Dr. Amna Siddiqui | amna.siddiqui@example.edu | Login → *Teacher or faculty? Request staff access* (Supervisor, Computer Science, EMP-301, expertise "Mobile Applications, Cloud") → `coordinator@example.edu` → **Staff Requests** → **Approve as Supervisor** | Supervisor (capacity record 0/3 created by the approval) |

Since 2026-12-08 `node tools/seed/seed-showcase.mjs` also creates them (if missing) with the "Orbit Coders" group, tasks, a held defense and a published result. To show the sign-up live in a viva, use a new fictional email.
`node tools/seed/seed-emulator.mjs --reset` and the rules tests (`npm test`) wipe them. To recreate them, repeat the
steps above (about two minutes on a phone).

## Repeat the sign-up demo
1. Open the app from its icon: the orbit splash plays, then the sign-in page.
2. **New student? Create account** → full name, university email, password twice (the meter shows *Strong*) → **Create account** → the student dashboard greets them by name.
3. Sign out → **Teacher or faculty? Request staff access** → choose *Supervisor*, fill department, staff ID and expertise → **Send access request** → the dashboard says *Pending staff · waiting for the FYP coordinator's approval*.
4. Sign out → sign in as `coordinator@example.edu` → **Staff Requests** → **Review** → **Approve as Supervisor**.
5. Sign in as the teacher again → *SUPERVISOR · FYP ORBIT* dashboard.

If Android asks "Save password to Google?", tap **Not now** / **No thanks** (these are throwaway emulator passwords).
