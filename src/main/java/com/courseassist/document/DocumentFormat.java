package com.courseassist.document;

import java.util.Locale;
import java.util.Optional;

/**
 * Every file format accepted by the upload endpoint.
 */
public enum DocumentFormat {

    PDF,
    DOCX,
    TXT,
    MD,
    VTT,
    SRT;

    /** Returns the format for a file name such as {@code "lecture-01.vtt"}, or empty if unsupported. */
    public static Optional<DocumentFormat> fromFileName(String fileName) {
        if (fileName == null) {
            return Optional.empty();
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return Optional.empty();
        }
        String extension = fileName.substring(dot + 1).toUpperCase(Locale.ROOT);
        for (DocumentFormat format : values()) {
            if (format.name().equals(extension)) {
                return Optional.of(format);
            }
        }
        return Optional.empty();
    }

    /** True for VTT and SRT, the formats that carry timestamps. */
    public boolean hasTimestamps() {
        return this == VTT || this == SRT;
    }
}
