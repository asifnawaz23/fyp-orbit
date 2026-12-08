package com.fyporbit.app.data.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * results/{groupId}: the published copy of a group's grade. It only exists after the coordinator
 * publishes, so students can never see draft marks (those stay in gradeSheets/, which they cannot read).
 */
public final class PublishedResult {

    private final String groupId;
    private final String groupName;
    private final String projectTitle;
    private final double points;
    private final int max;
    private final double percent;
    private final String letter;
    private final Map<String, String> rubric;
    private final Map<String, String> milestones;
    private final String publishedByName;
    private final long publishedAtMillis;

    public PublishedResult(String groupId, String groupName, String projectTitle, double points, int max, double percent,
                           String letter, Map<String, String> rubric, Map<String, String> milestones,
                           String publishedByName, long publishedAtMillis) {
        this.groupId = groupId;
        this.groupName = groupName;
        this.projectTitle = projectTitle;
        this.points = points;
        this.max = max;
        this.percent = percent;
        this.letter = letter;
        this.rubric = new LinkedHashMap<>(rubric);
        this.milestones = new LinkedHashMap<>(milestones);
        this.publishedByName = publishedByName;
        this.publishedAtMillis = publishedAtMillis;
    }

    public static PublishedResult fromMap(String id, Map<String, Object> data) {
        MapReader m = new MapReader(data);
        Object pts = data == null ? null : data.get("points");
        Object pct = data == null ? null : data.get("percent");
        return new PublishedResult(id, m.string("groupName", ""), m.string("projectTitle", ""),
                pts instanceof Number ? ((Number) pts).doubleValue() : 0, m.integer("max", 0),
                pct instanceof Number ? ((Number) pct).doubleValue() : 0, m.string("letter", ""),
                rubricOrder(m.stringMap("rubric")), new java.util.TreeMap<>(m.stringMap("milestones")),
                m.string("publishedByName", ""), m.millis("publishedAt"));
    }

    /** Firestore maps lose their order: put rubric lines back in rubric order (unknown labels last). */
    private static Map<String, String> rubricOrder(Map<String, String> in) {
        Map<String, String> out = new LinkedHashMap<>();
        for (com.fyporbit.app.core.grading.Criterion c : com.fyporbit.app.core.grading.Criterion.values()) {
            if (in.containsKey(c.label)) out.put(c.label, in.get(c.label));
        }
        for (Map.Entry<String, String> e : new java.util.TreeMap<>(in).entrySet()) out.putIfAbsent(e.getKey(), e.getValue());
        return out;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public String getProjectTitle() {
        return projectTitle;
    }

    public double getPoints() {
        return points;
    }

    public int getMax() {
        return max;
    }

    public double getPercent() {
        return percent;
    }

    public String getLetter() {
        return letter;
    }

    public Map<String, String> getRubric() {
        return Collections.unmodifiableMap(rubric);
    }

    public Map<String, String> getMilestones() {
        return Collections.unmodifiableMap(milestones);
    }

    public String getPublishedByName() {
        return publishedByName;
    }

    public long getPublishedAtMillis() {
        return publishedAtMillis;
    }

    /** "68/80 (85%) · A". */
    public String summary() {
        String pts = points == Math.rint(points) ? String.valueOf((long) points) : String.format(java.util.Locale.ROOT, "%.1f", points);
        return pts + "/" + max + " (" + Math.round(percent) + "%) · " + letter;
    }
}
