package com.pranit.praya.guardrail.validator;

import com.pranit.praya.guardrail.model.GuardrailResult;
import com.pranit.praya.guardrail.model.GuardrailViolation;
import com.pranit.praya.guardrail.model.ValidationPhase;
import com.pranit.praya.guardrail.properties.GuardrailProperties;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Concrete validator strategy for case-insensitive, word-boundary-aware blocked keyword detection.
 * Prevents false positives such as {@code "env"} matching {@code "environment"}.
 */
@Component
public class KeywordGuardrailValidator implements GuardrailValidator {

    private final GuardrailProperties properties;
    private final List<BlockedKeyword> blockedKeywords;

    public KeywordGuardrailValidator(GuardrailProperties properties) {
        this.properties = properties;
        this.blockedKeywords = properties.blockedWords() != null
                ? properties.blockedWords()
                .stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .map(word -> new BlockedKeyword(
                        word,
                        Pattern.compile("(?<!\\w)" + Pattern.quote(word) + "(?!\\w)", Pattern.CASE_INSENSITIVE)
                ))
                .toList()
                : List.of();
    }

    @Override
    public boolean supports(ValidationPhase phase) {
        return !this.blockedKeywords.isEmpty();
    }

    @Override
    public GuardrailResult validate(String text, ValidationPhase phase) {
        if (!StringUtils.hasText(text) || this.blockedKeywords.isEmpty()) {
            return GuardrailResult.success(text);
        }
        final List<GuardrailViolation> violations = new ArrayList<>();
        final String fallbackMessage = phase == ValidationPhase.INPUT
                ? this.properties.inputViolationMessage()
                : this.properties.outputViolationMessage();

        for (BlockedKeyword keyword : this.blockedKeywords) {
            if (keyword.pattern().matcher(text).find()) {
                violations.add(GuardrailViolation.builder()
                        .phase(phase)
                        .ruleName("KEYWORD_BLOCKED")
                        .matchedTarget(keyword.word())
                        .message(fallbackMessage)
                        .build());
                if (this.properties.strictMode()) {
                    return GuardrailResult.failure(violations, fallbackMessage);
                }
            }
        }

        if (!violations.isEmpty()) {
            return GuardrailResult.failure(violations, fallbackMessage);
        }
        return GuardrailResult.success(text);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    private record BlockedKeyword(String word, Pattern pattern) {
    }
}
