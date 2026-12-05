package com.fyporbit.app.core;

import androidx.annotation.Nullable;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.Random;

/**
 * 6-character group invite codes. Uses SecureRandom (not guessable) and an alphabet without
 * look-alike characters (no 0/O, 1/I/L) so codes are easy to read aloud.
 * 32^6 ≈ 1 billion combinations, and invites can only be read one code at a time (no listing).
 */
public final class InviteCodes {

    public static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    public static final int LENGTH = 6;
    private static final SecureRandom SECURE = new SecureRandom();

    private InviteCodes() {
    }

    public static String generate() {
        return generate(SECURE);
    }

    static String generate(Random random) {
        StringBuilder sb = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return sb.toString();
    }

    /** " k7p-2xq " → "K7P2XQ" */
    public static String normalize(@Nullable String input) {
        return input == null ? "" : input.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    public static boolean isValid(@Nullable String code) {
        if (code == null || code.length() != LENGTH) return false;
        for (char c : code.toCharArray()) if (ALPHABET.indexOf(c) < 0) return false;
        return true;
    }
}
