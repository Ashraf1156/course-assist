package com.courseassist.chat;

import com.courseassist.chat.ChatDtos.AnswerResponse;
import com.courseassist.course.CourseService;
import com.courseassist.document.SourceType;
import com.courseassist.ingestion.ChunkMetadata;
import com.courseassist.retrieval.QueryIntent;
import com.courseassist.retrieval.QueryIntentClassifier;
import com.courseassist.retrieval.RetrievalService;
import com.courseassist.retrieval.RetrievedChunk;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests the answer flow with the retrieval and the model replaced by mocks.
 */
class ChatServiceTest {

    private final UUID courseId = UUID.randomUUID();

    @Test
    void whenNothingIsRetrievedTheModelIsNotCalledAndTheStudentIsTold() {
        RetrievalService retrieval = mock(RetrievalService.class);
        when(retrieval.retrieve(any(), anyString(), any())).thenReturn(List.of());
        ChatClient chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        ChatService service = service(retrieval, chatClient);

        AnswerResponse response = service.ask(courseId, "What is quantum supremacy?");

        assertThat(response.answer()).isEqualTo(ChatService.NOT_IN_MATERIALS);
        assertThat(response.notice()).isNotBlank();
        assertThat(response.sources()).isEmpty();
        verify(chatClient, never()).prompt();
    }

    @Test
    void lectureQuestionIsAnsweredFromMetadataWithoutTheModel() {
        RetrievalService retrieval = mock(RetrievalService.class);
        when(retrieval.retrieve(any(), anyString(), any())).thenReturn(List.of(transcriptChunk()));
        ChatClient chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        ChatService service = service(retrieval, chatClient);

        AnswerResponse response = service.ask(courseId, "In which lecture is attention explained?");

        assertThat(response.intent()).isEqualTo(QueryIntent.FIND_LECTURE);
        assertThat(response.answer())
                .isEqualTo("The topic is discussed in:\n- Lecture 2.1 'What Is Attention' at 02:15\n"
                        + "Open a source below to read the matching excerpt.");
        assertThat(response.sources()).hasSize(1);
        assertThat(response.sources().get(0).sourceType()).isEqualTo(SourceType.LECTURE_TRANSCRIPT);
        assertThat(response.sources().get(0).timestamp()).isEqualTo("02:15");
        verify(chatClient, never()).prompt();
    }

    @Test
    void conceptQuestionUsesTheModelWithNumberedExcerpts() {
        RetrievedChunk document = new RetrievedChunk("A token is a piece of text.", 0.8, Map.of(
                ChunkMetadata.DOCUMENT_NAME, "course.pdf",
                ChunkMetadata.SOURCE_TYPE, "COURSE_DOCUMENT",
                ChunkMetadata.PAGE_NUMBER, 3));
        RetrievalService retrieval = mock(RetrievalService.class);
        when(retrieval.retrieve(any(), anyString(), any())).thenReturn(List.of(document));
        ChatClient chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenReturn("A token is a small unit of text [S1].");
        ChatService service = service(retrieval, chatClient);

        AnswerResponse response = service.ask(courseId, "What is a token?");

        assertThat(response.answer()).isEqualTo("A token is a small unit of text [S1].");
        assertThat(response.sources().get(0).sourceType()).isEqualTo(SourceType.COURSE_DOCUMENT);
        assertThat(response.sources().get(0).pageNumber()).isEqualTo(3);
        assertThat(response.notice()).isNull();
    }

    @Test
    void excerptLabelsNameTheLectureAndTimeOfTranscripts() {
        String label = ChatPrompts.label(transcriptChunk());

        assertThat(label).isEqualTo(
                "Lecture transcript, lecture 2.1 'What is attention', at 02:15 (file step-01-attention.vtt)");
    }

    private ChatService service(RetrievalService retrieval, ChatClient chatClient) {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(chatClient);
        return new ChatService(mock(CourseService.class), new QueryIntentClassifier(), retrieval,
                new LocationAnswerFormatter(), builder);
    }

    private static RetrievedChunk transcriptChunk() {
        return new RetrievedChunk("Attention lets the model weigh every word against the others.", 0.9, Map.of(
                ChunkMetadata.DOCUMENT_NAME, "step-01-attention.vtt",
                ChunkMetadata.SOURCE_TYPE, "LECTURE_TRANSCRIPT",
                ChunkMetadata.LECTURE_NUMBER, "2.1",
                ChunkMetadata.LECTURE_TITLE, "What is attention",
                ChunkMetadata.TIMESTAMP, "02:15",
                ChunkMetadata.START_SECONDS, 135.0));
    }
}
