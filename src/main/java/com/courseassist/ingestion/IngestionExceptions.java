package com.courseassist.ingestion;

/**
 * Exceptions raised by the upload pipeline. The global exception handler maps them to HTTP codes:
 * {@link UnsupportedFormat} and {@link UploadRejected} to 400, {@link DuplicateDocument} to 409.
 */
public final class IngestionExceptions {

    private IngestionExceptions() {
    }

    /** The extension is not a supported format, or the format does not fit the chosen source type. */
    public static class UnsupportedFormat extends RuntimeException {
        public UnsupportedFormat(String message) {
            super(message);
        }
    }

    /** The upload is well-formed but cannot be used (empty file, no readable text, missing lecture number). */
    public static class UploadRejected extends RuntimeException {
        public UploadRejected(String message) {
            super(message);
        }
    }

    /** The same file content was already ingested into this course. */
    public static class DuplicateDocument extends RuntimeException {
        public DuplicateDocument(String fileName) {
            super("The file '" + fileName + "' has already been uploaded to this course");
        }
    }
}
