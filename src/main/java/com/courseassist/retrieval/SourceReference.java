package com.courseassist.retrieval;

import com.courseassist.document.SourceType;

/**
 * One source shown under an answer. Transcript fields and document fields are filled only for the
 * matching source type; everything that is unknown stays {@code null} (never invented).
 *
 * @param sourceType      COURSE_DOCUMENT or LECTURE_TRANSCRIPT
 * @param documentName    file name of the document or transcript
 * @param sectionHeading  heading of the section (documents), or {@code null}
 * @param pageNumber      PDF page, or {@code null}
 * @param lectureNumber   lecture number (transcripts), or {@code null} when the file has none
 * @param lectureTitle    lecture title (transcripts)
 * @param timestamp      readable start time such as {@code 02:15} (VTT/SRT only), or {@code null}
 * @param transcriptFile  transcript file name (transcripts only)
 * @param excerpt        the text of the retrieved chunk, shortened for display
 * @param score          similarity score from the vector search (0 to 1, higher is closer)
 */
public record SourceReference(
        SourceType sourceType,
        String documentName,
        String sectionHeading,
        Integer pageNumber,
        String lectureNumber,
        String lectureTitle,
        String timestamp,
        String transcriptFile,
        String excerpt,
        double score) {

    private static final int EXCERPT_LENGTH = 320;

    public static SourceReference from(RetrievedChunk chunk) {
        boolean transcript = chunk.isTranscript();
        return new SourceReference(
                transcript ? SourceType.LECTURE_TRANSCRIPT : SourceType.COURSE_DOCUMENT,
                chunk.documentName(),
                transcript ? null : chunk.heading(),
                transcript ? null : chunk.pageNumber(),
                transcript ? chunk.lectureNumber() : null,
                transcript ? chunk.lectureTitle() : null,
                transcript ? chunk.timestamp() : null,
                transcript ? chunk.documentName() : null,
                excerpt(chunk.text()),
                Math.round(chunk.score() * 1000) / 1000.0);
    }

    static String excerpt(String text) {
        String flat = text.replaceAll("\\s+", " ").strip();
        if (flat.length() <= EXCERPT_LENGTH) {
            return flat;
        }
        int cut = flat.lastIndexOf(' ', EXCERPT_LENGTH);
        return flat.substring(0, cut > 0 ? cut : EXCERPT_LENGTH) + " …";
    }
}
