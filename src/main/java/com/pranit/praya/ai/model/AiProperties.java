package com.pranit.praya.ai.model;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Strictly validated AI session and compaction settings under {@code praya.ai}.
 */
@Builder
@Validated
@ConfigurationProperties("praya.ai")
public record AiProperties(
        @NotNull @DefaultValue("30m") Duration sessionTtl,
        @Positive @DefaultValue("20") int compactionTriggerTurns,
        @Positive @DefaultValue("10") int compactionLastTurns
) {
    public AiProperties {
        if (compactionLastTurns >= compactionTriggerTurns) {
            throw new IllegalArgumentException(
                    "compaction-last-turns must be less than compaction-trigger-turns");
        }
    }
}
