package com.courseassist.ingestion.chunk;

import java.time.Duration;

/**
 * One piece of text that will be embedded and stored in the vector store.
 *
 * @param text       the text of the chunk
 * @param heading    heading of the section the chunk belongs to (documents), or {@code null}
 * @param pageNumber PDF page number, or {@code null}
 * @param start      start time of the first cue (transcripts with timestamps), or {@code null}
 * @param end        end time of the last cue, or {@code null}
 */
public record Chunk(String text, String heading, Integer pageNumber, Duration start, Duration end) {
}
