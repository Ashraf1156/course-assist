package com.courseassist.chat;

import com.courseassist.ingestion.LectureNaming;
import com.courseassist.retrieval.QueryIntent;
import com.courseassist.retrieval.RetrievedChunk;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Writes the answer for "where / which lecture / at what timestamp / which document" questions
 * <b>directly from the retrieved metadata</b>, without calling the language model.
 *
 * <p>This guarantees that lecture numbers, titles and timestamps shown to the student are exactly the
 * ones stored with the chunks, and never invented by the model. Only lines for which the data exists
 * are written: a plain TXT transcript has no timestamp, so no timestamp line is produced for it.
 */
@Component
public class LocationAnswerFormatter {

    public String format(QueryIntent intent, List<RetrievedChunk> chunks) {
        if (intent == QueryIntent.FIND_DOCUMENTS) {
            return documentsAnswer(chunks);
        }
        List<RetrievedChunk> transcripts = chunks.stream().filter(RetrievedChunk::isTranscript).toList();
        if (!transcripts.isEmpty()) {
            // Timestamps are the answer only when the student asked for a time; a lecture question just needs the lecture.
            return transcriptsAnswer(transcripts, intent == QueryIntent.LOCATE_TIMESTAMP);
        }
        // no transcript matched: say so, and point to the documents that do mention the topic
        return "No lecture transcript matched this topic. It is mentioned in these course documents:\n"
                + documentsAnswer(chunks);
    }

    private static String transcriptsAnswer(List<RetrievedChunk> transcripts, boolean withTimestamps) {
        Set<String> lines = new LinkedHashSet<>();
        for (RetrievedChunk chunk : transcripts) {
            StringBuilder line = new StringBuilder("- ");
            if (chunk.lectureNumber() != null) {
                line.append("Lecture ").append(chunk.lectureNumber());
            } else {
                line.append("Transcript");
            }
            String title = LectureNaming.displayTitle(chunk.lectureTitle());
            if (title != null) {
                line.append(" '").append(title).append("'");
            }
            if (withTimestamps && chunk.timestamp() != null) {
                line.append(" at ").append(chunk.timestamp());
            }
            lines.add(line.toString());
        }
        return "The topic is discussed in:\n" + String.join("\n", lines)
                + "\nOpen a source below to read the matching excerpt.";
    }

    private static String documentsAnswer(List<RetrievedChunk> chunks) {
        Set<String> lines = new LinkedHashSet<>();
        for (RetrievedChunk chunk : chunks) {
            if (chunk.isTranscript()) {
                continue;
            }
            StringBuilder line = new StringBuilder("- ").append(chunk.documentName());
            if (chunk.heading() != null) {
                line.append(", section '").append(chunk.heading()).append("'");
            }
            if (chunk.pageNumber() != null) {
                line.append(", page ").append(chunk.pageNumber());
            }
            lines.add(line.toString());
        }
        if (lines.isEmpty()) {
            return "No course document matched this question.";
        }
        return "Relevant course documents:\n" + String.join("\n", lines);
    }
}
