package com.pranit.praya.ai.model;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

/**
 * Request payload for chat endpoints.
 *
 * @param message        User message text (required)
 * @param conversationId Existing session conversation ID created via {@code POST /api/chat/session}
 */
@Builder
public record ChatPayload(
        @NotBlank(message = "Message must not be blank.") String message,
        @NotBlank(message = "conversationId must not be blank.") String conversationId
) {
}
