package com.pranit.praya.guardrail.exception;

import com.pranit.praya.guardrail.model.GuardrailViolation;
import com.pranit.praya.guardrail.model.ValidationPhase;
import lombok.Getter;

import java.util.List;

/**
 * Exception thrown when prompt or response validation violates guardrail criteria in strict mode.
 */
@Getter
public class GuardrailViolationException extends RuntimeException {

    private final ValidationPhase phase;
    private final List<GuardrailViolation> violations;

    public GuardrailViolationException(ValidationPhase phase, String message) {
        super(message);
        this.phase = phase;
        this.violations = List.of(GuardrailViolation.builder()
                .phase(phase)
                .ruleName("STRICT_GUARDRAIL")
                .matchedTarget("")
                .message(message)
                .build());
    }

    public GuardrailViolationException(ValidationPhase phase, List<GuardrailViolation> violations, String message) {
        super(message);
        this.phase = phase;
        this.violations = violations != null ? List.copyOf(violations) : List.of();
    }

    public String phaseName() {
        return this.phase != null ? this.phase.name() : "UNKNOWN";
    }
}
