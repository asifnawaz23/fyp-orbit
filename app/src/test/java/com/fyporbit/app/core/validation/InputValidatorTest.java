package com.fyporbit.app.core.validation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InputValidatorTest {

    @Test
    public void emptyEmail_showsRequiredError() {
        ValidationResult r = InputValidator.validateLogin("", "secret123");
        assertFalse(r.isValid());
        assertEquals("Email is required", r.errorFor(ValidationResult.EMAIL));
        assertNull(r.errorFor(ValidationResult.PASSWORD));
    }

    @Test
    public void whitespaceEmail_countsAsEmpty() {
        assertEquals("Email is required",
                InputValidator.validateLogin("   ", "x").errorFor(ValidationResult.EMAIL));
    }

    @Test
    public void malformedEmail_isRejected() {
        assertEquals("Enter a valid email address",
                InputValidator.validateLogin("ayesha@", "x").errorFor(ValidationResult.EMAIL));
        assertEquals("Enter a valid email address",
                InputValidator.validateLogin("ayesha.example.edu", "x").errorFor(ValidationResult.EMAIL));
    }

    @Test
    public void emptyPassword_showsRequiredError() {
        ValidationResult r = InputValidator.validateLogin("a@example.edu", "");
        assertEquals("Password is required", r.errorFor(ValidationResult.PASSWORD));
    }

    @Test
    public void validLogin_hasNoErrors() {
        assertTrue(InputValidator.validateLogin(" A@Example.edu ", "anything").isValid());
    }

    @Test
    public void normalizeEmail_trimsAndLowercases() {
        assertEquals("a@example.edu", InputValidator.normalizeEmail("  A@Example.EDU "));
    }

    @Test
    public void passwordPolicy_requiresLengthAndMix() {
        assertEquals("Use at least 8 characters", InputValidator.passwordPolicyError("Ab1#"));
        assertEquals("Mix letters, numbers and a symbol", InputValidator.passwordPolicyError("abcdefgh1"));
        assertNull(InputValidator.passwordPolicyError("Orbit#2026"));
    }

    @Test
    public void signUp_reportsEveryBadField() {
        ValidationResult r = InputValidator.validateSignUp("A", "bad", "short", "different");
        assertEquals("Name must be 2 to 60 characters", r.errorFor(ValidationResult.NAME));
        assertEquals("Enter a valid email address", r.errorFor(ValidationResult.EMAIL));
        assertEquals("Use at least 8 characters", r.errorFor(ValidationResult.PASSWORD));
        assertEquals("Passwords do not match", r.errorFor(ValidationResult.CONFIRM));
    }

    @Test
    public void signUp_rejectsScriptLikeName() {
        ValidationResult r = InputValidator.validateSignUp("<script>", "a@example.edu", "Orbit#2026", "Orbit#2026");
        assertEquals("Use letters, spaces, dots or hyphens only", r.errorFor(ValidationResult.NAME));
    }

    @Test
    public void signUp_validInput() {
        assertTrue(InputValidator.validateSignUp("Ayesha Khan", "a@example.edu", "Orbit#2026", "Orbit#2026").isValid());
    }

    @Test
    public void passwordStrength_increasesWithVariety() {
        assertEquals(0, InputValidator.passwordStrength(""));
        assertTrue(InputValidator.passwordStrength("abc") < InputValidator.passwordStrength("Orbit#2026"));
        assertEquals(4, InputValidator.passwordStrength("Orbit#2026-Long"));
    }
}
