package com.pranit.praya.guardrail.model;

import lombok.Builder;

import java.util.Collections;
import java.util.List;

/**
 * Result representation of a guardrail validation cycle.
 *
 * @param valid         True if all checks passed, false otherwise
 * @param violations    List of violations detected (empty on success)
 * @param sanitizedText Sanitized or fallback content
 */
@Builder
public record GuardrailResult(
        boolean valid,
        List<GuardrailViolation> violations,
        String sanitizedText
) {

    public static GuardrailResult success(String text) {
        return GuardrailResult.builder()
                .valid(true)
                .violations(Collections.emptyList())
                .sanitizedText(text)
                .build();
    }

    public static GuardrailResult failure(List<GuardrailViolation> violations, String fallbackText) {
        return GuardrailResult.builder()
                .valid(false)
                .violations(List.copyOf(violations))
                .sanitizedText(fallbackText)
                .build();
    }

    public String getFirstViolationMessage() {
        return violations.isEmpty() ? "" : violations.getFirst().message();
    }
}
