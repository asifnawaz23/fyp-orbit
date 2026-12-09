package com.fyporbit.app.core.viva;

import com.fyporbit.app.core.insight.TextAnalyzer;
import com.fyporbit.app.core.viva.VivaQuestion.Category;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds the examiner questions for ONE project from its own proposal: title, problem, objectives
 * and technologies become the questions and the key points a good answer must mention.
 * Deterministic, on-device and unit tested; not an AI model.
 */
public final class VivaQuestionBank {

    static final String[] REASON = {"because", "since", "so", "therefore", "kyunke", "kyun", "isliye", "taake",
            "reason", "faster", "easier", "cheaper", "secure", "free", "scalable", "realtime", "offline", "support",
            "better", "simple", "reliable"};
    static final String[] COMPARE = {"than", "instead", "compared", "compare", "alternative", "bajaye", "unlike",
            "versus", "vs", "rather", "mukable"};
    static final String[] OWN = {"i", "my", "me", "mine", "maine", "mera", "meri", "mujhe", "myself"};

    private static final Pattern WORD = Pattern.compile("[A-Za-z][A-Za-z0-9+#.-]*");

    private VivaQuestionBank() {
    }

    public static List<VivaQuestion> build(VivaProject p) {
        List<VivaQuestion> q = new ArrayList<>();
        String t = p.title;
        List<String> problemTerms = topTerms(p.description, 3, t);
        List<String> objectiveTerms = topTerms(p.objectives, 3, "");
        List<String> titleTerms = topTerms(t + " " + p.description, 3, "");

        List<KeyPoint> intro = terms(titleTerms);
        if (!p.domain.isEmpty()) intro.add(KeyPoint.term(p.domain));
        q.add(new VivaQuestion("intro", Category.INTRO,
                "Introduce \"" + t + "\" in one minute.", intro,
                "Say: what it is ➡️ who uses it ➡️ the one thing it does best",
                "You skipped %s. How does it fit into your project?"));

        q.add(new VivaQuestion("problem", Category.PROBLEM,
                "What problem does " + t + " solve, and for whom?",
                withFallback(terms(problemTerms), new KeyPoint("who has the problem", "student", "teacher", "user",
                        "people", "customer", "patient", "log", "staff")),
                "Say: today people struggle with … ➡️ because … ➡️ our app fixes it by …",
                "Where does %s come in? Explain with an example."));

        if (!objectiveTerms.isEmpty()) {
            q.add(new VivaQuestion("objectives", Category.PROBLEM,
                    "What are your main objectives, and did you achieve them?", terms(objectiveTerms),
                    "Say: objective 1 … objective 2 … ➡️ which ones are done, with proof",
                    "Your objectives mention %s. Did you achieve it?"));
        }

        int techQuestions = 0;
        for (String tech : p.technologies) {
            if (techQuestions == 2) break;
            if (tech == null || tech.trim().isEmpty()) continue;
            String name = tech.trim();
            q.add(new VivaQuestion("tech_" + techQuestions, Category.TECH,
                    "Why did you choose " + name + " instead of " + alternativeTo(name) + "?",
                    new ArrayList<>(Arrays.asList(KeyPoint.term(name), new KeyPoint("a reason", REASON),
                            new KeyPoint("a comparison", COMPARE))),
                    "Say: we chose " + name + " because … ➡️ compared to " + alternativeTo(name) + " it …",
                    "Give me %s: why exactly " + name + "?"));
            techQuestions++;
        }

        List<KeyPoint> design = new ArrayList<>();
        for (String tech : p.technologies) {
            if (design.size() == 2) break;
            if (tech != null && !tech.trim().isEmpty()) design.add(KeyPoint.term(tech.trim()));
        }
        design.add(new KeyPoint("modules / layers", "module", "component", "layer", "screen", "activity",
                "frontend", "backend", "client", "server", "repository"));
        design.add(new KeyPoint("where data is stored", "database", "data", "firestore", "storage", "table",
                "collection", "record", "sql"));
        q.add(new VivaQuestion("architecture", Category.DESIGN,
                "Explain the architecture of " + t + ". How does data flow?", design,
                "Say: the user taps … ➡️ the app calls … ➡️ data is saved in … ➡️ the other user sees …",
                "You didn't cover %s. Where does that fit in your design?"));

        List<String> featureTerms = topTerms(String.join(" ", p.taskTitles) + " " + p.description, 2, t);
        List<KeyPoint> walk = terms(featureTerms);
        walk.add(new KeyPoint("clear steps", "first", "then", "next", "after", "finally", "step", "phir", "pehle",
                "baad"));
        q.add(new VivaQuestion("walkthrough", Category.DESIGN,
                "Walk me through your main feature step by step.", walk,
                "Say: first … then … finally … (as if you are demoing it)",
                "And %s? Show me where that happens."));

        q.add(new VivaQuestion("testing", Category.TESTING,
                "How did you test " + t + "? Tell me one bug you found.",
                new ArrayList<>(Arrays.asList(new KeyPoint("how you tested", "test", "unit", "device", "phone",
                                "emulator", "manual", "check", "tried"),
                        new KeyPoint("a real bug", "bug", "error", "crash", "issue", "problem", "fail", "galti"),
                        new KeyPoint("the fix", "fix", "fixed", "solve", "solved", "changed", "corrected", "theek"))),
                "Say: we tested by … ➡️ we found … ➡️ we fixed it by …",
                "You didn't mention %s. Give one concrete example."));

        q.add(new VivaQuestion("failure", Category.FAILURE,
                "What happens if the internet or the server fails while someone is using it?",
                new ArrayList<>(Arrays.asList(new KeyPoint("what the user sees", "message", "error", "retry",
                                "warning", "notify", "show", "offline"),
                        new KeyPoint("data stays safe", "save", "saved", "cache", "local", "queue", "lost", "safe",
                                "sync"))),
                "Say: the app shows … ➡️ nothing is lost because … ➡️ when it comes back …",
                "What about %s? Explain the recovery."));

        q.add(new VivaQuestion("security", Category.SECURITY,
                "How do you stop one user from seeing or changing another user's data?",
                new ArrayList<>(Arrays.asList(new KeyPoint("who the user is", "login", "auth", "authentication",
                                "password", "account", "sign"),
                        new KeyPoint("permission check", "rule", "rules", "permission", "role", "access", "allow",
                                "server", "check", "restrict"))),
                "Say: users log in with … ➡️ every read/write is checked by … ➡️ so a student cannot …",
                "You missed %s. Where is that enforced?"));

        q.add(new VivaQuestion("role", Category.TEAM,
                "What exactly did YOU build in this project?",
                withFallback(new ArrayList<>(Collections.singletonList(new KeyPoint("your own work", OWN))),
                        termsFirst(topTerms(String.join(" ", p.taskTitles), 2, ""))),
                "Say: I built … ➡️ the hardest part was … ➡️ I solved it by …",
                "Be specific about %s. Which file or screen is yours?"));

        q.add(new VivaQuestion("future", Category.FUTURE,
                "What are the limitations of " + t + ", and what would you add next?",
                new ArrayList<>(Arrays.asList(new KeyPoint("an honest limitation", "limit", "limitation",
                                "cannot", "can't", "only", "missing", "weak", "kami", "nahi"),
                        new KeyPoint("a future plan", "future", "next", "add", "improve", "plan", "later", "extend",
                                "version"))),
                "Say: right now it cannot … ➡️ next we would add … ➡️ because users …",
                "And %s? Every examiner asks for that."));
        return q;
    }

    /** Picks `count` questions: the intro first, the rest rotated by the session number so practice varies. */
    public static List<VivaQuestion> session(List<VivaQuestion> all, int count, int sessionNumber) {
        if (all.isEmpty()) return Collections.emptyList();
        List<VivaQuestion> out = new ArrayList<>();
        out.add(all.get(0));
        int rest = all.size() - 1;
        for (int i = 0; out.size() < Math.min(count, all.size()) && rest > 0; i++) {
            out.add(all.get(1 + Math.floorMod(sessionNumber * 3 + i, rest)));
        }
        return out;
    }

    static String alternativeTo(String tech) {
        String t = tech.toLowerCase(Locale.ROOT);
        if (t.contains("firebase") || t.contains("firestore")) return "MySQL or your own server";
        if (t.contains("kotlin")) return "Java or Flutter";
        if (t.contains("java") || t.contains("android")) return "Kotlin or Flutter";
        if (t.contains("flutter") || t.contains("react native")) return "native Android";
        if (t.contains("react") || t.contains("angular") || t.contains("vue")) return "plain HTML/JS";
        if (t.contains("python") || t.contains("django") || t.contains("flask")) return "Java or Node.js";
        if (t.contains("node")) return "Python or PHP";
        if (t.contains("mysql") || t.contains("sql")) return "Firebase or MongoDB";
        if (t.contains("mongo")) return "MySQL";
        if (t.contains("tensorflow") || t.contains("keras")) return "PyTorch";
        if (t.contains("pytorch")) return "TensorFlow";
        if (t.contains("unity")) return "Unreal";
        return "another option";
    }

    /** Most frequent meaningful words, in their original spelling, skipping words of `exclude`. */
    static List<String> topTerms(String text, int n, String exclude) {
        Map<String, String> original = new LinkedHashMap<>();
        Map<String, Integer> freq = new LinkedHashMap<>();
        java.util.Set<String> skip = TextAnalyzer.termSet(exclude);
        Matcher m = WORD.matcher(text == null ? "" : text);
        while (m.find()) {
            String raw = m.group().replaceAll("[.-]+$", "");
            List<String> stems = TextAnalyzer.terms(raw);
            if (stems.size() != 1) continue;
            String s = stems.get(0);
            if (skip.contains(s)) continue;
            original.putIfAbsent(s, raw.length() > 1 && raw.equals(raw.toUpperCase(Locale.ROOT)) ? raw
                    : raw.toLowerCase(Locale.ROOT));
            freq.merge(s, 1, Integer::sum);
        }
        List<String> keys = new ArrayList<>(freq.keySet());
        keys.sort((a, b) -> freq.get(b) - freq.get(a)); // stable: ties keep reading order
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(n, keys.size()); i++) out.add(original.get(keys.get(i)));
        return out;
    }

    private static List<KeyPoint> terms(List<String> words) {
        List<KeyPoint> out = new ArrayList<>();
        for (String w : words) out.add(KeyPoint.term(w));
        return out;
    }

    private static KeyPoint termsFirst(List<String> words) {
        return words.isEmpty() ? new KeyPoint("a feature or screen", "screen", "feature", "module", "page", "login",
                "dashboard", "database", "design", "report") : KeyPoint.term(words.get(0));
    }

    private static List<KeyPoint> withFallback(List<KeyPoint> list, KeyPoint extra) {
        list.add(extra);
        return list;
    }
}
