package com.fyporbit.app.core.validation;

import androidx.annotation.Nullable;

/** Allowed proposal attachments. Storage rules enforce the same type and size on the server. */
public final class PdfPolicy {

    public static final String MIME = "application/pdf";
    public static final long MAX_BYTES = 10L * 1024 * 1024;

    private PdfPolicy() {
    }

    /** Returns an error message, or null when the file is acceptable. */
    @Nullable
    public static String check(@Nullable String mimeType, long sizeBytes) {
        if (!MIME.equals(mimeType)) return "Only PDF files can be attached";
        if (sizeBytes <= 0) return "The selected file is empty or unreadable";
        if (sizeBytes > MAX_BYTES) return "PDF must be 10 MB or smaller";
        return null;
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0);
        return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }
}
