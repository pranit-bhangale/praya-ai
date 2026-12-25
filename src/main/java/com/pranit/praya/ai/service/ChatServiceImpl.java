package com.pranit.praya.ai.service;

import com.pranit.praya.ai.model.AiConstants;
import com.pranit.praya.ai.model.ChatResponse;
import com.pranit.praya.ai.tool.ToolCallObservingAdvisor;
import com.pranit.praya.ai.tool.ToolRegistry;
import com.pranit.praya.guardrail.exception.GuardrailViolationException;
import com.pranit.praya.shared.exception.ResourceNotFoundException;
import com.pranit.praya.shared.json.JsonSupport;
import com.pranit.praya.sse.api.SseStreamer;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Default {@link ChatService} implementation backed by Spring AI's in-memory {@link SessionService},
 * per-request {@link ToolCallObservingAdvisor}, and the buffered virtual-thread {@link SseStreamer}
 * (no reactive {@code Flux} or {@code Sinks} exposed).
 */
@Service
public class ChatServiceImpl implements ChatService {

    public static final String CONVERSATION_ID_HEADER = "X-Conversation-Id";
    public static final String EVENT_TOOL = "tool";
    public static final String EVENT_CHUNK = "chunk";
    public static final String EVENT_GUARDRAIL = "guardrail";
    private static final String TOOL_SEARCH_SESSION_ID_KEY = "chat_memory_conversation_id";

    private final ChatClient chatClient;
    private final SessionService sessionService;
    private final SseStreamer sseStreamer;
    private final ToolRegistry toolRegistry;

    public ChatServiceImpl(
            @Qualifier("chatClient") final ChatClient chatClient,
            final SessionService sessionService,
            final SseStreamer sseStreamer,
            final ToolRegistry toolRegistry
    ) {
        this.chatClient = Objects.requireNonNull(chatClient, "chatClient must not be null");
        this.sessionService = Objects.requireNonNull(sessionService, "sessionService must not be null");
        this.sseStreamer = Objects.requireNonNull(sseStreamer, "sseStreamer must not be null");
        this.toolRegistry = Objects.requireNonNull(toolRegistry, "toolRegistry must not be null");
    }

    @Override
    public String createConversation() {
        final String conversationId = UUID.randomUUID().toString();
        sessionService.create(CreateSessionRequest.builder().id(conversationId).build());
        sessionService.appendMessage(conversationId, new AssistantMessage(AiConstants.WELCOME_MESSAGE));
        return conversationId;
    }

    @Override
    public ResponseEntity<SseEmitter> askStream(final String message, final String conversationId) {
        Objects.requireNonNull(message, "message must not be null");
        final String validSessionId = requireExistingSession(conversationId);
        final ConcurrentLinkedQueue<SseEventBuilder> toolEvents = new ConcurrentLinkedQueue<>();
        final ToolCallObservingAdvisor observer = new ToolCallObservingAdvisor(event ->
                toolEvents.add(SseEmitter.event()
                        .name(EVENT_TOOL)
                        .data(JsonSupport.write(event))),
                toolRegistry::resolveDisplayName
        );
        final AtomicReference<Stream<String>> activeStream = new AtomicReference<>();
        final ResponseEntity<SseEmitter> response = sseStreamer.streamOf(() -> {
                    final Stream<String> tokenStream = chatClient.prompt()
                            .user(message)
                            .advisors(spec -> spec
                                    .param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, validSessionId)
                                    .param(TOOL_SEARCH_SESSION_ID_KEY, validSessionId)
                                    .advisors(observer))
                            .stream()
                            .content()
                            .filter(chunk -> !chunk.isEmpty())
                            .toStream();
                    activeStream.set(tokenStream);
                    return mergeToolAndChunkEvents(tokenStream, toolEvents);
                },
                Function.identity(),
                () -> {
                    final Stream<String> stream = activeStream.getAndSet(null);
                    if (stream != null) stream.close();
                }
        );
        return ResponseEntity.status(response.getStatusCode())
                .headers(response.getHeaders())
                .header(CONVERSATION_ID_HEADER, validSessionId)
                .body(response.getBody());
    }

    @Override
    public ChatResponse ask(final String message, final String conversationId) {
        Objects.requireNonNull(message, "message must not be null");
        final String validSessionId = requireExistingSession(conversationId);
        final String reply = chatClient.prompt()
                .user(message)
                .advisors(spec -> spec
                        .param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, validSessionId)
                        .param(TOOL_SEARCH_SESSION_ID_KEY, validSessionId))
                .call()
                .content();
        return ChatResponse.builder()
                .conversationId(validSessionId)
                .reply(reply != null ? reply : "")
                .build();
    }

    private String requireExistingSession(final String conversationId) {
        Objects.requireNonNull(conversationId, "conversationId must not be null");
        final String trimmed = conversationId.trim();
        if (trimmed.isEmpty() || sessionService.findById(trimmed) == null) {
            throw new ResourceNotFoundException("Chat session not found or expired: " + trimmed);
        }
        return trimmed;
    }

    private static Stream<SseEventBuilder> mergeToolAndChunkEvents(
            final Stream<String> tokenStream, final ConcurrentLinkedQueue<SseEventBuilder> toolEvents
    ) {
        final Iterator<String> tokens = tokenStream.iterator();
        final Iterator<SseEventBuilder> merged = new Iterator<>() {
            private SseEventBuilder next;
            private boolean terminated;

            @Override
            public boolean hasNext() {
                if (next != null) return true;
                final SseEventBuilder toolEvent = toolEvents.poll();
                if (toolEvent != null) {
                    next = toolEvent;
                    return true;
                }
                if (terminated) return false;
                try {
                    if (tokens.hasNext()) {
                        final String token = tokens.next();
                        final SseEventBuilder lateToolEvent = toolEvents.poll();
                        if (lateToolEvent != null) {
                            toolEvents.add(SseEmitter.event().name(EVENT_CHUNK).data(token));
                            next = lateToolEvent;
                        } else {
                            next = SseEmitter.event().name(EVENT_CHUNK).data(token);
                        }
                        return true;
                    }
                } catch (final GuardrailViolationException ex) {
                    terminated = true;
                    next = SseEmitter.event()
                            .name(EVENT_GUARDRAIL)
                            .data(JsonSupport.write(Map.of(
                                    "code", "GUARDRAIL_VIOLATION",
                                    "phase", ex.phaseName(),
                                    "detail", ex.getMessage() != null ? ex.getMessage() : "Blocked by safety guardrail."
                            )));
                    return true;
                }
                final SseEventBuilder trailingToolEvent = toolEvents.poll();
                if (trailingToolEvent != null) {
                    next = trailingToolEvent;
                    return true;
                }
                return false;
            }

            @Override
            public SseEventBuilder next() {
                if (!hasNext()) throw new NoSuchElementException();
                final SseEventBuilder current = next;
                next = null;
                return current;
            }
        };
        return StreamSupport.stream(
                Spliterators.spliteratorUnknownSize(merged, Spliterator.ORDERED | Spliterator.NONNULL),
                false
        ).onClose(tokenStream::close);
    }
}
