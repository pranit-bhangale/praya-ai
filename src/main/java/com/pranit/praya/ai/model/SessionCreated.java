package com.pranit.praya.ai.model;

import lombok.Builder;

/**
 * Response payload returned when a new in-memory chat session is created.
 *
 * @param conversationId Identifier to pass on subsequent chat turns
 * @param welcomeMessage Initial assistant greeting seeded into the session
 */
@Builder
public record SessionCreated(
        String conversationId,
        String welcomeMessage
) {
}
