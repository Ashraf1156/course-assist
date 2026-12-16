package com.courseassist.ingestion.parse;

/**
 * A piece of a course document with its location: the heading it sits under (if any) and the
 * PDF page number (if the file has pages). Produced by the document parsers and split into chunks later.
 *
 * @param heading    the heading or section title, or {@code null} when the file has none
 * @param pageNumber the 1-based page number for PDF files, otherwise {@code null}
 * @param text       plain text of the section, with line breaks kept
 */
public record ParsedSection(String heading, Integer pageNumber, String text) {
}
