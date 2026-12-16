package com.courseassist.ingestion.chunk;

import com.courseassist.ingestion.parse.ParsedSection;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Splits course documents into chunks of about {@code maxChars} characters.
 *
 * <p>Rules:
 * <ol>
 *   <li>Chunks never cross a section boundary, so every chunk knows its heading or page.</li>
 *   <li>Text is split on sentence ends and line breaks, so sentences are not cut in the middle.</li>
 *   <li>Neighbouring chunks share up to {@code overlapChars} characters of sentences, so an idea that
 *       sits on a boundary can still be found.</li>
 *   <li>Only a single sentence longer than {@code maxChars} is cut, and then only at a space.</li>
 * </ol>
 */
@Component
public class TextChunker {

    /** Split after . ! ? followed by whitespace, or at line breaks. */
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+|\\n+");

    /**
     * @param sections     the parsed sections in reading order
     * @param maxChars     maximum characters per chunk
     * @param overlapChars characters of previous sentences repeated at the start of the next chunk
     */
    public List<Chunk> chunk(List<ParsedSection> sections, int maxChars, int overlapChars) {
        if (maxChars <= 0) {
            throw new IllegalArgumentException("maxChars must be positive");
        }
        List<Chunk> chunks = new ArrayList<>();
        for (ParsedSection section : sections) {
            for (String text : splitText(section.text(), maxChars, overlapChars)) {
                chunks.add(new Chunk(text, section.heading(), section.pageNumber(), null, null));
            }
        }
        return chunks;
    }

    /** Packs sentences into chunks of at most {@code maxChars}, carrying an overlap between them. */
    static List<String> splitText(String text, int maxChars, int overlapChars) {
        List<String> units = new ArrayList<>();
        for (String unit : SENTENCE_END.split(text)) {
            String trimmed = unit.strip();
            if (!trimmed.isEmpty()) {
                units.add(trimmed);
            }
        }

        List<String> chunks = new ArrayList<>();
        List<String> current = new ArrayList<>();
        int currentLength = 0;

        for (String unit : units) {
            if (unit.length() > maxChars) {
                // a single very long sentence: flush what we have, then cut the sentence at spaces
                if (!current.isEmpty()) {
                    chunks.add(String.join(" ", current));
                    current.clear();
                    currentLength = 0;
                }
                chunks.addAll(hardSplit(unit, maxChars));
                continue;
            }
            int added = currentLength == 0 ? unit.length() : currentLength + 1 + unit.length();
            if (added > maxChars) {
                chunks.add(String.join(" ", current));
                List<String> overlap = overlapTail(current, overlapChars, unit.length(), maxChars);
                current = new ArrayList<>(overlap);
                currentLength = joinedLength(current);
                added = currentLength == 0 ? unit.length() : currentLength + 1 + unit.length();
            }
            current.add(unit);
            currentLength = added;
        }
        if (!current.isEmpty()) {
            chunks.add(String.join(" ", current));
        }
        return chunks;
    }

    /** Takes the last sentences of a finished chunk, as long as they fit the overlap and leave room for the next sentence. */
    private static List<String> overlapTail(List<String> finished, int overlapChars, int nextLength, int maxChars) {
        List<String> tail = new ArrayList<>();
        int length = 0;
        for (int i = finished.size() - 1; i >= 0; i--) {
            String sentence = finished.get(i);
            int candidate = length == 0 ? sentence.length() : length + 1 + sentence.length();
            if (candidate > overlapChars) {
                break;
            }
            tail.add(0, sentence);
            length = candidate;
        }
        // the overlap must never push the next sentence over the limit
        if (length > 0 && length + 1 + nextLength > maxChars) {
            return List.of();
        }
        return tail;
    }

    private static int joinedLength(List<String> sentences) {
        int length = 0;
        for (String sentence : sentences) {
            length = length == 0 ? sentence.length() : length + 1 + sentence.length();
        }
        return length;
    }

    /** Cuts an over-long sentence into pieces of at most {@code maxChars}, at word boundaries. */
    static List<String> hardSplit(String sentence, int maxChars) {
        List<String> pieces = new ArrayList<>();
        StringBuilder piece = new StringBuilder();
        for (String word : sentence.split("\\s+")) {
            if (piece.length() > 0 && piece.length() + 1 + word.length() > maxChars) {
                pieces.add(piece.toString());
                piece.setLength(0);
            }
            if (piece.length() > 0) {
                piece.append(' ');
            }
            piece.append(word);
        }
        if (piece.length() > 0) {
            pieces.add(piece.toString());
        }
        return pieces;
    }
}
