package com.fyporbit.app.core.grading;

import androidx.annotation.Nullable;

/**
 * The defense rubric. Each panel member scores every criterion out of {@link #max}. The keys are stored
 * in Firestore and checked by the security rules, so renaming a key is a data migration.
 */
public enum Criterion {
    PROBLEM("problem", "Problem & objectives", 10),
    DESIGN("design", "Design & architecture", 10),
    IMPLEMENTATION("implementation", "Implementation quality", 10),
    TESTING("testing", "Testing & validation", 10),
    PRESENTATION("presentation", "Presentation & demo", 10),
    VIVA("viva", "Viva answers", 10);

    public final String key;
    public final String label;
    public final int max;

    Criterion(String key, String label, int max) {
        this.key = key;
        this.label = label;
        this.max = max;
    }

    public static int rubricMax() {
        int sum = 0;
        for (Criterion c : values()) sum += c.max;
        return sum;
    }

    @Nullable
    public static Criterion fromKey(String key) {
        for (Criterion c : values()) if (c.key.equals(key)) return c;
        return null;
    }
}
