package com.fyporbit.app.core.validation;

import androidx.annotation.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Rules for tasks, evidence, milestones and weekly remarks (mirrored in firestore.rules / storage.rules). */
public final class TaskValidator {

    public static final String TITLE = "taskTitle";
    public static final String ASSIGNEE = "assignee";
    public static final String DUE = "due";
    public static final String NOTE = "note";
    public static final String TEXT = "text";

    public static final List<String> EVIDENCE_TYPES =
            Collections.unmodifiableList(Arrays.asList("application/pdf", "image/png", "image/jpeg"));
    public static final long EVIDENCE_MAX_BYTES = 10L * 1024 * 1024;

    private TaskValidator() {
    }

    /** New task: title, a group member as assignee, and a deadline that is not in the past. */
    public static ValidationResult validateNewTask(@Nullable String title, @Nullable String assigneeUid,
                                                   long dueAtMillis, long nowMillis) {
        ValidationResult r = new ValidationResult();
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) r.addError(TITLE, "Task title is required");
        else if (t.length() < 3 || t.length() > 120) r.addError(TITLE, "Use 3 to 120 characters");
        if (assigneeUid == null || assigneeUid.isEmpty()) r.addError(ASSIGNEE, "Choose who will do this task");
        if (dueAtMillis <= 0) r.addError(DUE, "Pick a deadline");
        else if (dueAtMillis <= nowMillis) r.addError(DUE, "Deadline cannot be in the past");
        return r;
    }

    /** Submitting work needs a short note or a file, so the supervisor has something to review. */
    public static ValidationResult validateSubmission(@Nullable String note, boolean hasFile) {
        ValidationResult r = new ValidationResult();
        String n = note == null ? "" : note.trim();
        if (n.isEmpty() && !hasFile) r.addError(NOTE, "Add a short note or attach evidence");
        else if (n.length() > 1000) r.addError(NOTE, "Note is longer than 1000 characters");
        return r;
    }

    /** Text of a review remark or a weekly remark. */
    public static ValidationResult validateText(boolean required, @Nullable String text, int max) {
        ValidationResult r = new ValidationResult();
        String s = text == null ? "" : text.trim();
        if (required && s.isEmpty()) r.addError(TEXT, "Write a short remark");
        else if (s.length() > max) r.addError(TEXT, "Text is longer than " + max + " characters");
        return r;
    }

    @Nullable
    public static String checkEvidence(@Nullable String mime, long size) {
        if (mime == null || !EVIDENCE_TYPES.contains(mime)) return "Attach a PDF, PNG or JPG file";
        if (size <= 0) return "The selected file is empty or unreadable";
        if (size > EVIDENCE_MAX_BYTES) return "Evidence must be 10 MB or smaller";
        return null;
    }

    public static String extensionFor(String mime) {
        switch (mime) {
            case "image/png":
                return "png";
            case "image/jpeg":
                return "jpg";
            default:
                return "pdf";
        }
    }
}
