package com.fyporbit.app.core.insight;

import com.fyporbit.app.data.model.ProposalDraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Predicts a department domain from proposal text with a transparent keyword lexicon. The result
 * names the exact words that decided it, so a committee member can agree or overrule.
 * Domains are the same list as the proposal form ({@link ProposalDraft#DOMAINS}).
 */
public final class DomainClassifier {

    public static final String OTHER = "Other";

    /** Prediction plus its evidence. */
    public static final class Classification {
        public final String domain;
        public final double confidence;
        public final List<String> evidence;
        public final String runnerUp;

        Classification(String domain, double confidence, List<String> evidence, String runnerUp) {
            this.domain = domain;
            this.confidence = confidence;
            this.evidence = Collections.unmodifiableList(evidence);
            this.runnerUp = runnerUp;
        }

        public boolean agreesWith(String declared) {
            return domain.equalsIgnoreCase(declared == null ? "" : declared.trim());
        }

        public String reason() {
            if (evidence.isEmpty()) return "No domain keywords found in the text";
            return "Matched: " + String.join(", ", evidence)
                    + (runnerUp.isEmpty() ? "" : " · next closest: " + runnerUp);
        }
    }

    private static final Map<String, Set<String>> LEXICON = new LinkedHashMap<>();

    static {
        add("Artificial Intelligence", "ai", "artificial", "intelligence", "machine", "neural", "model", "predict",
                "prediction", "chatbot", "nlp", "recommendation", "classifier", "deep", "train", "sentiment", "ml");
        add("Data Science", "data", "dataset", "analytics", "analysis", "visualization", "dashboard", "statistics",
                "insight", "pandas", "forecast", "mining", "trend", "report");
        add("Web Development", "web", "website", "browser", "react", "html", "css", "javascript", "frontend",
                "backend", "portal", "node", "django", "laravel", "php");
        add("Mobile Applications", "mobile", "android", "ios", "phone", "smartphone", "flutter", "kotlin",
                "notification", "offline", "location", "map");
        add("Cyber Security", "security", "secure", "attack", "malware", "phishing", "encryption", "password",
                "intrusion", "vulnerability", "threat", "privacy", "spam");
        add("Internet of Things", "iot", "sensor", "arduino", "raspberry", "device", "embedded", "temperature",
                "wireless", "rfid", "esp32", "mqtt", "hardware");
        add("Networking & Cloud", "network", "cloud", "server", "router", "bandwidth", "latency", "aws", "azure",
                "kubernetes", "docker", "protocol", "packet", "snmp");
        add("Game Development", "game", "unity", "player", "multiplayer", "unreal", "gameplay", "level", "puzzle");
        add("Blockchain", "blockchain", "ledger", "contract", "ethereum", "solidity", "crypto", "decentralized",
                "token", "wallet");
        add("Computer Vision", "image", "camera", "vision", "detection", "recognition", "face", "opencv", "video",
                "object", "ocr", "yolo", "photo", "leaf");
        add("Education Technology", "education", "course", "teacher", "quiz", "classroom", "lecture", "exam",
                "elearning", "lms", "tutor", "revision", "learner");
    }

    private static void add(String domain, String... words) {
        Set<String> stems = new HashSet<>();
        for (String w : words) stems.add(TextAnalyzer.stem(w));
        LEXICON.put(domain, stems);
    }

    private DomainClassifier() {
    }

    public static List<String> domains() {
        return new ArrayList<>(LEXICON.keySet());
    }

    public static Classification classify(String text) {
        List<String> terms = TextAnalyzer.terms(text);
        Map<String, Integer> scores = new LinkedHashMap<>();
        Map<String, Set<String>> hits = new LinkedHashMap<>();
        int total = 0;
        for (Map.Entry<String, Set<String>> e : LEXICON.entrySet()) {
            int s = 0;
            Set<String> found = new LinkedHashSet<>();
            for (String t : terms) {
                if (e.getValue().contains(t)) {
                    s++;
                    found.add(t);
                }
            }
            scores.put(e.getKey(), s);
            hits.put(e.getKey(), found);
            total += s;
        }
        String best = OTHER;
        String second = "";
        int bestScore = 0;
        int secondScore = 0;
        for (Map.Entry<String, Integer> e : scores.entrySet()) {   // ties keep lexicon order: deterministic
            if (e.getValue() > bestScore) {
                second = best.equals(OTHER) ? "" : best;
                secondScore = bestScore;
                best = e.getKey();
                bestScore = e.getValue();
            } else if (e.getValue() > secondScore && e.getValue() > 0) {
                second = e.getKey();
                secondScore = e.getValue();
            }
        }
        if (bestScore == 0) return new Classification(OTHER, 0, Collections.emptyList(), "");
        List<String> evidence = new ArrayList<>(hits.get(best));
        if (evidence.size() > 6) evidence = evidence.subList(0, 6);
        return new Classification(best, bestScore / (double) total, evidence, secondScore > 0 ? second : "");
    }

    /** Sanity check used by tests: every lexicon domain is a proposal-form domain. */
    static boolean lexiconMatchesForm() {
        return new HashSet<>(ProposalDraft.DOMAINS).containsAll(LEXICON.keySet())
                && ProposalDraft.DOMAINS.contains(OTHER);
    }
}
