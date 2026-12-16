package com.courseassist.ingestion;

import com.courseassist.document.DocumentFormat;
import com.courseassist.document.SourceType;

import java.util.UUID;

/** What the client receives after a successful upload. */
public record IngestionResult(UUID documentId, String fileName, SourceType sourceType,
                              DocumentFormat fileFormat, String lectureNumber, int chunkCount) {
}
