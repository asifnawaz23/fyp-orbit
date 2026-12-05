package com.fyporbit.app.core.validation;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Field name -> error message. Empty means every field is valid. */
public final class ValidationResult {

    public static final String EMAIL = "email";
    public static final String PASSWORD = "password";
    public static final String CONFIRM = "confirm";
    public static final String NAME = "name";

    private final Map<String, String> errors = new LinkedHashMap<>();

    void addError(String field, String message) {
        if (!errors.containsKey(field)) errors.put(field, message);
    }

    public boolean isValid() {
        return errors.isEmpty();
    }

    @Nullable
    public String errorFor(String field) {
        return errors.get(field);
    }

    public Map<String, String> getErrors() {
        return Collections.unmodifiableMap(errors);
    }
}
