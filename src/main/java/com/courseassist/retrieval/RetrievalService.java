package com.courseassist.retrieval;

import com.courseassist.config.CourseAssistProperties;
import com.courseassist.ingestion.ChunkMetadata;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Finds the course chunks that answer a question.
 *
 * <p>Every search has a <b>mandatory</b> metadata filter {@code courseId == <selected course>}, so
 * content from other courses can never leak into an answer. On top of that, the filter can limit the
 * source type:
 * <ul>
 *   <li>location questions (FIND_LECTURE, LOCATE_TIMESTAMP): lecture transcripts are searched first;
 *       course documents are used only when no transcript matches;</li>
 *   <li>FIND_DOCUMENTS: course documents only;</li>
 *   <li>everything else: all sources, best score first.</li>
 * </ul>
 */
@Service
public class RetrievalService {

    private final VectorStore vectorStore;
    private final QueryIntentClassifier classifier;
    private final int topK;
    private final double similarityThreshold;

    public RetrievalService(VectorStore vectorStore, QueryIntentClassifier classifier,
                            CourseAssistProperties properties) {
        this.vectorStore = vectorStore;
        this.classifier = classifier;
        this.topK = properties.retrieval().topK();
        this.similarityThreshold = properties.retrieval().similarityThreshold();
    }

    /** Searches the course for the question, using the intent to choose the sources. */
    public List<RetrievedChunk> retrieve(UUID courseId, String question, QueryIntent intent) {
        return switch (intent) {
            case FIND_LECTURE, LOCATE_TIMESTAMP -> transcriptsFirst(courseId, question);
            case FIND_DOCUMENTS -> search(question, documentsOnly(courseId));
            case COMPARE_CONCEPTS -> compare(courseId, question);
            case CONCEPT_EXPLANATION, SUMMARIZE_TOPIC -> search(question, courseOnly(courseId));
        };
    }

    /** Transcripts are searched first; documents are used only if no transcript is relevant. */
    private List<RetrievedChunk> transcriptsFirst(UUID courseId, String question) {
        List<RetrievedChunk> transcripts = search(question, transcriptsOnly(courseId));
        if (!transcripts.isEmpty()) {
            return transcripts;
        }
        return search(question, courseOnly(courseId));
    }

    /** Comparison: search each side separately so both concepts are represented in the answer. */
    private List<RetrievedChunk> compare(UUID courseId, String question) {
        List<String> terms = classifier.comparedTerms(question).orElse(List.of(question));
        Map<String, RetrievedChunk> merged = new LinkedHashMap<>();
        for (String term : terms) {
            for (RetrievedChunk chunk : search(term, courseOnly(courseId))) {
                merged.putIfAbsent(chunk.text(), chunk);
            }
        }
        return new ArrayList<>(merged.values());
    }

    private List<RetrievedChunk> search(String query, Filter.Expression filter) {
        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(similarityThreshold)
                .filterExpression(filter)
                .build();
        return vectorStore.similaritySearch(request).stream()
                .map(RetrievedChunk::from)
                .sorted(Comparator.comparingDouble(RetrievedChunk::score).reversed())
                .toList();
    }

    private static Filter.Expression courseOnly(UUID courseId) {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        return b.eq(ChunkMetadata.COURSE_ID, courseId.toString()).build();
    }

    private static Filter.Expression transcriptsOnly(UUID courseId) {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        return b.and(
                b.eq(ChunkMetadata.COURSE_ID, courseId.toString()),
                b.eq(ChunkMetadata.SOURCE_TYPE, "LECTURE_TRANSCRIPT")).build();
    }

    private static Filter.Expression documentsOnly(UUID courseId) {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        return b.and(
                b.eq(ChunkMetadata.COURSE_ID, courseId.toString()),
                b.eq(ChunkMetadata.SOURCE_TYPE, "COURSE_DOCUMENT")).build();
    }
}
