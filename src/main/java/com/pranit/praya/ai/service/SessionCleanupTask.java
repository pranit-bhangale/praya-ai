package com.pranit.praya.ai.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.session.SessionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Objects;

/**
 * Periodically evicts expired in-memory chat sessions and rate-limiter buckets
 * to prevent unbounded heap growth on a single-instance deployment.
 */
@Slf4j
@Component
public class SessionCleanupTask {

    private final SessionService sessionService;
    private final ChatRateLimiter rateLimiter;

    public SessionCleanupTask(final SessionService sessionService, final ChatRateLimiter rateLimiter) {
        this.sessionService = Objects.requireNonNull(sessionService, "sessionService must not be null");
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter must not be null");
    }

    @Scheduled(fixedDelayString = "${praya.ai.session-cleanup-interval:5m}")
    public void evictExpiredSessions() {
        final int removedSessions = sessionService.deleteExpiredSessions(Instant.now());
        final int removedBuckets = rateLimiter.evictExpired();
        if (removedSessions > 0 || removedBuckets > 0) {
            log.debug("Evicted {} expired chat session(s) and {} rate-limit bucket(s)", removedSessions, removedBuckets);
        }
    }
}
