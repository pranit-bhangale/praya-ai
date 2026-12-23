package com.pranit.praya.client.api;

import java.util.Map;

/**
 * Minimal HTTP GET client abstraction backed by Spring's {@link org.springframework.web.client.RestClient}.
 * Parse the returned JSON payload with {@link com.pranit.praya.shared.json.JsonSupport}.
 */
public interface ApiClient {

    String get(String uri);

    String get(String uri, Map<String, String> headers);
}
