package com.fyporbit.app.core.insight;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.ArchiveProject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Immutable archive filter: year, domain, supervisor, language, technology and free text.
 * Each {@link #with} returns a new filter, so the screen can keep the current one in a field and
 * no other thread ever sees a half-changed filter.
 */
public final class ArchiveFilter {

    public enum Dimension {
        YEAR("Year"), DOMAIN("Domain"), SUPERVISOR("Supervisor"), LANGUAGE("Language"), TECHNOLOGY("Technology");

        public final String label;

        Dimension(String label) {
            this.label = label;
        }

        List<String> valuesOf(ArchiveProject p) {
            switch (this) {
                case YEAR:
                    return Collections.singletonList(String.valueOf(p.getYear()));
                case DOMAIN:
                    return Collections.singletonList(p.getDomain());
                case SUPERVISOR:
                    return p.getSupervisorName().isEmpty() ? Collections.emptyList()
                            : Collections.singletonList(p.getSupervisorName());
                case LANGUAGE:
                    return p.getLanguages();
                default:
                    return p.getTechnologies();
            }
        }
    }

    public static final ArchiveFilter NONE = new ArchiveFilter(new EnumMap<>(Dimension.class), "");

    private final Map<Dimension, String> selected;
    private final String query;

    private ArchiveFilter(Map<Dimension, String> selected, String query) {
        this.selected = selected;
        this.query = query;
    }

    /** New filter with one dimension set; null or "Any" clears it. */
    public ArchiveFilter with(Dimension d, @Nullable String value) {
        Map<Dimension, String> copy = new EnumMap<>(Dimension.class);
        copy.putAll(selected);
        if (value == null || value.isEmpty() || value.equals("Any")) copy.remove(d);
        else copy.put(d, value);
        return new ArchiveFilter(copy, query);
    }

    public ArchiveFilter withQuery(@Nullable String q) {
        return new ArchiveFilter(selected, q == null ? "" : q.trim());
    }

    @Nullable
    public String get(Dimension d) {
        return selected.get(d);
    }

    public boolean isEmpty() {
        return selected.isEmpty() && query.isEmpty();
    }

    public boolean matches(ArchiveProject p) {
        for (Map.Entry<Dimension, String> e : selected.entrySet()) {
            boolean hit = false;
            for (String v : e.getKey().valuesOf(p)) if (v.equalsIgnoreCase(e.getValue())) hit = true;
            if (!hit) return false;
        }
        if (query.isEmpty()) return true;
        String q = query.toLowerCase(Locale.ROOT);
        return p.searchableText().toLowerCase(Locale.ROOT).contains(q)
                || p.getSupervisorName().toLowerCase(Locale.ROOT).contains(q);
    }

    public List<ArchiveProject> apply(List<ArchiveProject> all) {
        List<ArchiveProject> out = new ArrayList<>();
        for (ArchiveProject p : all) if (matches(p)) out.add(p);
        out.sort((a, b) -> {
            int c = Integer.compare(b.getYear(), a.getYear());
            return c != 0 ? c : a.getTitle().compareTo(b.getTitle());
        });
        return out;
    }

    /** Distinct values of one dimension, for the filter menu. Years newest first, others A–Z. */
    public static List<String> options(List<ArchiveProject> all, Dimension d) {
        TreeSet<String> set = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (ArchiveProject p : all) set.addAll(d.valuesOf(p));
        List<String> out = new ArrayList<>(set);
        if (d == Dimension.YEAR) Collections.reverse(out);
        return out;
    }
}
