package com.fyporbit.app.core.insight;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gale–Shapley stable matching with capacities (the "hospitals/residents" form): groups propose
 * to supervisors in their preference order; a supervisor keeps the best groups up to capacity and
 * rejects the rest. The result is stable: no group and supervisor both prefer each other over
 * what they got. ADVISORY ONLY: it never assigns anyone. The committee still assigns in
 * Allocation, where the server enforces the capacity cap.
 */
public final class StableMatcher {

    /** Matching result: group → supervisor, plus groups left without a supervisor. */
    public static final class Result {
        public final Map<String, String> assignment;
        public final List<String> unmatched;

        Result(Map<String, String> assignment, List<String> unmatched) {
            this.assignment = Collections.unmodifiableMap(assignment);
            this.unmatched = Collections.unmodifiableList(unmatched);
        }
    }

    private StableMatcher() {
    }

    /**
     * @param groupPrefs      group → supervisors, most preferred first
     * @param supervisorPrefs supervisor → groups, most preferred first (a group not listed is unacceptable)
     * @param capacity        supervisor → free slots
     */
    public static Result match(Map<String, List<String>> groupPrefs, Map<String, List<String>> supervisorPrefs,
                               Map<String, Integer> capacity) {
        Map<String, Map<String, Integer>> rank = new HashMap<>();
        for (Map.Entry<String, List<String>> e : supervisorPrefs.entrySet()) {
            Map<String, Integer> r = new HashMap<>();
            for (int i = 0; i < e.getValue().size(); i++) r.put(e.getValue().get(i), i);
            rank.put(e.getKey(), r);
        }
        Map<String, List<String>> held = new HashMap<>();
        Map<String, Integer> next = new HashMap<>();
        Deque<String> free = new ArrayDeque<>(groupPrefs.keySet());
        Map<String, String> assignment = new LinkedHashMap<>();

        while (!free.isEmpty()) {
            String g = free.poll();
            List<String> prefs = groupPrefs.get(g);
            int i = next.getOrDefault(g, 0);
            if (prefs == null || i >= prefs.size()) continue;          // tried everyone: stays unmatched
            next.put(g, i + 1);
            String s = prefs.get(i);
            Map<String, Integer> sRank = rank.get(s);
            int cap = capacity.getOrDefault(s, 0);
            if (sRank == null || !sRank.containsKey(g) || cap <= 0) {
                free.push(g);                                           // unacceptable: try the next choice
                continue;
            }
            List<String> h = held.computeIfAbsent(s, k -> new ArrayList<>());
            h.add(g);
            assignment.put(g, s);
            if (h.size() > cap) {
                String worst = h.get(0);
                for (String x : h) if (sRank.get(x) > sRank.get(worst)) worst = x;
                h.remove(worst);
                assignment.remove(worst);
                free.push(worst);
            }
        }
        List<String> unmatched = new ArrayList<>();
        for (String g : groupPrefs.keySet()) if (!assignment.containsKey(g)) unmatched.add(g);
        return new Result(assignment, unmatched);
    }

    /** True when no group/supervisor pair would both rather be together (used by the tests). */
    public static boolean isStable(Result r, Map<String, List<String>> groupPrefs,
                                   Map<String, List<String>> supervisorPrefs, Map<String, Integer> capacity) {
        Map<String, List<String>> heldBy = new HashMap<>();
        for (Map.Entry<String, String> e : r.assignment.entrySet()) {
            heldBy.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        }
        for (Map.Entry<String, List<String>> ge : groupPrefs.entrySet()) {
            String g = ge.getKey();
            String current = r.assignment.get(g);
            for (String s : ge.getValue()) {
                if (s.equals(current)) break;                           // everything after is worse for g
                List<String> sp = supervisorPrefs.get(s);
                if (sp == null || !sp.contains(g)) continue;
                List<String> h = heldBy.getOrDefault(s, Collections.emptyList());
                if (h.size() < capacity.getOrDefault(s, 0)) return false;   // s has room and would accept g
                for (String x : h) if (sp.indexOf(g) < sp.indexOf(x)) return false;
            }
        }
        return true;
    }
}
