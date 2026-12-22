package com.pranit.praya.ai.model;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

/**
 * Event payload emitted over SSE whenever an AI tool call starts or completes.
 */
@Builder
public record ToolCallEvent(
        String id,
        String name,
        Phase phase,
        @Nullable String responseData
) {
    public enum Phase {
        STARTED,
        COMPLETED
    }
}
