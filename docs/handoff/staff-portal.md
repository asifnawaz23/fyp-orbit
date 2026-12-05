# Handoff: Staff registration portal (teachers and faculty)

## 1. Problem, users and what they see
Before this feature, staff accounts could only be seeded, and a student must never be able to give themselves staff rights. Teachers now register themselves and the coordinator approves them.

| User | Screen | What they see / do |
|---|---|---|
| Teacher / faculty | Login → **Staff access** (`StaffRegisterActivity`) | Form with requested role (Faculty, Supervisor or Committee), name, university email, department, staff ID, expertise and password. After submitting they go straight to a dashboard that says their request is waiting for the FYP coordinator's approval. |
| Pending staff | Login | Their dashboard says the request is waiting. They have no modules and no access to group data. |
| Coordinator | Dashboard → **Staff Requests** (`StaffRequestsActivity`) | Live list of pending requests, each with **Approve as Supervisor** (or the requested role) and **Reject** buttons. |
| Rejected staff | Login | "Your staff access request was not approved." |

## 2. One action traced: the coordinator approves a supervisor request
| Step | Exact location |
|---|---|
| Widget | `submitButton` in `app/src/main/res/layout/activity_staff_register.xml` |
| Activity / ViewModel | `ui/auth/StaffRegisterActivity` → `StaffRegisterViewModel.submit(...)` → `InputValidator.validateStaffRequest(...)` |
| Repository | `FirebaseAuthRepository.signUpStaff(...)` creates the Auth user, then `FirestoreUserRepository.createStaffRequest(...)`. If the profile write fails, the Auth user is deleted, so no orphan login remains. |
| Persisted | `users/{uid}`: `{ role: "pending", requestedRole: "supervisor", department, staffId, expertise, status: "pending" }` |
| Coordinator | `StaffRequestsActivity.onAction()` → `decide(me, p, true)` → `FirestoreUserRepository.approveStaff()`, which runs a batch that sets `role = requestedRole` and, for a supervisor, creates `supervisorLoads/{uid} { cap: 3, assignedCount: 0, groupIds: [] }` |
| Backend check | `firestore.rules` → `match /users/{uid}`. Only the coordinator may change a pending role, only to exactly `requestedRole`, and a supervisor approval requires `existsAfter(supervisorLoads/uid)`. A student cannot create or edit a staff role. |
| Next screen | When the teacher next signs in, `UserFactory.fromMap` builds a `Supervisor`, so the supervisor dashboard appears. The committee can assign groups straight away. |

## 3. Example (fictional)
```text
before  users/u9 { role: "pending", requestedRole: "supervisor", department: "Computer Science", staffId: "EMP-204" }
after   users/u9 { role: "supervisor", ... }   supervisorLoads/u9 { cap: 3, assignedCount: 0 }
```
- **Permission:** a pending user writing `role: "coordinator"` is denied, and a coordinator approving as a *different* role than requested is denied (rules tests STAFF ×5).
- **Validation:** no role gives "Choose Faculty, Supervisor or Committee". An empty department gives "Department is required (2 to 60 characters)". `EMP 1` (with a space) gives "Use letters, digits, - or /".
- **Recovery:** if the profile write fails after the Auth user was created, `signUpStaff` deletes that Auth user, so the teacher can simply try again with the same email.

## 4. Setup
Uses the same local emulators. The coordinator account is `coordinator@example.edu` from `tools/seed/seed-emulator.mjs`. No extra configuration is needed. With hosted Firebase, decide who the first coordinator is and set that role through the Firebase console or Admin SDK (never from the app).

## 5. Repeatable exercise
1. Log in screen → **Staff access** → leave everything empty → **Submit**. Inline errors appear.
2. Fill in: Supervisor, "Dr. Test Teacher", `teach1@example.edu`, "Computer Science", "EMP-204", "Mobile Applications", password `Orbit#Test2026` twice → **Submit**.
3. The app opens the dashboard with the pending notice (no modules).
4. Sign out → sign in as `coordinator@example.edu` → **Staff Requests** → **Approve as Supervisor**.
5. Sign in again as `teach1@example.edu`. The supervisor dashboard opens.
6. Verify in the Emulator UI: `users/<uid>.role == "supervisor"` and `supervisorLoads/<uid>` exists.

## 6. Viva questions (Roman Urdu)
1. **Teacher khud supervisor kyun nahi ban sakta? (why this design?)** Role ek security decision hai. Isliye app sirf `pending` likh sakti hai, aur sirf coordinator rules ke andar usay `requestedRole` mein badal sakta hai.
2. **`PendingStaff` alag class kyun hai?** Polymorphism: `UserFactory` har role ke liye sahi subclass banata hai; `PendingStaff` ke tiles khaali hain, is liye koi module nahi khulta.
3. **Failure case: Auth user ban gaya lekin profile save nahi hua?** `FirebaseAuthRepository.signUpStaff` Auth user ko delete kar deta hai, taake account adha na reh jaye.
4. **Supervisor approve hote hi capacity record kyun?** Assignment transaction ko `supervisorLoads` chahiye. Batch dono cheezein ek saath likhta hai, aur rules `existsAfter` se check karte hain.
5. **Code kahan dekhein?** `data/model/UserFactory.java`, `data/repository/FirestoreUserRepository.java` (`approveStaff`), `firestore.rules` (`match /users/{uid}`).

## 7. Evidence and limitations
| Check | Result |
|---|---|
| Rules tests (STAFF ×5) | PASS, part of 36/36 |
| Unit tests | `P4AndStaffModelTest.staffRequestNeedsRequestableRoleAndDepartment`, `rejectedStaffRequestCannotSignIn`, and `UserFactoryTest`: PASS |
| Device | `P4FlowTest` step 1 (request → approve → sign in as supervisor) PASS on Infinix X625C, Android 9 |
| Pending | Email verification of the staff address; a hosted Firebase coordinator bootstrap |
