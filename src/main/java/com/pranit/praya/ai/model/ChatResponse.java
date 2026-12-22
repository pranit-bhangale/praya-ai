package com.pranit.praya.ai.model;

import lombok.Builder;

/**
 * Non-streaming response payload for chat requests.
 *
 * @param conversationId Conversation session ID
 * @param reply          Generated assistant reply
 */
@Builder
public record ChatResponse(
        String conversationId,
        String reply
) {
}
