package com.fyporbit.app.core.assistant;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.analytics.DeadlineRadar;
import com.fyporbit.app.data.model.Module;
import com.fyporbit.app.data.model.Role;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * "Orbit Assistant": answers "how do I…" and "what about my…" questions in English or Roman Urdu.
 * <p>
 * How it works (no AI model): each intent has keywords; the intent with the most keyword hits wins.
 * Answers come from a fixed help guide plus the user's OWN live data passed in {@link Context}
 * (deadlines, supervisor, defense, result). Each answer offers buttons that open the right screen.
 * Pure Java, deterministic, works offline, and every answer can be unit tested.
 */
public final class AssistantEngine {

    public static final String SOURCE = "Orbit Assistant answers from the app's help guide and your own data. Not an AI model.";

    /** A button under an answer that opens a module. */
    public static final class Action {
        public final String label;
        public final Module module;

        public Action(String label, Module module) {
            this.label = label;
            this.module = module;
        }
    }

    /** One assistant reply. */
    public static final class Reply {
        public final String intent;
        public final String text;
        public final List<Action> actions;

        Reply(String intent, String text, Action... actions) {
            this.intent = intent;
            this.text = text;
            this.actions = Collections.unmodifiableList(Arrays.asList(actions));
        }
    }

    /** What the assistant knows about the person asking (filled from repositories by the screen). */
    public static final class Context {
        public Role role = Role.STUDENT;
        public String firstName = "";
        @Nullable public String groupName;
        @Nullable public String supervisorName;
        @Nullable public String proposalStatus;
        public List<DeadlineRadar.Item> radar = new ArrayList<>();
        @Nullable public String defenseSummary;
        @Nullable public String resultSummary;
        public int readinessPercent = -1;
        @Nullable public String readinessNext;
        public int pendingReviews = -1;
        @Nullable public String attentionGroup;
        public int pendingStaffRequests = -1;
        public long now = System.currentTimeMillis();
    }

    private enum Intent {
        THANKS("thank", "thanks", "shukriya", "shukria", "jazak"),
        GREET("hello", " hi ", " hey ", "salam", "aoa", "assalam", "good morning", "good evening"),
        DEADLINE("deadline", "due", "late", "this week", "kab tak", "pending work", "kaam baqi", "what should i do", "aaj"),
        SUPERVISOR("supervisor", "who guides", "mera sir", "kon hai sir", "advisor"),
        DEFENSE("defense", "defence", "viva", "panel", "final presentation"),
        RESULT("result", "grade", "marks", "gpa", "number kitne", "score"),
        READY("ready", "readiness", "tayyar", "kya baqi", "checklist"),
        PROPOSAL("proposal", "revise", "revision", "remark", "resubmit", "committee"),
        GROUP("group", "join", "invite", "code", "team", "member"),
        ATTENDANCE("attendance", "qr", "check in", "hazri"),
        MEETING("meeting", "call", "jitsi", "zoom", "reminder"),
        IDEAS("idea", "topic", "suggest", "kya banaun", "project kya"),
        SIMILAR("similar", "copy", "plagiarism", "duplicate", "near match"),
        ARCHIVE("archive", "past project", "old project", "purane project"),
        REVIEW("review", "approve task", "to review", "check work"),
        RISK("attention", "risk", "struggling", "which group", "kis group"),
        STAFF("teacher", "staff", "register", "faculty access"),
        PUBLISH("publish", "transcript", "pdf", "report", "export"),
        HELP("help", "what can you", "kya kar sakte", "options", "madad");

        final String[] keywords;

        Intent(String... keywords) {
            this.keywords = keywords;
        }
    }

    private AssistantEngine() {
    }

    /** Questions shown as chips when the chat opens, per role. */
    public static List<String> suggestions(Role role) {
        switch (role) {
            case STUDENT:
                return Arrays.asList("What is due this week?", "Who is my supervisor?", "Am I ready for my defense?",
                        "How do I submit my proposal?", "When is my defense?", "Give me a project idea");
            case SUPERVISOR:
            case FACULTY:
                return Arrays.asList("Which group needs attention?", "How many tasks wait for review?",
                        "Which panels am I on?", "How do I grade a defense?");
            case COMMITTEE:
                return Arrays.asList("How do I check similarity?", "How do I assign a supervisor?", "How do I grade a defense?");
            case COORDINATOR:
                return Arrays.asList("Any staff requests?", "How do I schedule a defense?", "How do I publish results?",
                        "Export a PDF report");
            default:
                return Collections.singletonList("What can you do?");
        }
    }

    public static Reply greeting(Context c) {
        return new Reply("greet", "Salam" + (c.firstName.isEmpty() ? "" : " " + c.firstName) + "! 👋 How may I help you?");
    }

    public static Reply reply(@Nullable String question, Context c) {
        String q = " " + (question == null ? "" : question.toLowerCase(Locale.ROOT).trim()) + " ";
        Intent best = null;
        int bestHits = 0;
        for (Intent intent : Intent.values()) {
            int hits = 0;
            for (String k : intent.keywords) if (q.contains(k)) hits++;
            if (hits > bestHits) {
                best = intent;
                bestHits = hits;
            }
        }
        if (best == null) return fallback(c);
        boolean student = c.role == Role.STUDENT;
        switch (best) {
            case THANKS:
                return new Reply("thanks", "Khushi hui! 😊");
            case GREET:
                return greeting(c);
            case DEADLINE:
                return student ? deadlines(c) : staffReviews(c);
            case SUPERVISOR:
                if (!student) return new Reply("supervisor", "The committee assigns them in Allocation (max 3 groups each).",
                        new Action("Open Allocation", Module.ALLOCATION));
                if (c.groupName == null) return new Reply("supervisor", "Join or create a group first. 👥",
                        new Action("Group & Proposal", Module.GROUP_AND_PROPOSAL));
                return new Reply("supervisor", c.supervisorName == null
                        ? "Your group " + c.groupName + " has no supervisor yet. It comes after approval."
                        : "Your supervisor: " + c.supervisorName + " 👩‍🏫",
                        new Action("Group Chat", Module.CHAT));
            case DEFENSE:
                if (!student) return new Reply("defense", "Your panels and marking are in Defense Panels.",
                        new Action("Defense Panels", Module.PANELS));
                return new Reply("defense", c.defenseSummary == null
                        ? "Not scheduled yet. Meanwhile check your readiness. 🛡️"
                        : "🛡️ " + c.defenseSummary + ". Prepare a 10-min demo!",
                        new Action("Results & Readiness", Module.RESULTS));
            case RESULT:
                if (!student) return new Reply("result", "The coordinator publishes them from Grades & Reports.",
                        new Action("Grades & Reports", Module.GRADES));
                return new Reply("result", c.resultSummary == null
                        ? "Not published yet. 🔒"
                        : "🎓 " + c.resultSummary,
                        new Action("Results", Module.RESULTS));
            case READY:
                if (c.readinessPercent < 0) return new Reply("ready", "Readiness is tracked per student group.", new Action("Results & Readiness", Module.RESULTS));
                return new Reply("ready", "You are " + c.readinessPercent + "% ready"
                        + (c.readinessNext == null ? ". All set! 🛡️" : ". Next: " + c.readinessNext + "."),
                        new Action("See checklist", Module.RESULTS));
            case PROPOSAL:
                return new Reply("proposal", (c.proposalStatus == null ? "Fill the form and submit. 📄" : "Status: " + c.proposalStatus + (c.proposalStatus.startsWith("Changes") ? ". Tap Revise. ✍️" : ".")),
                        new Action("Group & Proposal", Module.GROUP_AND_PROPOSAL));
            case GROUP:
                return new Reply("group", "Create a group for an invite code, or join with one. Max 4.",
                        new Action("Group & Proposal", Module.GROUP_AND_PROPOSAL));
            case ATTENDANCE:
                return new Reply("attendance", "Open the live meeting ➡️ Scan attendance QR. 📷",
                        new Action("Meetings", Module.MEETINGS));
            case MEETING:
                return new Reply("meeting", "Countdown, Join call and Remind me are in Meetings. 📅",
                        new Action("Meetings", Module.MEETINGS));
            case IDEAS:
                return new Reply("ideas", "Try Idea Lab: ideas for your skills. 💡",
                        new Action("Idea Lab", Module.IDEAS));
            case SIMILAR:
                return new Reply("similar", student
                        ? "Write your idea in Idea Lab to see its closest past projects."
                        : "Similarity Check shows near matches (40%+) with reasons.",
                        student ? new Action("Idea Lab", Module.IDEAS) : new Action("Similarity Check", Module.SIMILARITY));
            case ARCHIVE:
                return new Reply("archive", "Past projects with filters are in the Archive. 🗂️",
                        new Action("Project Archive", Module.ARCHIVE));
            case REVIEW:
                return staffReviews(c);
            case RISK:
                return new Reply("risk", c.attentionGroup == null
                        ? "Task Reviews lists the riskiest group first."
                        : "First: " + c.attentionGroup,
                        new Action("Task Reviews", Module.TASKS));
            case STAFF:
                if (c.role == Role.COORDINATOR) return new Reply("staff", c.pendingStaffRequests > 0
                        ? c.pendingStaffRequests + " staff request" + (c.pendingStaffRequests == 1 ? " is" : "s are") + " waiting."
                        : "No staff requests. ✅", new Action("Staff Requests", Module.STAFF_REQUESTS));
                return new Reply("staff", "Teachers tap Request staff access on the sign-in page.");
            case PUBLISH:
                if (c.role == Role.COORDINATOR) return new Reply("publish", "Grades & Reports ➡️ open a ready group ➡️ Publish. 📤",
                        new Action("Grades & Reports", Module.GRADES));
                return new Reply("publish", "After publishing, download it from Results. 📄",
                        new Action("Results", Module.RESULTS));
            default:
                return fallback(c);
        }
    }

    private static Reply deadlines(Context c) {
        if (c.radar.isEmpty()) {
            return new Reply("deadline", "All clear this week! 🎉",
                    new Action("Workspace", Module.WORKSPACE));
        }
        StringBuilder sb = new StringBuilder("Your week 👇");
        int shown = 0;
        for (DeadlineRadar.Item i : c.radar) {
            if (shown++ == 5) break;
            sb.append("\n• ").append(i.title).append(" — ").append(i.when(c.now));
        }
        return new Reply("deadline", sb.toString(), new Action("Workspace", Module.WORKSPACE));
    }

    private static Reply staffReviews(Context c) {
        if (c.pendingReviews < 0) return new Reply("review", "Open Task Reviews to see work waiting for your decision.",
                new Action("Task Reviews", Module.TASKS));
        return new Reply("review", c.pendingReviews == 0 ? "Nothing to review. 👍"
                : "📝 " + c.pendingReviews + (c.pendingReviews == 1 ? " task" : " tasks") + " to review"
                + (c.attentionGroup == null ? "." : ". Start with " + c.attentionGroup + "."),
                new Action("Task Reviews", Module.TASKS));
    }

    private static Reply fallback(Context c) {
        return new Reply("help", "I can help with deadlines, proposal, meetings, ideas, defense and results. Try a chip below 👇");
    }
}
