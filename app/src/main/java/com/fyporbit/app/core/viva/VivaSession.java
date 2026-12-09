package com.fyporbit.app.core.viva;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One practice round: a few questions, each can be retried; the best attempt counts. */
public final class VivaSession {

    private final List<VivaQuestion> questions;
    private final Map<String, Integer> best = new LinkedHashMap<>();
    private final Map<String, Integer> confidence = new LinkedHashMap<>();
    private final Map<String, VivaQuestion.Category> category = new LinkedHashMap<>();
    private int index;

    public VivaSession(List<VivaQuestion> questions) {
        this.questions = new ArrayList<>(questions);
    }

    public VivaQuestion current() {
        return questions.get(index);
    }

    public int index() {
        return index;
    }

    public int size() {
        return questions.size();
    }

    public boolean isLast() {
        return index >= questions.size() - 1;
    }

    /** Records an attempt; returns the improvement over this question's previous best (null on the first try). */
    @Nullable
    public Integer record(VivaQuestion q, AnswerCoach.Feedback f) {
        Integer before = best.get(q.id);
        if (before == null || f.score > before) best.put(q.id, f.score);
        Integer c = confidence.get(q.id);
        if (c == null || f.confidence > c) confidence.put(q.id, f.confidence);
        category.put(q.id, q.category);
        return before == null ? null : f.score - before;
    }

    /** Asks the follow-up next (like a real panel), before moving on. */
    public void insertNext(VivaQuestion followUp) {
        questions.add(index + 1, followUp);
    }

    public boolean next() {
        if (isLast()) return false;
        index++;
        return true;
    }

    public int answered() {
        return best.size();
    }

    public int averageScore() {
        return average(best);
    }

    public int averageConfidence() {
        return average(confidence);
    }

    @Nullable
    public VivaQuestion.Category weakest() {
        return extreme(false);
    }

    @Nullable
    public VivaQuestion.Category strongest() {
        return extreme(true);
    }

    public List<VivaQuestion> questions() {
        return Collections.unmodifiableList(questions);
    }

    private VivaQuestion.Category extreme(boolean max) {
        String pick = null;
        for (Map.Entry<String, Integer> e : best.entrySet()) {
            if (pick == null || (max ? e.getValue() > best.get(pick) : e.getValue() < best.get(pick))) pick = e.getKey();
        }
        return pick == null ? null : category.get(pick);
    }

    private static int average(Map<String, Integer> m) {
        if (m.isEmpty()) return 0;
        int s = 0;
        for (int v : m.values()) s += v;
        return Math.round((float) s / m.size());
    }
}
