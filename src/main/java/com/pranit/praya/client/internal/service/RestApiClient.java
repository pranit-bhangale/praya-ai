package com.pranit.praya.client.internal.service;

import com.pranit.praya.client.api.ApiClient;
import com.pranit.praya.client.api.ExternalApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.util.Map;
import java.util.Objects;

/**
 * Default {@link ApiClient} implementation backed by {@link RestClient}.
 */
@Slf4j
@Component
public class RestApiClient implements ApiClient {

    private final RestClient restClient;

    public RestApiClient(@Qualifier("apiRestClient") final RestClient restClient) {
        this.restClient = Objects.requireNonNull(restClient, "restClient must not be null");
    }

    @Override
    public String get(final String uri) {
        return get(uri, Map.of());
    }

    @Override
    public String get(final String uri, final Map<String, String> headers) {
        Objects.requireNonNull(uri, "uri must not be null");
        try {
            final RestClient.RequestHeadersSpec<?> spec = isAbsoluteUri(uri)
                    ? restClient.get().uri(URI.create(uri)) : restClient.get().uri(uri);
            if (headers != null && !headers.isEmpty()) {
                spec.headers(httpHeaders -> headers.forEach((name, value) -> {
                    if (name != null && !name.isBlank() && value != null && !value.isBlank()) {
                        httpHeaders.set(name, value);
                    }
                }));
            }
            return spec.retrieve().body(String.class);
        } catch (final RestClientResponseException ex) {
            final int statusCode = ex.getStatusCode().value();
            final HttpStatus status = HttpStatus.resolve(statusCode);
            final HttpStatus resolved = status != null ? status : HttpStatus.BAD_GATEWAY;
            if (resolved == HttpStatus.NOT_FOUND) {
                log.debug("GET request to '{}' returned HTTP {}", uri, statusCode);
            } else {
                log.warn("GET request to '{}' returned HTTP {}", uri, statusCode);
            }
            throw new ExternalApiException(
                    resolved, "External GET API returned status " + statusCode + ".", ex
            );
        } catch (final RestClientException ex) {
            log.warn("GET request failed for URI '{}': {}", uri, ex.getMessage());
            throw new ExternalApiException("Failed to call external GET API.", ex);
        }
    }

    private static boolean isAbsoluteUri(final String uri) {
        return uri.startsWith("http://") || uri.startsWith("https://");
    }
}
