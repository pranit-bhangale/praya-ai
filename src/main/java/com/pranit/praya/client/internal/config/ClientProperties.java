package com.pranit.praya.client.internal.config;

import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.Map;

@Builder
@ConfigurationProperties("praya.client")
public record ClientProperties(
        @DefaultValue("") String baseUrl,
        @DefaultValue("10s") Duration connectTimeout,
        @DefaultValue("30s") Duration readTimeout,
        Map<String, String> defaultHeaders
) {
    public ClientProperties {
        if (baseUrl == null) baseUrl = "";
        if (connectTimeout == null || !connectTimeout.isPositive()) {
            throw new IllegalArgumentException("praya.client.connect-timeout must be positive");
        }
        if (readTimeout == null || !readTimeout.isPositive()) {
            throw new IllegalArgumentException("praya.client.read-timeout must be positive");
        }
        defaultHeaders = defaultHeaders == null ? Map.of() : Map.copyOf(defaultHeaders);
    }
}
