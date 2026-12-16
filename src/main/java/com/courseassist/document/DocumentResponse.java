package com.courseassist.document;

import java.time.Instant;
import java.util.UUID;

/** One uploaded file as returned by {@code GET /api/courses/{courseId}/documents}. */
public record DocumentResponse(UUID id, String fileName, SourceType sourceType, DocumentFormat fileFormat,
                               String lectureNumber, int chunkCount, Instant uploadedAt) {

    public static DocumentResponse from(CourseDocument document) {
        String lectureNumber = document.getLecture() == null ? null : document.getLecture().getLectureNumber();
        return new DocumentResponse(document.getId(), document.getFileName(), document.getSourceType(),
                document.getFileFormat(), lectureNumber, document.getChunkCount(), document.getUploadedAt());
    }
}
