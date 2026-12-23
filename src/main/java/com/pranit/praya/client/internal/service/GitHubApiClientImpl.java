package com.pranit.praya.client.internal.service;

import com.pranit.praya.client.api.ApiClient;
import com.pranit.praya.client.api.GitHubApiClient;
import com.pranit.praya.client.internal.config.GitHubConstant;
import com.pranit.praya.client.internal.config.GitHubProperties;
import com.pranit.praya.shared.json.JsonSupport;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.type.TypeReference;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Thread-safe GitHub REST client scoped strictly to reading data from a single
 * configured public repository and branch. Delegates all HTTP GET calls to {@link ApiClient}.
 */
@Service
@EnableConfigurationProperties(GitHubProperties.class)
public class GitHubApiClientImpl implements GitHubApiClient {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<List<Map<String, Object>>> LIST_TYPE = new TypeReference<>() {
    };

    private final ApiClient apiClient;
    private final GitHubProperties properties;

    public GitHubApiClientImpl(final ApiClient apiClient, final GitHubProperties properties) {
        this.apiClient = Objects.requireNonNull(apiClient, "apiClient must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
    }

    @Override
    public Map<String, Object> getRepository() {
        properties.requireConfigured();
        final String uri = UriComponentsBuilder.fromUriString(properties.baseUrl())
                .path(GitHubConstant.REPO_PATH)
                .buildAndExpand(properties.owner(), properties.repo())
                .encode()
                .toUriString();
        final String body = apiClient.get(uri, buildHeaders(GitHubConstant.MEDIA_TYPE_JSON));
        return parseObject(body);
    }

    @Override
    public Map<String, Object> getRepoTree() {
        properties.requireConfigured();
        final String uri = UriComponentsBuilder.fromUriString(properties.baseUrl())
                .path(GitHubConstant.TREE_PATH)
                .queryParam(GitHubConstant.QUERY_PARAM_RECURSIVE, GitHubConstant.QUERY_PARAM_RECURSIVE_VALUE)
                .buildAndExpand(properties.owner(), properties.repo(), properties.branch())
                .encode()
                .toUriString();
        final String body = apiClient.get(uri, buildHeaders(GitHubConstant.MEDIA_TYPE_JSON));
        return parseObject(body);
    }

    @Override
    public List<Map<String, Object>> listDirectory(final String path) {
        properties.requireConfigured();
        final UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(properties.baseUrl())
                .path(GitHubConstant.CONTENTS_PATH);
        final String normalized = normalizeOptionalPath(path);
        if (!normalized.isEmpty()) builder.pathSegment(splitAndValidatePath(normalized));
        final String uri = builder
                .queryParam(GitHubConstant.QUERY_PARAM_REF, properties.branch())
                .buildAndExpand(properties.owner(), properties.repo())
                .encode()
                .toUriString();
        final String body = apiClient.get(uri, buildHeaders(GitHubConstant.MEDIA_TYPE_JSON));
        if (JsonSupport.isEmpty(body)) return List.of();
        return JsonSupport.read(body, LIST_TYPE);
    }

    @Override
    public String getFileContent(final String path) {
        properties.requireConfigured();
        final String[] segments = splitAndValidatePath(path);
        final String uri = UriComponentsBuilder.fromUriString(properties.baseUrl())
                .path(GitHubConstant.CONTENTS_PATH)
                .pathSegment(segments)
                .queryParam(GitHubConstant.QUERY_PARAM_REF, properties.branch())
                .buildAndExpand(properties.owner(), properties.repo())
                .encode()
                .toUriString();
        return apiClient.get(uri, buildHeaders(GitHubConstant.MEDIA_TYPE_RAW));
    }

    private static String normalizeOptionalPath(final String path) {
        if (path == null) return "";
        final String normalized = path.trim().replace('\\', '/');
        final String withoutLeading = normalized.startsWith("/") ? normalized.substring(1) : normalized;
        return withoutLeading.endsWith("/")
                ? withoutLeading.substring(0, withoutLeading.length() - 1) : withoutLeading;
    }

    private static String[] splitAndValidatePath(final String path) {
        if (path == null || path.isBlank()) throw new IllegalArgumentException("path must not be blank");
        final String normalized = normalizeOptionalPath(path);
        if (normalized.isEmpty()) throw new IllegalArgumentException("path must not be blank");
        final String[] segments = normalized.split("/");
        for (final String segment : segments) {
            if (segment.isBlank() || ".".equals(segment) || "..".equals(segment)) {
                throw new IllegalArgumentException("path contains invalid segment: " + path);
            }
        }
        return segments;
    }

    private Map<String, String> buildHeaders(final String acceptMediaType) {
        final Map<String, String> headers = new LinkedHashMap<>();
        headers.put(HttpHeaders.ACCEPT, acceptMediaType);
        headers.put(GitHubConstant.HEADER_API_VERSION, properties.apiVersion());
        headers.put(HttpHeaders.USER_AGENT, properties.userAgent());
        if (properties.hasAccessToken()) {
            headers.put(HttpHeaders.AUTHORIZATION, GitHubConstant.HEADER_BEARER_PREFIX + properties.accessToken());
        }
        return headers;
    }

    private static Map<String, Object> parseObject(final String body) {
        if (JsonSupport.isEmpty(body)) return Map.of();
        return JsonSupport.read(body, MAP_TYPE);
    }
}
