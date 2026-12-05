package com.fyporbit.app.core.insight;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * TF-IDF vectors and cosine similarity over a fixed set of documents.
 * <p>
 * TF-IDF gives a high weight to words that are frequent in one document but rare across the
 * archive ("parking", "bus") and a low weight to words every project uses ("data", "mobile").
 * Cosine similarity of two weight vectors is 0 (no shared meaningful words) to 1 (same words in
 * the same proportions). Built once, then read-only: safe to use from several threads.
 */
public final class TfIdfIndex {

    /** One indexed document. */
    public static final class Doc {
        public final String id;
        public final String text;

        public Doc(String id, String text) {
            this.id = id;
            this.text = text;
        }
    }

    /** A similarity score plus the shared terms that explain it. */
    public static final class Match {
        public final String id;
        public final double score;
        public final List<String> sharedTerms;

        Match(String id, double score, List<String> sharedTerms) {
            this.id = id;
            this.score = score;
            this.sharedTerms = Collections.unmodifiableList(sharedTerms);
        }

        public int percent() {
            return (int) Math.round(score * 100);
        }
    }

    private final Map<String, Integer> documentFrequency = new HashMap<>();
    private final List<String> ids = new ArrayList<>();
    private final List<Map<String, Double>> vectors = new ArrayList<>();
    private final int size;

    public TfIdfIndex(List<Doc> docs) {
        size = docs.size();
        List<Map<String, Integer>> counts = new ArrayList<>();
        for (Doc d : docs) {
            Map<String, Integer> tf = termCounts(d.text);
            counts.add(tf);
            for (String term : tf.keySet()) documentFrequency.merge(term, 1, Integer::sum);
        }
        for (int i = 0; i < docs.size(); i++) {
            ids.add(docs.get(i).id);
            vectors.add(weigh(counts.get(i)));
        }
    }

    public int size() {
        return size;
    }

    /** Inverse document frequency; unseen terms get the highest weight. */
    double idf(String term) {
        Integer df = documentFrequency.get(term);
        return Math.log((size + 1.0) / ((df == null ? 0 : df) + 1.0)) + 1.0;
    }

    /** Best matches for any text, highest first; documents with id {@code excludeId} are skipped. */
    public List<Match> rank(String text, int limit, String excludeId) {
        Map<String, Double> q = weigh(termCounts(text));
        List<Match> out = new ArrayList<>();
        for (int i = 0; i < vectors.size(); i++) {
            if (ids.get(i).equals(excludeId)) continue;
            Map<String, Double> v = vectors.get(i);
            double score = cosine(q, v);
            if (score <= 0) continue;
            out.add(new Match(ids.get(i), score, sharedTerms(q, v, 5)));
        }
        out.sort((a, b) -> Double.compare(b.score, a.score));
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    /** The {@code limit} heaviest terms of a text, for "key terms" labels. */
    public List<String> topTerms(String text, int limit) {
        Map<String, Double> v = weigh(termCounts(text));
        List<Map.Entry<String, Double>> entries = new ArrayList<>(v.entrySet());
        entries.sort((a, b) -> {
            int c = Double.compare(b.getValue(), a.getValue());
            return c != 0 ? c : a.getKey().compareTo(b.getKey());
        });
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, entries.size()); i++) out.add(entries.get(i).getKey());
        return out;
    }

    private static Map<String, Integer> termCounts(String text) {
        Map<String, Integer> tf = new HashMap<>();
        for (String t : TextAnalyzer.terms(text)) tf.merge(t, 1, Integer::sum);
        return tf;
    }

    private Map<String, Double> weigh(Map<String, Integer> tf) {
        Map<String, Double> w = new HashMap<>();
        for (Map.Entry<String, Integer> e : tf.entrySet()) {
            // log-scaled term frequency stops one repeated word from dominating
            w.put(e.getKey(), (1 + Math.log(e.getValue())) * idf(e.getKey()));
        }
        return w;
    }

    static double cosine(Map<String, Double> a, Map<String, Double> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        Map<String, Double> small = a.size() <= b.size() ? a : b;
        Map<String, Double> large = small == a ? b : a;
        double dot = 0;
        for (Map.Entry<String, Double> e : small.entrySet()) {
            Double o = large.get(e.getKey());
            if (o != null) dot += e.getValue() * o;
        }
        return dot == 0 ? 0 : dot / (norm(a) * norm(b));
    }

    private static double norm(Map<String, Double> v) {
        double s = 0;
        for (double x : v.values()) s += x * x;
        return Math.sqrt(s);
    }

    private static List<String> sharedTerms(Map<String, Double> a, Map<String, Double> b, int limit) {
        List<Map.Entry<String, Double>> shared = new ArrayList<>();
        for (Map.Entry<String, Double> e : a.entrySet()) {
            Double o = b.get(e.getKey());
            if (o != null) shared.add(new java.util.AbstractMap.SimpleEntry<>(e.getKey(), e.getValue() * o));
        }
        shared.sort((x, y) -> {
            int c = Double.compare(y.getValue(), x.getValue());
            return c != 0 ? c : x.getKey().compareTo(y.getKey());
        });
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, shared.size()); i++) out.add(shared.get(i).getKey());
        return out;
    }
}
