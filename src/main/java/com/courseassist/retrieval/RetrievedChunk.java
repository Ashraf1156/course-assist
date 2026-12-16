package com.courseassist.retrieval;

import com.courseassist.ingestion.ChunkMetadata;
import org.springframework.ai.document.Document;

import java.util.Map;

/**
 * A chunk returned by the vector search, with its similarity score and metadata.
 * Typed getters read the metadata map, so the rest of the code never handles raw keys or casts.
 */
public record RetrievedChunk(String text, double score, Map<String, Object> metadata) {

    public static RetrievedChunk from(Document document) {
        double score = document.getScore() == null ? 0.0 : document.getScore();
        return new RetrievedChunk(document.getText(), score, document.getMetadata());
    }

    public String documentId() {
        return string(ChunkMetadata.DOCUMENT_ID);
    }

    public String documentName() {
        return string(ChunkMetadata.DOCUMENT_NAME);
    }

    public String sourceType() {
        return string(ChunkMetadata.SOURCE_TYPE);
    }

    public boolean isTranscript() {
        return "LECTURE_TRANSCRIPT".equals(sourceType());
    }

    public String heading() {
        return string(ChunkMetadata.HEADING);
    }

    public Integer pageNumber() {
        Object value = metadata.get(ChunkMetadata.PAGE_NUMBER);
        return value instanceof Number number ? number.intValue() : null;
    }

    public String lectureNumber() {
        return string(ChunkMetadata.LECTURE_NUMBER);
    }

    public String lectureTitle() {
        return string(ChunkMetadata.LECTURE_TITLE);
    }

    public String timestamp() {
        return string(ChunkMetadata.TIMESTAMP);
    }

    /** Position of the chunk inside its file; used to keep neighbouring chunks in order. */
    public int chunkIndex() {
        Object value = metadata.get(ChunkMetadata.CHUNK_INDEX);
        return value instanceof Number number ? number.intValue() : 0;
    }

    private String string(String key) {
        Object value = metadata.get(key);
        return value == null ? null : value.toString();
    }
}
