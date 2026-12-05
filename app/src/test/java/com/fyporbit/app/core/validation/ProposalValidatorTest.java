package com.fyporbit.app.core.validation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fyporbit.app.core.InviteCodes;
import com.fyporbit.app.data.model.ProposalDraft;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class ProposalValidatorTest {

    private static ProposalDraft valid() {
        return new ProposalDraft("Smart Attendance", "Mobile Applications",
                "QR based attendance system for university classes with analytics.",
                "Reduce proxy attendance and save time.", Arrays.asList("Java", "Firebase"));
    }

    @Test
    public void validDraftPasses() {
        assertTrue(ProposalValidator.validate(valid()).isValid());
    }

    @Test
    public void emptyDraftReportsEveryField() {
        ValidationResult r = ProposalValidator.validate(new ProposalDraft("", "", "", "", Collections.emptyList()));
        assertEquals("Title is required", r.errorFor(ProposalValidator.TITLE));
        assertEquals("Choose a domain from the list", r.errorFor(ProposalValidator.DOMAIN));
        assertEquals("Describe the problem in at least 30 characters", r.errorFor(ProposalValidator.DESCRIPTION));
        assertEquals("List your objectives (at least 10 characters)", r.errorFor(ProposalValidator.OBJECTIVES));
        assertEquals("Add at least one technology, e.g. Java, Firebase", r.errorFor(ProposalValidator.TECHNOLOGIES));
    }

    @Test
    public void unknownDomainIsRejected() {
        ProposalDraft d = new ProposalDraft("Smart Attendance", "Time Travel", valid().getDescription(),
                valid().getObjectives(), valid().getTechnologies());
        assertEquals("Choose a domain from the list", ProposalValidator.validate(d).errorFor(ProposalValidator.DOMAIN));
    }

    @Test
    public void technologiesAreParsedTrimmedAndDeduplicated() {
        assertEquals(Arrays.asList("Java", "Firebase", "ML Kit"),
                ProposalDraft.parseTechnologies(" Java, Firebase,, Java,\n  ML   Kit "));
    }

    @Test
    public void tooManyTechnologiesRejected() {
        ProposalDraft d = new ProposalDraft("Smart Attendance", "Other", valid().getDescription(), valid().getObjectives(),
                Arrays.asList("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k"));
        assertEquals("Use at most 10 technologies", ProposalValidator.validate(d).errorFor(ProposalValidator.TECHNOLOGIES));
    }

    @Test
    public void remarkRequiredForChangesAndRejection() {
        assertFalse(ProposalValidator.validateRemark(true, "  ").isValid());
        assertTrue(ProposalValidator.validateRemark(false, "").isValid());
        assertTrue(ProposalValidator.validateRemark(true, "Narrow the scope").isValid());
    }

    @Test
    public void groupNameLength() {
        assertFalse(ProposalValidator.validateGroupName("AB").isValid());
        assertTrue(ProposalValidator.validateGroupName("Team Orbit").isValid());
    }

    // ---------- PDF policy ----------
    @Test
    public void pdfPolicyChecksTypeAndSize() {
        assertNull(PdfPolicy.check("application/pdf", 2_000_000));
        assertEquals("Only PDF files can be attached", PdfPolicy.check("image/png", 100));
        assertEquals("The selected file is empty or unreadable", PdfPolicy.check("application/pdf", 0));
        assertEquals("PDF must be 10 MB or smaller", PdfPolicy.check("application/pdf", PdfPolicy.MAX_BYTES + 1));
        assertEquals("1.5 MB", PdfPolicy.formatSize(1_572_864));
    }

    // ---------- invite codes ----------
    @Test
    public void inviteCodesUseSafeAlphabetAndNormalize() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            String code = InviteCodes.generate();
            assertTrue(code, InviteCodes.isValid(code));
            seen.add(code);
        }
        assertTrue(seen.size() > 490); // practically unique
        assertEquals("K7P2XQ", InviteCodes.normalize(" k7p-2xq "));
        assertFalse(InviteCodes.isValid("ABC10O")); // 1, 0 and O are excluded look-alikes
        assertFalse(InviteCodes.isValid("ABC"));
    }
}
