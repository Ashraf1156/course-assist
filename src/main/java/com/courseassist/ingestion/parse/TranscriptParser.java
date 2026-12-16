package com.courseassist.ingestion.parse;

import java.util.List;

/**
 * Strategy interface for lecture transcripts (VTT, SRT, TXT, MD).
 * Timed formats return cues with start and end times; untimed formats return cues without times.
 */
public interface TranscriptParser {

    /**
     * @param content the complete file content
     * @return the cues in order of appearance; cues with no text are skipped
     */
    List<TranscriptCue> parse(byte[] content);
}
