package com.fyporbit.app.core.validation;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.ProposalDraft;

/**
 * Proposal form rules. The same limits are repeated in firestore.rules, so a modified app
 * cannot store an empty or oversized proposal.
 */
public final class ProposalValidator {

    public static final String TITLE = "title";
    public static final String DOMAIN = "domain";
    public static final String DESCRIPTION = "description";
    public static final String OBJECTIVES = "objectives";
    public static final String TECHNOLOGIES = "technologies";
    public static final String GROUP_NAME = "groupName";
    public static final String INVITE_CODE = "inviteCode";
    public static final String REMARK = "remark";

    public static final int TITLE_MIN = 5;
    public static final int TITLE_MAX = 120;
    public static final int DESCRIPTION_MIN = 30;
    public static final int DESCRIPTION_MAX = 4000;
    public static final int OBJECTIVES_MIN = 10;
    public static final int OBJECTIVES_MAX = 2000;
    public static final int TECH_MAX = 10;
    public static final int REMARK_MAX = 2000;

    private ProposalValidator() {
    }

    public static ValidationResult validate(ProposalDraft d) {
        ValidationResult r = new ValidationResult();
        int t = d.getTitle().length();
        if (t == 0) r.addError(TITLE, "Title is required");
        else if (t < TITLE_MIN || t > TITLE_MAX) r.addError(TITLE, "Title must be 5 to 120 characters");

        if (!ProposalDraft.DOMAINS.contains(d.getDomain())) r.addError(DOMAIN, "Choose a domain from the list");

        int desc = d.getDescription().length();
        if (desc < DESCRIPTION_MIN) r.addError(DESCRIPTION, "Describe the problem in at least 30 characters");
        else if (desc > DESCRIPTION_MAX) r.addError(DESCRIPTION, "Description is longer than 4000 characters");

        int obj = d.getObjectives().length();
        if (obj < OBJECTIVES_MIN) r.addError(OBJECTIVES, "List your objectives (at least 10 characters)");
        else if (obj > OBJECTIVES_MAX) r.addError(OBJECTIVES, "Objectives are longer than 2000 characters");

        int tech = d.getTechnologies().size();
        if (tech == 0) r.addError(TECHNOLOGIES, "Add at least one technology, e.g. Java, Firebase");
        else if (tech > TECH_MAX) r.addError(TECHNOLOGIES, "Use at most 10 technologies");
        else {
            for (String s : d.getTechnologies()) {
                if (s.length() > 40) {
                    r.addError(TECHNOLOGIES, "Each technology must be under 40 characters");
                    break;
                }
            }
        }
        return r;
    }

    public static ValidationResult validateGroupName(@Nullable String name) {
        ValidationResult r = new ValidationResult();
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) r.addError(GROUP_NAME, "Group name is required");
        else if (n.length() < 3 || n.length() > 40) r.addError(GROUP_NAME, "Use 3 to 40 characters");
        return r;
    }

    public static ValidationResult validateRemark(boolean required, @Nullable String remark) {
        ValidationResult r = new ValidationResult();
        String s = remark == null ? "" : remark.trim();
        if (required && s.isEmpty()) r.addError(REMARK, "Write a remark so the group knows what to change");
        else if (s.length() > REMARK_MAX) r.addError(REMARK, "Remark is longer than 2000 characters");
        return r;
    }
}
