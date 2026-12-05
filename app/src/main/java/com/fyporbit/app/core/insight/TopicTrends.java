package com.fyporbit.app.core.insight;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Counts projects per domain and per year, and finds which domain grew the most. */
public final class TopicTrends {

    /** One project for counting: its year and domain. */
    public static final class Item {
        final int year;
        final String domain;

        public Item(int year, String domain) {
            this.year = year;
            this.domain = domain == null || domain.trim().isEmpty() ? DomainClassifier.OTHER : domain.trim();
        }
    }

    /** Totals of one domain. */
    public static final class DomainTrend {
        public final String domain;
        public final int total;
        /** year → count, ascending years. */
        public final Map<Integer, Integer> byYear;
        /** Count in the latest year minus the year before. */
        public final int change;

        DomainTrend(String domain, int total, Map<Integer, Integer> byYear, int change) {
            this.domain = domain;
            this.total = total;
            this.byYear = Collections.unmodifiableMap(byYear);
            this.change = change;
        }
    }

    private final List<DomainTrend> domains;
    private final List<Integer> years;
    private final int totalProjects;

    public TopicTrends(List<Item> items) {
        TreeSet<Integer> ys = new TreeSet<>();
        Map<String, Map<Integer, Integer>> counts = new LinkedHashMap<>();
        for (Item i : items) {
            ys.add(i.year);
            counts.computeIfAbsent(i.domain, k -> new TreeMap<>()).merge(i.year, 1, Integer::sum);
        }
        years = new ArrayList<>(ys);
        totalProjects = items.size();
        int latest = years.isEmpty() ? 0 : years.get(years.size() - 1);
        int previous = years.size() < 2 ? latest : years.get(years.size() - 2);
        List<DomainTrend> out = new ArrayList<>();
        for (Map.Entry<String, Map<Integer, Integer>> e : counts.entrySet()) {
            int total = 0;
            for (int c : e.getValue().values()) total += c;
            int now = e.getValue().getOrDefault(latest, 0);
            int before = years.size() < 2 ? now : e.getValue().getOrDefault(previous, 0);
            out.add(new DomainTrend(e.getKey(), total, e.getValue(), now - before));
        }
        out.sort((a, b) -> {
            int c = Integer.compare(b.total, a.total);
            return c != 0 ? c : a.domain.compareTo(b.domain);
        });
        domains = Collections.unmodifiableList(out);
    }

    public List<DomainTrend> getDomains() {
        return domains;
    }

    public List<Integer> getYears() {
        return Collections.unmodifiableList(years);
    }

    public int getTotalProjects() {
        return totalProjects;
    }

    /** Domain with the largest growth from the previous year to the latest, or null if none grew. */
    public DomainTrend rising() {
        DomainTrend best = null;
        for (DomainTrend d : domains) {
            if (d.change > 0 && (best == null || d.change > best.change)) best = d;
        }
        return best;
    }

    /** Share of all projects, 0..100. */
    public float percentOf(DomainTrend d) {
        return totalProjects == 0 ? 0 : d.total * 100f / totalProjects;
    }
}
