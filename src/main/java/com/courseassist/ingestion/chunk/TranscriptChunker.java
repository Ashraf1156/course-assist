package com.courseassist.ingestion.chunk;

import com.courseassist.ingestion.parse.TranscriptCue;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Groups transcript cues into chunks for embedding.
 *
 * <p>Timed cues (VTT, SRT): cues are added to the current chunk until it reaches the target size and
 * the last cue ends a sentence. The chunk then keeps the start time of its first cue and the end time of
 * its last cue, so a search result can point to the exact moment in the video.
 *
 * <p>Untimed cues (TXT, MD transcripts): paragraphs are grouped the same way, without times.
 *
 * <p>A chunk is closed at a hard limit (1.5 times the target) even if no sentence has ended,
 * because auto-generated captions often have no punctuation.
 */
@Component
public class TranscriptChunker {

    private static final double HARD_LIMIT_FACTOR = 1.5;

    /**
     * @param cues        the cues in order
     * @param targetChars the size a chunk should reach before it is closed at a sentence end
     */
    public List<Chunk> chunk(List<TranscriptCue> cues, int targetChars) {
        if (targetChars <= 0) {
            throw new IllegalArgumentException("targetChars must be positive");
        }
        int hardLimit = (int) (targetChars * HARD_LIMIT_FACTOR);
        List<Chunk> chunks = new ArrayList<>();

        StringBuilder text = new StringBuilder();
        Duration start = null;
        Duration end = null;

        for (TranscriptCue cue : cues) {
            if (text.length() > 0) {
                text.append(' ');
            }
            text.append(cue.text());
            if (cue.isTimed()) {
                if (start == null) {
                    start = cue.start();
                }
                end = cue.end();
            }

            boolean reachedTarget = text.length() >= targetChars && endsSentence(cue.text());
            boolean reachedHardLimit = text.length() >= hardLimit;
            if (reachedTarget || reachedHardLimit) {
                chunks.add(new Chunk(text.toString(), null, null, start, end));
                text.setLength(0);
                start = null;
                end = null;
            }
        }
        if (text.length() > 0) {
            chunks.add(new Chunk(text.toString(), null, null, start, end));
        }
        return chunks;
    }

    private static boolean endsSentence(String text) {
        String trimmed = text.strip();
        return trimmed.endsWith(".") || trimmed.endsWith("?") || trimmed.endsWith("!");
    }
}
