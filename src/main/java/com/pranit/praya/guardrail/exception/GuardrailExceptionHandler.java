package com.pranit.praya.guardrail.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;

/**
 * Translates {@link GuardrailViolationException} into RFC 9457 {@link ProblemDetail} responses
 * without introducing a reverse dependency from {@code shared} to {@code guardrail}.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class GuardrailExceptionHandler {

    @ExceptionHandler(GuardrailViolationException.class)
    public ResponseEntity<ProblemDetail> handleGuardrailViolation(
            final GuardrailViolationException ex,
            final HttpServletRequest request
    ) {
        log.warn("Guardrail blocked {} on {}: {}", ex.getPhase(), request.getRequestURI(), ex.getMessage());
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Guardrail Violation");
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("code", "GUARDRAIL_VIOLATION");
        problem.setProperty("phase", ex.getPhase().name());
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
