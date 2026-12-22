package com.pranit.praya.sse.internal.stream;

import com.pranit.praya.sse.api.SseStreamer;
import com.pranit.praya.sse.api.StreamLog;
import com.pranit.praya.sse.internal.config.SseProperties;
import com.pranit.praya.sse.internal.engine.SseEngine;
import com.pranit.praya.sse.internal.source.Sources;
import com.pranit.praya.sse.logging.StreamLogger;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.SmartLifecycle;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

import java.io.IOException;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Default {@link SseStreamer} implementation backed by {@link SseEngine}.
 */
@Component
@EnableConfigurationProperties(SseProperties.class)
public class SseStreamerService implements SseStreamer, SmartLifecycle {

    private final SseEngine engine;
    private final long timeoutMillis;
    private volatile boolean running;

    public SseStreamerService(SseProperties p) {
        this.engine = new SseEngine(p.maxConnection(), p.queueCapacity(), p.heartbeatInterval());
        this.timeoutMillis = p.maxDuration().toMillis();
    }

    @Override
    public <T> ResponseEntity<SseEmitter> streamOf(
            Callable<? extends Stream<T>> opener,
            Function<? super T, SseEventBuilder> mapper,
            Runnable onCancel
    ) {
        Objects.requireNonNull(opener, "opener must not be null");
        Objects.requireNonNull(mapper, "mapper must not be null");
        Objects.requireNonNull(onCancel, "onCancel must not be null");

        var request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        var streamId = UUID.randomUUID().toString();
        var logger = logger(streamId, request);
        var listener = new SseEngine.Listener() {
            @Override
            public void opened() {
                logger.opened();
            }

            @Override
            public void produced(long seq) {
                logger.produced(seq);
            }

            @Override
            public void consumed(long seq) {
                logger.consumed(seq);
            }

            @Override
            public void closed(SseEngine.Outcome outcome, long produced, long consumed) {
                logger.closed(outcome, produced, consumed);
            }
        };

        var emitter = new SseEmitter(timeoutMillis);
        var session = engine.newSession(
                () -> Sources.of(Objects.requireNonNull(opener.call(), "Stream must not be null")),
                mapper,
                onCancel,
                new EmitterOutput(emitter),
                listener
        );
        if (session == null) {
            LoggerFactory.getLogger("sse.stream").warn("rejected {} {}: activeStreams={}",
                    request.getMethod(), request.getRequestURI(), engine.activeStreams());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Too many streams");
        }
        boolean started = false;
        try {
            emitter.onCompletion(session::stop);
            emitter.onError(_ -> session.stop());
            emitter.onTimeout(() -> {
                session.stop();
                safeComplete(emitter);
            });
            session.start();
            started = true;
        } finally {
            if (!started) {
                session.abort();
            }
        }
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .cacheControl(CacheControl.noCache())
                .header("X-Stream-Id", streamId)
                .header("X-Sse-Queue-Capacity", String.valueOf(session.queueCapacity()))
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }

    private static StreamLogger logger(String streamId, HttpServletRequest request) {
        StreamLog config = request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE)
                instanceof HandlerMethod handler ? handler.getMethodAnnotation(StreamLog.class) : null;
        String name = config != null ? config.value() : request.getMethod() + " " + request.getRequestURI();
        return new StreamLogger(streamId, name, config != null && config.items());
    }

    private static void safeComplete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (IllegalStateException ignored) {
            // Already completed by the servlet container.
        }
    }

    @Override
    public void start() {
        engine.open();
        running = true;
    }

    @Override
    public void stop() {
        engine.shutdown();
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private record EmitterOutput(SseEmitter emitter) implements SseEngine.Output<SseEventBuilder> {
        public void data(SseEventBuilder event) throws IOException {
            emitter.send(event);
        }

        public void heartbeat() throws IOException {
            emitter.send(SseEmitter.event().comment("hb"));
        }

        public void done() throws IOException {
            emitter.send(SseEmitter.event().name("done").data(""));
        }

        public void failed() throws IOException {
            emitter.send(SseEmitter.event().name("stream-error").data("stream failed"));
        }

        public void close() {
            safeComplete(emitter);
        }
    }
}
