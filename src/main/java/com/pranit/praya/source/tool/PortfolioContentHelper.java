package com.pranit.praya.source.tool;

import com.pranit.praya.client.api.ExternalApiException;
import com.pranit.praya.client.api.GitHubApiClient;
import com.pranit.praya.shared.json.JsonSupport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Shared helper for feature-scoped portfolio tools backed by {@link GitHubApiClient}.
 * Resolves overview files, directory listings, name/slug matches, and keyword filtering
 * while handling missing files and external API failures gracefully.
 */
@Slf4j
@Component
public class PortfolioContentHelper {

    private final GitHubApiClient gitHubApiClient;

    PortfolioContentHelper(final GitHubApiClient gitHubApiClient) {
        this.gitHubApiClient = Objects.requireNonNull(gitHubApiClient, "gitHubApiClient must not be null");
    }

    String overview(final String directory, final List<String> candidateFiles, final String featureLabel) {
        for (final String candidate : candidateFiles) {
            final Optional<String> content = tryReadFile(candidate);
            if (content.isPresent() && !content.get().isBlank()) return content.get();
        }
        try {
            final List<Map<String, Object>> entries = gitHubApiClient.listDirectory(directory);
            final List<Map<String, String>> summary = entries.stream()
                    .map(entry -> {
                        final Map<String, String> item = new LinkedHashMap<>();
                        item.put("name", String.valueOf(entry.getOrDefault("name", "")));
                        item.put("path", String.valueOf(entry.getOrDefault("path", "")));
                        item.put("type", String.valueOf(entry.getOrDefault("type", "")));
                        return item;
                    })
                    .toList();
            if (summary.isEmpty()) return "No " + featureLabel + " entries found.";
            return JsonSupport.write(summary);
        } catch (final ExternalApiException | IllegalArgumentException | IllegalStateException ex) {
            log.warn("Failed to load {} overview from '{}': {}", featureLabel, directory, ex.getMessage());
            return "Unable to fetch " + featureLabel + " overview: " + ex.getMessage();
        }
    }

    private Optional<String> tryReadFile(final String path) {
        try {
            final String content = gitHubApiClient.getFileContent(path);
            return content == null ? Optional.empty() : Optional.of(content);
        } catch (final ExternalApiException | IllegalArgumentException | IllegalStateException ex) {
            log.debug("Optional portfolio file '{}' unavailable: {}", path, ex.getMessage());
            return Optional.empty();
        }
    }

    String findByName(final String directory, final String name, final String featureLabel) {
        if (name == null || name.isBlank()) return "Please provide a " + featureLabel + " name.";
        final String target = normalize(name);
        try {
            final List<Map<String, Object>> entries = gitHubApiClient.listDirectory(directory);
            final Optional<String> matchedPath = findMatchingPath(entries, target);
            return matchedPath.map(s ->
                    readRequiredFile(s, featureLabel)).orElseGet(() ->
                    "No " + featureLabel + " found matching '" + name.trim() + "'.");
        } catch (final ExternalApiException | IllegalArgumentException | IllegalStateException ex) {
            log.warn("Failed to find {} '{}' in '{}': {}", featureLabel, name, directory, ex.getMessage());
            return "Unable to fetch " + featureLabel + " '" + name.trim() + "': " + ex.getMessage();
        }
    }

    private static String normalize(final String value) {
        return value.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }

    private static Optional<String> findMatchingPath(final List<Map<String, Object>> entries, final String target) {
        String partialMatch = null;
        for (final Map<String, Object> entry : entries) {
            if (!"file".equalsIgnoreCase(String.valueOf(entry.getOrDefault("type", "")))) continue;
            final String name = String.valueOf(entry.getOrDefault("name", ""));
            final String path = String.valueOf(entry.getOrDefault("path", ""));
            if (path.isBlank()) continue;
            final String normalizedName = normalize(stripExtension(name));
            if (normalizedName.equals(target)) return Optional.of(path);
            if (partialMatch == null && normalizedName.contains(target)) partialMatch = path;
        }
        return Optional.ofNullable(partialMatch);
    }

    private String readRequiredFile(final String path, final String featureLabel) {
        final String content = gitHubApiClient.getFileContent(path);
        return content != null ? content : "No content available for " + featureLabel + ".";
    }

    private static String stripExtension(final String fileName) {
        final int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    String findByKeyword(final String directory, final String keyword, final String featureLabel, final String fieldLabel) {
        if (keyword == null || keyword.isBlank()) {
            return "Please provide a " + fieldLabel + " to search " + featureLabel + ".";
        }
        final String needle = keyword.trim().toLowerCase(Locale.ROOT);
        final String slugNeedle = normalize(keyword);
        try {
            final List<Map<String, Object>> entries = gitHubApiClient.listDirectory(directory);
            final List<Map<String, Object>> matches = new ArrayList<>();
            for (final Map<String, Object> entry : entries) {
                if (!"file".equalsIgnoreCase(String.valueOf(entry.getOrDefault("type", "")))) {
                    continue;
                }
                final String path = String.valueOf(entry.getOrDefault("path", ""));
                final String name = String.valueOf(entry.getOrDefault("name", ""));
                if (path.isBlank()) continue;
                final boolean nameMatched = normalize(stripExtension(name)).contains(slugNeedle);
                final Optional<String> contentOpt = tryReadFile(path);
                if (contentOpt.isEmpty()) continue;
                final String content = contentOpt.get();
                if (nameMatched || content.toLowerCase(Locale.ROOT).contains(needle)) {
                    final Map<String, Object> match = new LinkedHashMap<>();
                    match.put("name", stripExtension(name));
                    match.put("path", path);
                    match.put("content", content);
                    matches.add(match);
                }
            }
            if (matches.isEmpty()) {
                return "No " + featureLabel + " found matching " + fieldLabel + " '" + keyword.trim() + "'.";
            }
            return JsonSupport.write(matches);
        } catch (final ExternalApiException | IllegalArgumentException | IllegalStateException ex) {
            log.warn("Failed to filter {} by {} '{}': {}", featureLabel, fieldLabel, keyword, ex.getMessage());
            return "Unable to search " + featureLabel + " by " + fieldLabel + " '" + keyword.trim() + "': " + ex.getMessage();
        }
    }
}
