package com.pranit.praya.ai.tool;

import com.pranit.praya.ai.model.ToolCallEvent;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Per-request Spring AI advisor observing intermediate tool invocations and completions
 * inside the tool-calling loop. Translates raw internal tool names into human-readable
 * display names exclusively when emitting {@link ToolCallEvent} payloads.
 */
@Slf4j
public class ToolCallObservingAdvisor implements CallAdvisor, StreamAdvisor {

    public static final int ORDER = ToolCallingAdvisor.DEFAULT_ORDER + 100;

    private final Consumer<ToolCallEvent> listener;
    private final Function<String, String> displayNameResolver;
    private final Set<String> started = ConcurrentHashMap.newKeySet();
    private final Set<String> completed = ConcurrentHashMap.newKeySet();

    public ToolCallObservingAdvisor(final Consumer<ToolCallEvent> listener) {
        this(listener, Function.identity());
    }

    public ToolCallObservingAdvisor(
            final Consumer<ToolCallEvent> listener, final Function<String, String> displayNameResolver
    ) {
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
        this.displayNameResolver = Objects.requireNonNull(displayNameResolver, "displayNameResolver must not be null");
    }

    @Override
    public @NonNull Flux<ChatClientResponse> adviseStream(@NonNull final ChatClientRequest request, @NonNull final StreamAdvisorChain chain) {
        emitCompletions(request);
        return chain.nextStream(request).doOnNext(this::emitStarts);
    }

    private void emitCompletions(final ChatClientRequest request) {
        request.prompt()
                .getInstructions()
                .stream()
                .filter(ToolResponseMessage.class::isInstance)
                .map(ToolResponseMessage.class::cast)
                .flatMap(message -> message.getResponses().stream())
                .filter(response -> {
                    final String id = resolveId(response.id(), response.name());
                    return (this.started.contains(id)
                            || this.started.contains(response.name())
                            || this.started.isEmpty())
                            && this.completed.add(id);
                })
                .forEach(response -> {
                    final String rawName = response.name();
                    final String id = resolveId(response.id(), rawName);
                    final String displayName = this.displayNameResolver.apply(rawName);
                    final String responseData = response.responseData();
                    final int payloadChars = responseData.length();
                    log.info("[AI-AGENT] [TOOL-COMPLETED] tool={}, displayName={}, payloadChars={}",
                            rawName, displayName, payloadChars);
                    this.listener.accept(ToolCallEvent.builder()
                            .id(id)
                            .name(displayName)
                            .phase(ToolCallEvent.Phase.COMPLETED)
                            .responseData(responseData)
                            .build());
                });
    }

    private void emitStarts(final ChatClientResponse response) {
        final ChatResponse chatResponse = response.chatResponse();
        if (chatResponse == null) return;
        chatResponse.getResults()
                .stream()
                .flatMap(generation -> generation.getOutput().getToolCalls().stream())
                .filter(toolCall -> StringUtils.hasText(toolCall.name()))
                .filter(toolCall -> this.started.add(resolveId(toolCall.id(), toolCall.name())))
                .forEach(toolCall -> {
                    final String rawName = toolCall.name();
                    final String id = resolveId(toolCall.id(), rawName);
                    final String displayName = this.displayNameResolver.apply(rawName);
                    log.info("[AI-AGENT] [TOOL-STARTED] tool={}, displayName={}", rawName, displayName);
                    this.listener.accept(ToolCallEvent.builder()
                            .id(id)
                            .name(displayName)
                            .phase(ToolCallEvent.Phase.STARTED)
                            .build());
                });
    }

    private static String resolveId(final String id, final String name) {
        return StringUtils.hasText(id) ? id : name;
    }

    @Override
    public @NonNull ChatClientResponse adviseCall(@NonNull final ChatClientRequest request, @NonNull final CallAdvisorChain chain) {
        emitCompletions(request);
        final ChatClientResponse response = chain.nextCall(request);
        emitStarts(response);
        return response;
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public @NonNull String getName() {
        return getClass().getSimpleName();
    }
}
