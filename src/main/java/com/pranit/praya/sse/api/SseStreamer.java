package com.pranit.praya.sse.api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

import java.util.concurrent.Callable;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Public API for streaming Server-Sent Events (SSE) from Spring MVC controller handlers.
 */
@FunctionalInterface
public interface SseStreamer {

    /**
     * Streams non-null elements from a Java {@link Stream} opened on the producer virtual thread.
     * The {@link Stream} is closed automatically when the SSE session ends.
     *
     * @param opener   opens the stream; invoked and closed on the producer thread
     * @param mapper   converts each non-null item into an SSE event; must not return {@code null}
     * @param onCancel invoked when the stream stops before completion (must be idempotent)
     * @param <T>      source item type
     * @return SSE HTTP response with {@code text/event-stream} content type
     */
    <T> ResponseEntity<SseEmitter> streamOf(
            Callable<? extends Stream<T>> opener, Function<? super T, SseEventBuilder> mapper, Runnable onCancel
    );
}
