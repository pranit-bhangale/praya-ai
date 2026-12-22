package com.pranit.praya.ai.controller;

import com.pranit.praya.ai.model.AiConstants;
import com.pranit.praya.ai.model.ChatPayload;
import com.pranit.praya.ai.model.ChatResponse;
import com.pranit.praya.ai.model.SessionCreated;
import com.pranit.praya.ai.service.ChatRateLimiter;
import com.pranit.praya.ai.service.ChatService;
import com.pranit.praya.sse.api.StreamLog;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Public chat REST API using in-memory sessions, rate limiting, and buffered SSE streaming (no Flux).
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Validated
public class ChatController {

    private final ChatService chatService;
    private final ChatRateLimiter rateLimiter;

    @PostMapping("/session")
    public ResponseEntity<SessionCreated> createSession(final HttpServletRequest request) {
        rateLimiter.checkAllowed(request);
        return ResponseEntity.ok(SessionCreated.builder()
                .conversationId(chatService.createConversation())
                .welcomeMessage(AiConstants.WELCOME_MESSAGE)
                .build());
    }

    @StreamLog("ai-chat-stream")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@Valid @RequestBody ChatPayload payload, HttpServletRequest request) {
        rateLimiter.checkAllowed(request);
        return chatService.askStream(payload.message(), payload.conversationId());
    }

    @PostMapping
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatPayload payload, HttpServletRequest request) {
        rateLimiter.checkAllowed(request);
        return ResponseEntity.ok(chatService.ask(payload.message(), payload.conversationId()));
    }
}
