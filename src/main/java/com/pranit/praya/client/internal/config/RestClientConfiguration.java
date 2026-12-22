package com.pranit.praya.client.internal.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configures the dedicated {@link RestClient} used by outbound GET API calls.
 */
@Configuration
@EnableConfigurationProperties(ClientProperties.class)
public class RestClientConfiguration {

    @Bean("apiRestClient")
    public RestClient apiRestClient(final RestClient.Builder builder, final ClientProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) properties.connectTimeout().toMillis());
        factory.setReadTimeout((int) properties.readTimeout().toMillis());
        RestClient.Builder configured = builder.clone()
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        if (!properties.baseUrl().isBlank()) configured.baseUrl(properties.baseUrl());
        properties.defaultHeaders().forEach(configured::defaultHeader);
        return configured.build();
    }
}
