package com.courseassist.ingestion.parse;

import java.util.List;

/**
 * Strategy interface for course documents (PDF, DOCX, TXT, MD).
 *
 * <p>Each implementation turns the raw bytes into {@link ParsedSection}s and keeps the structure
 * (headings or pages) where the format has one. Using an interface lets the ingestion code stay the
 * same for every format, and makes each parser easy to test on its own.
 */
public interface CourseDocumentParser {

    /**
     * @param content  the complete file content
     * @param fileName the original file name (used when the file has no heading of its own)
     * @return the sections in reading order; empty sections are never returned
     */
    List<ParsedSection> parse(byte[] content, String fileName);
}
