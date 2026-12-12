# FYP Orbit: viva question bank (answers in Roman Urdu)

Short answers you can say in your own words. Each answer names the file to open if the examiner asks "show me".
More questions per feature are in each handoff (`docs/handoff/*.md`) and [docs/JAVA_LAB_CONCEPTS.md](docs/JAVA_LAB_CONCEPTS.md).

## Project and design
1. **Project kya karta hai?** Ek FYP ko group banne se defense aur archive tak follow karta hai: proposal, review, supervisor, tasks, meetings, defense, grades, reports. Paanch roles: student, committee, supervisor, faculty, coordinator.
2. **Java + XML kyun, Kotlin/Flutter kyun nahi?** Course Java aur OOP par tha; XML Views + ViewBinding + ViewModel standard Android architecture hai aur sab sikhaya hua tha.
3. **Architecture kya hai?** Activity (UI) → ViewModel → Repository interface → Firestore implementation. Pure-Java logic `core/` mein hai jo unit test hoti hai. `ServiceLocator` (Singleton) repositories deta hai.
4. **OOP kahan hai?** Abstract `User` → `Student`, `Supervisor`, `Faculty`, `CommitteeMember`, `Coordinator`, `PendingStaff` (inheritance + polymorphism: har role apne dashboard tiles deta hai). `UserFactory` (Factory), `RecordListActivity` / `InsightScreenActivity` / `ChartView` / `PeriodicWorker` (Template Method), Repository interfaces (abstraction).
5. **Security kahan enforce hoti hai?** Server par: `firestore.rules` aur `storage.rules`. App ko trust nahi kiya jata; modified app bhi rules nahi tor sakti. 42 rules tests.

## Phases
6. **Student khud committee kaise nahi ban sakta? (P1)** Sign-up sirf `student` ya `pending` likh sakta hai (rules). Staff role sirf coordinator approve karta hai.
7. **Do committee members ek saath last slot assign karein to? (P2)** Transaction: supervisor ka load aur group ek saath update hote hain; jo doosra aata hai usay CAPACITY error milta hai. Rules test "exactly one wins".
7b. **Proposal kaun submit karta hai?** Sirf group leader (departmental decision). Baaqi members dekh sakte hain magar button band hai; server rules (`isLeaderOf`) aur storage rules bhi rokte hain.
8. **Purani revision kyun nahi badalti? (P2)** Revisions immutable hain (rules mein update/delete false); har review apni revision number ke saath save hota hai.
9. **40% kaise? (P3)** Approved ÷ total × 100 = 2/5. `ProgressStats.approvedPercent()`.
10. **QR attendance dobara scan karne par? (P4)** Phone par `synchronized`, server par transaction, rules mein update nahi: ek hi record.
11. **Chat offline kaise? (P4)** `ChatOutbox` producer-consumer thread; internet na ho to back-off ke saath retry, same `clientId` se duplicate nahi.
12. **Similarity kaise nikalti hai? (P5)** TF-IDF vectors ka cosine; 40%+ near match; shared words reason ke taur par. AI model nahi, explainable aur offline.
13. **AI outage mein review kaise hota hai? (P5)** Insights alag screen hai; archive fail ho to card batata hai, approve/reject buttons waise hi chalte hain.
14. **Gale–Shapley kyun advisory? (P5)** Asli assignment capacity ke saath transaction mein hota hai; matching sirf stable suggestion deta hai.
15. **Defense clash kaise rokte ho? (P6)** Har 30-minute slot ka room/teacher booking document; rules update mana karte hain, to dobara booking fail. App pehle hi clash red mein dikha deti hai.
16. **8/10 + 9/10 = ? (P6)** 17/20, `GradeCalculator.sum()`.
17. **Unpublished grades student se kaise chhupe hain? (P6)** Draft `gradeSheets/` mein hai jo student nahi padh sakta; published copy `results/` sirf coordinator publish karta hai.
18. **PDF kaise banti hai? (P6)** Android `PdfDocument` se, app ki private cache mein; FileProvider se read-only share. Koi library ya internet nahi.

## New tools
27. **Viva Coach AI hai?** Nahi: sawal apne proposal se, jawab rules se check (key points 55 + length 20 + reason 10 + confidence 15). `core/viva/AnswerCoach.java`.
28. **Student apni deadline khud kyun nahi badal sakta?** Rules: sirf supervisor, aur sirf usi write mein approved extension ke saath (`getAfter`).
29. **Planner late kaise batata hai?** 14 din ka pace vs bache tasks; defense se 3 din pehle ka deadline. `core/plan/AutoPlanner.java`.

30. **Notifications free kaise?** Jo kaam karta hai wahi `users/{uid}/notices` mein likhta hai; WorkManager har ~15 minute check karta hai. Koi paid server nahi.
31. **Gmail se account kyun nahi?** App aur rules (`uniEmail()`) dono university domain check karte hain.

32. **Chat photo free kaise?** Photo 250 KB tak chhoti karke Firestore mein bytes ki shakal mein; rules 300 KB se bari file rokte hain. Paid Storage nahi.
33. **v1 aur v2 ka farq kaise?** Words ka LCS (longest common subsequence): jo naya hai sabz, jo hata laal. `core/text/WordDiff.java`.

## Concurrency (Java lab)
19. **`Thread.stop()` kyun nahi?** Unsafe hai; `volatile` flag + `interrupt()` se thread khud saaf band hota hai (`PeriodicWorker.stopWorker()`).
20. **`wait()` `while` mein kyun?** Spurious wakeup ya koi aur thread item pehle le le; condition dobara check hoti hai (`ChatOutbox.nextOrWait()`).
21. **UI thread par heavy kaam?** Nahi: insights, PDF aur QR bitmap `AppExecutors` pool par; result main thread par. Purana result `AtomicInteger` generation se drop hota hai.

## UI
22. **Animations battery nahi khatein?** Aurora 30 fps cap, screen chhupte hi ruk jati hai; onDraw mein allocation nahi; phone ki "remove animations" setting respect hoti hai.
23. **Splash har dafa kyun?** `WelcomeActivity` task ka root (`singleTask`); icon dabane par `onNewIntent` → intro.

## Failure cases (examiners love these)
24. **Internet nahi to PDF upload?** 20 second retry limit, saaf message, kuch adha save nahi hota.
25. **Assistant ka data fail ho?** Help guide se jawab, crash nahi.
26. **Session expire?** `SessionGuard` login par wapas bhejta hai aur purane group ka data clear hota hai.

## "Open the code" list
`firestore.rules`, `data/model/User.java`, `data/repository/FirestoreAllocationRepository.java` (`assign`),
`core/concurrent/ChatOutbox.java`, `core/insight/TfIdfIndex.java`, `core/schedule/DefenseScheduler.java`,
`core/grading/GradeCalculator.java`, `core/assistant/AssistantEngine.java`, `ui/widget/AuroraBackgroundView.java`.
