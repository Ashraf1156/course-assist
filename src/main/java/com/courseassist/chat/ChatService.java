package com.courseassist.chat;

import com.courseassist.chat.ChatDtos.AnswerResponse;
import com.courseassist.course.CourseService;
import com.courseassist.retrieval.QueryIntent;
import com.courseassist.retrieval.QueryIntentClassifier;
import com.courseassist.retrieval.RetrievalService;
import com.courseassist.retrieval.RetrievedChunk;
import com.courseassist.retrieval.SourceReference;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Answers a question about one course.
 *
 * <pre>
 *   question -> intent -> course-scoped retrieval -> (no chunks? refuse, no model call)
 *            -> location intents: answer built from metadata
 *            -> explain / summarize / compare: Ollama chat model, limited to the excerpts
 *            -> answer + sources
 * </pre>
 *
 * <p>The model is never asked a question that the course materials cannot answer. When nothing
 * relevant is retrieved, the student gets a clear "not in the materials" message, and general
 * knowledge is never used as a replacement.
 */
@Service
public class ChatService {

    static final String NOT_IN_MATERIALS =
            "The uploaded course materials do not contain information about this question.";
    static final String NOT_IN_MATERIALS_NOTICE =
            "No chunk of this course matched the question with enough similarity.";

    private static final int MAX_SOURCES = 8;

    private final CourseService courseService;
    private final QueryIntentClassifier classifier;
    private final RetrievalService retrievalService;
    private final LocationAnswerFormatter locationFormatter;
    private final ChatClient chatClient;

    public ChatService(CourseService courseService, QueryIntentClassifier classifier,
                       RetrievalService retrievalService, LocationAnswerFormatter locationFormatter,
                       ChatClient.Builder chatClientBuilder) {
        this.courseService = courseService;
        this.classifier = classifier;
        this.retrievalService = retrievalService;
        this.locationFormatter = locationFormatter;
        this.chatClient = chatClientBuilder.build();
    }

    public AnswerResponse ask(UUID courseId, String question) {
        courseService.getCourse(courseId); // 404 for an unknown course

        QueryIntent intent = classifier.classify(question);
        List<RetrievedChunk> chunks = retrievalService.retrieve(courseId, question, intent);
        if (chunks.isEmpty()) {
            return new AnswerResponse(intent, NOT_IN_MATERIALS, List.of(), NOT_IN_MATERIALS_NOTICE);
        }

        // comparisons need excerpts from both sides, so they are not cut to the normal limit
        List<RetrievedChunk> used = intent == QueryIntent.COMPARE_CONCEPTS
                ? chunks
                : chunks.subList(0, Math.min(MAX_SOURCES, chunks.size()));

        String answer = switch (intent) {
            case FIND_LECTURE, LOCATE_TIMESTAMP, FIND_DOCUMENTS -> locationFormatter.format(intent, used);
            case CONCEPT_EXPLANATION -> generate(ChatPrompts.concept(question), used);
            case SUMMARIZE_TOPIC -> generate(ChatPrompts.summary(question), used);
            case COMPARE_CONCEPTS -> generate(ChatPrompts.comparison(question), used);
        };

        List<SourceReference> sources = used.stream().map(SourceReference::from).toList();
        return new AnswerResponse(intent, answer, sources, null);
    }

    /** Sends the numbered excerpts and the task to the Ollama chat model. */
    private String generate(String task, List<RetrievedChunk> chunks) {
        String userMessage = ChatPrompts.context(chunks) + "\n\n" + task;
        return chatClient.prompt()
                .system(ChatPrompts.SYSTEM)
                .user(userMessage)
                .call()
                .content();
    }
}
