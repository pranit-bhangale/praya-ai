package com.pranit.praya.ai.service;

import com.pranit.praya.ai.model.RateLimitProperties;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight, thread-safe in-memory fixed-window rate limiter for single-instance chat endpoints.
 * Expired client buckets are periodically evicted by {@code SessionCleanupTask} to prevent heap growth.
 */
@Slf4j
@Component
public class ChatRateLimiter {

    private final RateLimitProperties properties;
    private final ConcurrentHashMap<String, WindowBucket> buckets = new ConcurrentHashMap<>();

    public ChatRateLimiter(final RateLimitProperties properties) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
    }

    public void checkAllowed(final HttpServletRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        checkAllowed(resolveClientKey(request));
    }

    public void checkAllowed(final String clientKey) {
        if (!properties.enabled()) return;
        Objects.requireNonNull(clientKey, "clientKey must not be null");
        final long now = System.currentTimeMillis();
        final long windowMillis = properties.window().toMillis();
        final WindowBucket bucket = buckets.compute(clientKey, (key, existing) -> {
            if (existing == null || now >= existing.resetAtMillis) {
                return new WindowBucket(now + windowMillis, new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });
        if (bucket.count.get() > properties.maxRequests()) {
            log.warn("Rate limit exceeded for client={}", clientKey);
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many requests. Please slow down and try again shortly."
            );
        }
    }

    private static String resolveClientKey(final HttpServletRequest request) {
        final String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            final int comma = forwardedFor.indexOf(',');
            return (comma > 0 ? forwardedFor.substring(0, comma) : forwardedFor).trim();
        }
        final String remoteAddr = request.getRemoteAddr();
        return (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr;
    }

    public int evictExpired() {
        final long now = System.currentTimeMillis();
        final int[] removed = {0};
        buckets.entrySet().removeIf(entry -> {
            if (now >= entry.getValue().resetAtMillis) {
                removed[0]++;
                return true;
            }
            return false;
        });
        return removed[0];
    }

    private record WindowBucket(long resetAtMillis, AtomicInteger count) {
    }
}
