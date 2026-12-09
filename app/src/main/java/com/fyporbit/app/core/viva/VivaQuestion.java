package com.fyporbit.app.core.viva;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** One examiner question about the student's own project, with what a good answer covers. */
public final class VivaQuestion {

    public enum Category {
        INTRO("🎯 Intro"), PROBLEM("❓ Problem"), DESIGN("🏗️ Design"), TECH("🧰 Tech choice"),
        TESTING("🧪 Testing"), FAILURE("🔥 What if"), SECURITY("🔐 Security"), TEAM("👥 Your role"),
        FUTURE("🚀 Future"), FOLLOW_UP("🎤 Follow-up");

        public final String label;

        Category(String label) {
            this.label = label;
        }
    }

    public final String id;
    public final Category category;
    public final String text;
    public final List<KeyPoint> keyPoints;
    /** A short skeleton the student can use to shape the answer ("Say: … ➡️ … ➡️ …"). */
    public final String outline;
    @Nullable public final String followUpTemplate;

    public VivaQuestion(String id, Category category, String text, List<KeyPoint> keyPoints, String outline,
                        @Nullable String followUpTemplate) {
        this.id = id;
        this.category = category;
        this.text = text;
        this.keyPoints = Collections.unmodifiableList(keyPoints);
        this.outline = outline;
        this.followUpTemplate = followUpTemplate;
    }

    /** What a real panel asks next when the answer skipped something. */
    public VivaQuestion followUp(KeyPoint missed) {
        String t = followUpTemplate == null
                ? "You didn't mention " + missed.label + ". Can you explain that part?"
                : String.format(followUpTemplate, missed.label);
        return new VivaQuestion(id + "_fu", Category.FOLLOW_UP, t, Collections.singletonList(missed),
                "Say: " + missed.label + " ➡️ why it matters in your project", null);
    }
}
