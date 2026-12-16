package com.courseassist.chat;

import com.courseassist.document.SourceType;
import com.courseassist.ingestion.ChunkMetadata;
import com.courseassist.retrieval.QueryIntent;
import com.courseassist.retrieval.RetrievedChunk;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LocationAnswerFormatterTest {

    private final LocationAnswerFormatter formatter = new LocationAnswerFormatter();

    @Test
    void lecturesAreListedInCourseOrderNotRelevanceOrder() {
        List<RetrievedChunk> chunks = List.of(
                transcript("5.4", "Models", "00:02", 0.9),
                transcript("5.1", "What is foundry", "00:00", 0.8),
                transcript("5.10", "Later topic", "00:05", 0.7),
                transcript("5.2", "Organised", "01:08", 0.6));

        String answer = formatter.format(QueryIntent.FIND_LECTURE, chunks);

        assertThat(answer).isEqualTo("""
                The topic is discussed in:
                - Lecture 5.1 'What Is Foundry'
                - Lecture 5.2 'Organised'
                - Lecture 5.4 'Models'
                - Lecture 5.10 'Later Topic'
                Open a source below to read the matching excerpt.""");
    }

    @Test
    void timestampsAreListedInTimeOrderInsideALecture() {
        List<RetrievedChunk> chunks = List.of(
                transcript("5.4", "Models", "02:45", 0.9),
                transcript("5.4", "Models", "00:02", 0.8));

        String answer = formatter.format(QueryIntent.LOCATE_TIMESTAMP, chunks);

        assertThat(answer).contains("- Lecture 5.4 'Models' at 00:02\n- Lecture 5.4 'Models' at 02:45");
    }

    private static RetrievedChunk transcript(String number, String title, String timestamp, double score) {
        return new RetrievedChunk("text", score, Map.of(
                ChunkMetadata.DOCUMENT_NAME, "file.vtt",
                ChunkMetadata.SOURCE_TYPE, SourceType.LECTURE_TRANSCRIPT.name(),
                ChunkMetadata.LECTURE_NUMBER, number,
                ChunkMetadata.LECTURE_TITLE, title,
                ChunkMetadata.TIMESTAMP, timestamp));
    }
}
