package com.pranit.praya.client.api;

/**
 * Minimal HTTP GET client abstraction backed by Spring's {@link org.springframework.web.client.RestClient}.
 * Parse the returned JSON payload with {@link com.pranit.praya.shared.json.JsonSupport}.
 */
public interface ApiClient {

    String get(String uri);
}
