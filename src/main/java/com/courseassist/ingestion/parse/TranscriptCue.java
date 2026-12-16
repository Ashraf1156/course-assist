package com.courseassist.ingestion.parse;

import java.time.Duration;

/**
 * One caption/subtitle cue of a lecture transcript.
 *
 * @param start the time the cue starts in the video, or {@code null} for untimed text (TXT / MD transcripts)
 * @param end   the time the cue ends, or {@code null} for untimed text
 * @param text  the spoken text of the cue, without markup
 */
public record TranscriptCue(Duration start, Duration end, String text) {

    /** True when the cue carries a timestamp (VTT or SRT). */
    public boolean isTimed() {
        return start != null;
    }
}
