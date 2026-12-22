package com.pranit.praya.ai.model;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Strictly validated fixed-window rate-limiting settings under {@code praya.ai.rate-limit}.
 */
@Builder
@Validated
@ConfigurationProperties("praya.ai.rate-limit")
public record RateLimitProperties(
        @DefaultValue("true") boolean enabled,
        @Positive @DefaultValue("30") int maxRequests,
        @NotNull @DefaultValue("1m") Duration window
) {
}
