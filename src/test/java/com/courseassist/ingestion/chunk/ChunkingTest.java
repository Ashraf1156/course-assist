package com.courseassist.ingestion.chunk;

import com.courseassist.ingestion.parse.ParsedSection;
import com.courseassist.ingestion.parse.TranscriptCue;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests for the text chunker (documents) and the transcript chunker (lectures). */
class ChunkingTest {

    private final TextChunker textChunker = new TextChunker();
    private final TranscriptChunker transcriptChunker = new TranscriptChunker();

    // ---------- document chunks ----------

    @Test
    void shortSectionStaysInOneChunkWithItsHeading() {
        List<Chunk> chunks = textChunker.chunk(
                List.of(new ParsedSection("Neural networks", null, "A network has layers. It learns weights.")),
                1000, 150);

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).text()).isEqualTo("A network has layers. It learns weights.");
        assertThat(chunks.get(0).heading()).isEqualTo("Neural networks");
    }

    @Test
    void chunksNeverCrossSectionsAndKeepPageNumbers() {
        List<Chunk> chunks = textChunker.chunk(List.of(
                new ParsedSection("Page one title", 1, "First page text."),
                new ParsedSection("Page two title", 2, "Second page text.")), 1000, 150);

        assertThat(chunks).hasSize(2);
        assertThat(chunks.get(1).pageNumber()).isEqualTo(2);
        assertThat(chunks.get(1).text()).isEqualTo("Second page text.");
    }

    @Test
    void longSectionIsSplitOnSentenceEndsWithinTheLimit() {
        String sentence = "This sentence has exactly one hundred characters so the packing is easy to check, "
                + "and it finishes here.";
        String text = String.join(" ", java.util.Collections.nCopies(6, sentence));

        List<String> pieces = TextChunker.splitText(text, 250, 0);

        assertThat(pieces).hasSizeGreaterThan(1);
        for (String piece : pieces) {
            assertThat(piece.length()).isLessThanOrEqualTo(250);
            assertThat(piece).endsWith("finishes here.");
        }
    }

    @Test
    void neighbouringChunksShareTheLastSentenceAsOverlap() {
        String first = "Alpha sentence number one has some words in it.";
        String second = "Beta sentence number two also has some words in it.";
        String third = "Gamma sentence number three is the last one in it.";
        String text = first + " " + second + " " + third;

        // max 110 fits two sentences; overlap 60 carries the last sentence into the next chunk
        List<String> pieces = TextChunker.splitText(text, 110, 60);

        assertThat(pieces).hasSize(2);
        assertThat(pieces.get(0)).isEqualTo(first + " " + second);
        assertThat(pieces.get(1)).startsWith(second);
    }

    @Test
    void oneHugeSentenceWithoutPunctuationIsCutAtWordsOnly() {
        String words = String.join(" ", java.util.Collections.nCopies(120, "lorem"));

        List<String> pieces = TextChunker.splitText(words, 100, 0);

        assertThat(pieces).allSatisfy(piece -> assertThat(piece.length()).isLessThanOrEqualTo(100));
        assertThat(String.join(" ", pieces)).isEqualTo(words);
    }

    // ---------- transcript chunks ----------

    @Test
    void timedCuesAreGroupedWithFirstStartAndLastEnd() {
        List<TranscriptCue> cues = List.of(
                new TranscriptCue(Duration.ofSeconds(0), Duration.ofSeconds(3), "Machine learning learns from data"),
                new TranscriptCue(Duration.ofSeconds(3), Duration.ofSeconds(6), "without explicit rules."),
                new TranscriptCue(Duration.ofSeconds(6), Duration.ofSeconds(9), "Deep learning uses layers."));

        List<Chunk> chunks = transcriptChunker.chunk(cues, 40);

        assertThat(chunks).hasSize(2);
        assertThat(chunks.get(0).text()).isEqualTo("Machine learning learns from data without explicit rules.");
        assertThat(chunks.get(0).start()).isEqualTo(Duration.ofSeconds(0));
        assertThat(chunks.get(0).end()).isEqualTo(Duration.ofSeconds(6));
        assertThat(chunks.get(1).start()).isEqualTo(Duration.ofSeconds(6));
        assertThat(chunks.get(1).end()).isEqualTo(Duration.ofSeconds(9));
    }

    @Test
    void untimedParagraphsProduceChunksWithoutTimes() {
        List<TranscriptCue> cues = List.of(new TranscriptCue(null, null, "A paragraph of text."));

        List<Chunk> chunks = transcriptChunker.chunk(cues, 900);

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).start()).isNull();
        assertThat(chunks.get(0).end()).isNull();
    }

    @Test
    void chunkIsClosedAtHardLimitWhenCaptionsHaveNoPunctuation() {
        // target 20, hard limit 30: no cue ends with a full stop, so the hard limit must close the chunk
        List<TranscriptCue> cues = List.of(
                new TranscriptCue(Duration.ofSeconds(1), Duration.ofSeconds(2), "word one two three four"),
                new TranscriptCue(Duration.ofSeconds(2), Duration.ofSeconds(3), "five six seven eight nine"),
                new TranscriptCue(Duration.ofSeconds(3), Duration.ofSeconds(4), "ten eleven"));

        List<Chunk> chunks = transcriptChunker.chunk(cues, 20);

        assertThat(chunks).hasSize(2);
        assertThat(chunks.get(0).text()).isEqualTo("word one two three four five six seven eight nine");
        assertThat(chunks.get(1).text()).isEqualTo("ten eleven");
    }
}
