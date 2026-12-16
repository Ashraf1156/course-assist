package com.courseassist.chat;

import com.courseassist.chat.ChatDtos.AnswerResponse;
import com.courseassist.chat.ChatDtos.AskRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** The student-facing question endpoint. Every question is asked inside one course. */
@RestController
@RequestMapping("/api/courses/{courseId}")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/ask")
    public AnswerResponse ask(@PathVariable UUID courseId, @Valid @RequestBody AskRequest request) {
        return chatService.ask(courseId, request.question().strip());
    }
}
