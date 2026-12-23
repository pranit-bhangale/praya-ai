package com.pranit.praya.client.internal.config;

import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

@Builder
@ConfigurationProperties(prefix = "spring.http.clients.api")
public record ClientProperties(String baseUrl, Map<String, String> defaultHeaders) {
    public ClientProperties {
        defaultHeaders = defaultHeaders == null ? Map.of() : Map.copyOf(defaultHeaders);
    }
}
