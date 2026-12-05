package com.fyporbit.app.data.model;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Locale;

/**
 * Abstract parent of every FYP Orbit account (Abstraction + Inheritance).
 * Common identity lives here; each subclass decides its own dashboard (Polymorphism).
 * Fields are private and only readable through getters (Encapsulation).
 */
public abstract class User {

    private final String uid;
    private final String name;
    private final String email;

    protected User(@NonNull String uid, @NonNull String name, @NonNull String email) {
        this.uid = uid;
        this.name = name;
        this.email = email;
    }

    public String getUid() {
        return uid;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    /** Each role reports which role it is. */
    public abstract Role getRole();

    /** Each role builds its own dashboard cards: the same call gives different screens. */
    public abstract List<DashboardTile> getDashboardTiles();

    /** One line under the greeting, e.g. what this role should focus on today. */
    public abstract String getFocusLine();

    /** Two-letter initials for the avatar badge. */
    public String getInitials() {
        String[] parts = name.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (HONORIFICS.contains(part.toLowerCase(Locale.ROOT).replace(".", ""))) continue;
            if (!part.isEmpty()) sb.append(part.charAt(0));
            if (sb.length() == 2) break;
        }
        return sb.length() == 0 ? "?" : sb.toString().toUpperCase(Locale.ROOT);
    }

    /** First real name, skipping titles: "Ms. Hina Raza" → "Hina", "Dr. Usman Tariq" → "Usman". */
    public String getFirstName() {
        String[] parts = name.trim().split("\\s+");
        for (String part : parts) {
            String p = part.toLowerCase(Locale.ROOT).replace(".", "");
            if (!HONORIFICS.contains(p)) return part;
        }
        return parts.length > 0 ? parts[0] : "";
    }

    private static final java.util.Set<String> HONORIFICS = new java.util.HashSet<>(
            java.util.Arrays.asList("dr", "mr", "ms", "mrs", "miss", "prof", "engr", "sir"));
}
