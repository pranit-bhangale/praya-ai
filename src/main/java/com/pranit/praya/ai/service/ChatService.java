package com.pranit.praya.ai.service;

import com.pranit.praya.ai.model.ChatResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Service contract for managing in-memory chat sessions and conversing with Praya AI.
 */
public interface ChatService {

    String createConversation();

    ResponseEntity<SseEmitter> askStream(String message, String conversationId);

    ChatResponse ask(String message, String conversationId);
}
