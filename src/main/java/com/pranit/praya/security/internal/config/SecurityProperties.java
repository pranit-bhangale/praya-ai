package com.pranit.praya.security.internal.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Strictly validated security properties loaded from {@code application.yaml} under {@code praya.security}.
 */
@Builder
@Validated
@ConfigurationProperties("praya.security")
public record SecurityProperties(
        @Valid @NotNull UserProperties user,
        @Valid @NotNull CorsProperties cors
) {

    @Builder
    public record UserProperties(
            @NotBlank String username,
            @NotBlank String password,
            @NotEmpty @DefaultValue("ADMIN") List<@NotBlank String> roles
    ) {
    }

    @Builder
    public record CorsProperties(
            @NotEmpty List<@NotBlank String> allowedOrigins,
            @NotEmpty @DefaultValue({"GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"}) List<@NotBlank String> allowedMethods,
            @NotEmpty @DefaultValue("*") List<@NotBlank String> allowedHeaders,
            @DefaultValue("true") boolean allowCredentials,
            @PositiveOrZero @DefaultValue("3600") long maxAge
    ) {
    }
}
