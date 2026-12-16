package com.courseassist.ingestion.parse;

/** The file could not be read as the format its extension claims (corrupt file, wrong format, ...). */
public class DocumentReadException extends RuntimeException {

    public DocumentReadException(String message, Throwable cause) {
        super(message, cause);
    }
}
