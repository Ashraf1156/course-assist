package com.courseassist.chat;

import com.courseassist.retrieval.QueryIntent;
import com.courseassist.retrieval.SourceReference;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Request and response records of the question-answer API. */
public final class ChatDtos {

    private ChatDtos() {
    }

    /** Body of {@code POST /api/courses/{courseId}/ask}. */
    public record AskRequest(@NotBlank @Size(max = 1000) String question) {
    }

    /**
     * The answer and the sources it is based on.
     *
     * @param intent  the detected query type (one of the six student features)
     * @param answer  the answer text; for location questions it is built from the sources only
     * @param sources every chunk the answer relies on, with lecture/timestamp or document references
     * @param notice  a message for the student when the materials did not contain the answer, otherwise {@code null}
     */
    public record AnswerResponse(QueryIntent intent, String answer, List<SourceReference> sources, String notice) {
    }
}
