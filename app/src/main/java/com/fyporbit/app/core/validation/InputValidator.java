package com.fyporbit.app.core.validation;

import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Validates login and sign-up forms before anything is sent to Firebase.
 * Pure Java so every rule has a JUnit test (see InputValidatorTest).
 */
public final class InputValidator {

    public static final int MAX_EMAIL_LENGTH = 254;
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 128;
    public static final int MIN_NAME_LENGTH = 2;
    public static final int MAX_NAME_LENGTH = 60;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern NAME_PATTERN = Pattern.compile("^[\\p{L} .'-]+$");

    private InputValidator() {
    }

    public static ValidationResult validateLogin(@Nullable String email, @Nullable String password) {
        ValidationResult result = new ValidationResult();
        checkEmail(result, email);
        if (password == null || password.isEmpty()) {
            result.addError(ValidationResult.PASSWORD, "Password is required");
        } else if (password.length() > MAX_PASSWORD_LENGTH) {
            result.addError(ValidationResult.PASSWORD, "Password is too long");
        }
        return result;
    }

    public static ValidationResult validateSignUp(@Nullable String name, @Nullable String email,
                                                  @Nullable String password, @Nullable String confirm) {
        ValidationResult result = new ValidationResult();
        String trimmedName = name == null ? "" : name.trim();
        if (trimmedName.isEmpty()) {
            result.addError(ValidationResult.NAME, "Full name is required");
        } else if (trimmedName.length() < MIN_NAME_LENGTH || trimmedName.length() > MAX_NAME_LENGTH) {
            result.addError(ValidationResult.NAME, "Name must be 2 to 60 characters");
        } else if (!NAME_PATTERN.matcher(trimmedName).matches()) {
            result.addError(ValidationResult.NAME, "Use letters, spaces, dots or hyphens only");
        }
        checkEmail(result, email);
        String policyError = passwordPolicyError(password);
        if (policyError != null) result.addError(ValidationResult.PASSWORD, policyError);
        if (confirm == null || !confirm.equals(password)) {
            result.addError(ValidationResult.CONFIRM, "Passwords do not match");
        }
        return result;
    }

    public static final String DEPARTMENT = "department";
    public static final String STAFF_ROLE = "staffRole";
    public static final String STAFF_ID = "staffId";

    /**
     * Sign-up with the university-domain rule: only addresses ending in one of {@code domains}
     * (comma separated, e.g. "uet.edu.pk,student.uet.edu.pk") may register. Subdomains count.
     */
    public static ValidationResult validateSignUp(@Nullable String name, @Nullable String email,
                                                  @Nullable String password, @Nullable String confirm,
                                                  @Nullable String domains) {
        ValidationResult r = validateSignUp(name, email, password, confirm);
        if (r.errorFor(ValidationResult.EMAIL) == null && !isUniversityEmail(email, domains)) {
            r.addError(ValidationResult.EMAIL, "Use your university email (" + firstDomain(domains) + ")");
        }
        return r;
    }

    public static boolean isUniversityEmail(@Nullable String email, @Nullable String domains) {
        if (domains == null || domains.trim().isEmpty()) return true;
        String e = normalizeEmail(email);
        int at = e.lastIndexOf('@');
        if (at < 0) return false;
        String host = e.substring(at + 1);
        for (String d : domains.split(",")) {
            String dom = d.trim().toLowerCase(java.util.Locale.ROOT);
            if (dom.isEmpty()) continue;
            if (host.equals(dom) || host.endsWith("." + dom)) return true;
        }
        return false;
    }

    private static String firstDomain(@Nullable String domains) {
        if (domains == null) return "";
        String[] parts = domains.split(",");
        return parts.length == 0 ? "" : "@" + parts[0].trim();
    }

    /** Staff access request = sign-up rules + a requestable role + department (+ optional staff id). */
    public static ValidationResult validateStaffRequest(@Nullable String name, @Nullable String email,
                                                        @Nullable String password, @Nullable String confirm,
                                                        @Nullable com.fyporbit.app.data.model.Role role,
                                                        @Nullable String department, @Nullable String staffId) {
        ValidationResult r = validateSignUp(name, email, password, confirm,
                com.fyporbit.app.BuildConfig.UNIVERSITY_EMAIL_DOMAINS);
        if (role == null || !role.isRequestableStaffRole()) {
            r.addError(STAFF_ROLE, "Choose Faculty, Supervisor or Committee");
        }
        String d = department == null ? "" : department.trim();
        if (d.length() < 2 || d.length() > 60) r.addError(DEPARTMENT, "Department is required (2 to 60 characters)");
        String id = staffId == null ? "" : staffId.trim();
        if (id.length() > 30) r.addError(STAFF_ID, "Staff ID is too long");
        else if (!id.isEmpty() && !id.matches("[A-Za-z0-9-/]+")) r.addError(STAFF_ID, "Use letters, digits, - or /");
        return r;
    }

    /** Strong-enough password for a student account: 8+ chars with a letter, a digit and a symbol. */
    @Nullable
    public static String passwordPolicyError(@Nullable String password) {
        if (password == null || password.isEmpty()) return "Password is required";
        if (password.length() < MIN_PASSWORD_LENGTH) return "Use at least 8 characters";
        if (password.length() > MAX_PASSWORD_LENGTH) return "Password is too long";
        boolean letter = false, digit = false, symbol = false;
        for (char c : password.toCharArray()) {
            if (Character.isLetter(c)) letter = true;
            else if (Character.isDigit(c)) digit = true;
            else if (!Character.isWhitespace(c)) symbol = true;
        }
        if (!letter || !digit || !symbol) return "Mix letters, numbers and a symbol";
        return null;
    }

    /** 0 (empty) .. 4 (strong). Drives the strength meter on the sign-up screen. */
    public static int passwordStrength(@Nullable String password) {
        if (password == null || password.isEmpty()) return 0;
        int score = 0;
        if (password.length() >= MIN_PASSWORD_LENGTH) score++;
        if (password.length() >= 12) score++;
        boolean lower = false, upper = false, digit = false, symbol = false;
        for (char c : password.toCharArray()) {
            if (Character.isLowerCase(c)) lower = true;
            else if (Character.isUpperCase(c)) upper = true;
            else if (Character.isDigit(c)) digit = true;
            else if (!Character.isWhitespace(c)) symbol = true;
        }
        int variety = (lower ? 1 : 0) + (upper ? 1 : 0) + (digit ? 1 : 0) + (symbol ? 1 : 0);
        if (variety >= 3) score++;
        if (variety == 4) score++;
        return Math.max(1, Math.min(4, score));
    }

    public static String normalizeEmail(@Nullable String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static void checkEmail(ValidationResult result, @Nullable String email) {
        String value = normalizeEmail(email);
        if (value.isEmpty()) {
            result.addError(ValidationResult.EMAIL, "Email is required");
        } else if (value.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(value).matches()) {
            result.addError(ValidationResult.EMAIL, "Enter a valid email address");
        }
    }
}
