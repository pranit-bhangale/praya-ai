package com.pranit.praya.source.tool;

import com.pranit.praya.client.api.ExternalApiException;
import com.pranit.praya.client.api.GitHubApiClient;
import com.pranit.praya.shared.json.JsonSupport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Shared helper for feature-scoped portfolio tools backed by {@link GitHubApiClient}.
 *
 * <p>Supports the repository's folder-per-item layout (for example {@code projects/praya-ai/meta.yaml}
 * + {@code project.md} and {@code blogs/<title>/meta.yaml} + {@code blog.md}) as well as flat files.
 * Includes a thread-safe in-memory TTL cache to avoid repeated GitHub API calls and eliminate
 * speculative 404 lookups by listing directories before reading files.
 */
@Slf4j
@Component
public class PortfolioContentHelper {

    static final Duration DEFAULT_CACHE_TTL = Duration.ofMinutes(10);
    private static final String META_FILE_NAME = "meta.yaml";
    private static final String TYPE_FILE = "file";
    private static final String TYPE_DIR = "dir";

    private final GitHubApiClient gitHubApiClient;
    private final Duration cacheTtl;
    private final Clock clock;

    private final ConcurrentHashMap<String, CacheEntry<List<Map<String, Object>>>> directoryCache =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CacheEntry<String>> fileCache =
            new ConcurrentHashMap<>();

    @Autowired
    public PortfolioContentHelper(final GitHubApiClient gitHubApiClient) {
        this(gitHubApiClient, DEFAULT_CACHE_TTL, Clock.systemUTC());
    }

    PortfolioContentHelper(
            final GitHubApiClient gitHubApiClient,
            final Duration cacheTtl,
            final Clock clock
    ) {
        this.gitHubApiClient = Objects.requireNonNull(gitHubApiClient, "gitHubApiClient must not be null");
        this.cacheTtl = Objects.requireNonNull(cacheTtl, "cacheTtl must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Lists entries inside {@code directory} directly (zero speculative 404 probes).
     * If a directory contains an {@code overview.md} or {@code index.md} file in its listing,
     * that file's content is returned; otherwise returns a clean JSON summary of entries.
     */
    String overview(final String directory, final List<String> preferredFileNames, final String featureLabel) {
        try {
            final List<Map<String, Object>> entries = listDirectoryCached(directory);
            if (entries.isEmpty()) {
                return "No " + featureLabel + " entries found.";
            }

            final Optional<String> overviewPath = findFilePathByNames(entries, preferredFileNames);
            if (overviewPath.isPresent()) {
                final String content = getFileContentCached(overviewPath.get());
                if (content != null && !content.isBlank()) {
                    return content;
                }
            }

            final List<Map<String, String>> summary = new ArrayList<>();
            for (final Map<String, Object> entry : entries) {
                final String type = entryType(entry);
                if (!TYPE_DIR.equals(type) && !TYPE_FILE.equals(type)) continue;
                final String name = entryName(entry);
                if (name.isBlank()) continue;
                final Map<String, String> item = new LinkedHashMap<>();
                item.put("name", TYPE_FILE.equals(type) ? stripExtension(name) : name);
                item.put("path", entryPath(entry));
                item.put("type", type);
                summary.add(item);
            }
            if (summary.isEmpty()) {
                return "No " + featureLabel + " entries found.";
            }
            return JsonSupport.write(summary);
        } catch (final ExternalApiException | IllegalArgumentException | IllegalStateException ex) {
            log.warn("Failed to load {} overview from '{}': {}", featureLabel, directory, ex.getMessage());
            return "Unable to fetch " + featureLabel + " overview: " + ex.getMessage();
        }
    }

    String findByName(final String directory, final String name, final String featureLabel) {
        if (name == null || name.isBlank()) {
            return "Please provide a " + featureLabel + " name.";
        }
        final String target = normalize(name);
        try {
            final List<Map<String, Object>> entries = listDirectoryCached(directory);
            final Optional<Map<String, Object>> matchedEntry = findMatchingEntry(entries, target);
            if (matchedEntry.isEmpty()) {
                return "No " + featureLabel + " found matching '" + name.trim() + "'.";
            }
            final String content = loadEntryContent(matchedEntry.get(), featureLabel);
            return content != null && !content.isBlank()
                    ? content
                    : "No content available for " + featureLabel + " '" + name.trim() + "'.";
        } catch (final ExternalApiException | IllegalArgumentException | IllegalStateException ex) {
            log.warn("Failed to find {} '{}' in '{}': {}", featureLabel, name, directory, ex.getMessage());
            return "Unable to fetch " + featureLabel + " '" + name.trim() + "': " + ex.getMessage();
        }
    }

    String findByKeyword(final String directory, final String keyword, final String featureLabel, final String fieldLabel) {
        if (keyword == null || keyword.isBlank()) {
            return "Please provide a " + fieldLabel + " to search " + featureLabel + ".";
        }
        return findByKeywords(directory, List.of(keyword), featureLabel, fieldLabel);
    }

    /**
     * Filters folder- or file-based entries that match ALL provided keywords (single or list)
     * across entry name, {@code meta.yaml}, and markdown content.
     */
    String findByKeywords(
            final String directory,
            final List<String> keywords,
            final String featureLabel,
            final String fieldLabel
    ) {
        final List<String> cleaned = keywords == null
                ? List.of()
                : keywords.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
        if (cleaned.isEmpty()) {
            return "Please provide at least one " + fieldLabel + " to search " + featureLabel + ".";
        }
        final String displayQuery = String.join(", ", cleaned);
        try {
            final List<Map<String, Object>> entries = listDirectoryCached(directory);
            final List<Map<String, Object>> matches = new ArrayList<>();
            for (final Map<String, Object> entry : entries) {
                final String type = entryType(entry);
                if (!TYPE_DIR.equals(type) && !TYPE_FILE.equals(type)) continue;
                final String path = entryPath(entry);
                final String name = entryName(entry);
                if (path.isBlank() || name.isBlank()) continue;

                final String displayName = TYPE_FILE.equals(type) ? stripExtension(name) : name;
                final String normalizedDisplayName = normalize(displayName);
                final String content = loadEntryContentSafe(entry, featureLabel);
                if (content == null || content.isBlank()) continue;
                final String lowerContent = content.toLowerCase(Locale.ROOT);

                final boolean allMatched = cleaned.stream().allMatch(term -> {
                    final String needle = term.toLowerCase(Locale.ROOT);
                    final String slugNeedle = normalize(term);
                    final boolean nameMatched = !slugNeedle.isEmpty() && normalizedDisplayName.contains(slugNeedle);
                    return nameMatched || lowerContent.contains(needle);
                });

                if (allMatched) {
                    final Map<String, Object> match = new LinkedHashMap<>();
                    match.put("name", displayName);
                    match.put("path", path);
                    match.put("content", content);
                    matches.add(match);
                }
            }
            if (matches.isEmpty()) {
                return "No " + featureLabel + " found matching " + fieldLabel + " '" + displayQuery + "'.";
            }
            return JsonSupport.write(matches);
        } catch (final ExternalApiException | IllegalArgumentException | IllegalStateException ex) {
            log.warn("Failed to filter {} by {} '{}': {}", featureLabel, fieldLabel, displayQuery, ex.getMessage());
            return "Unable to search " + featureLabel + " by " + fieldLabel + " '" + displayQuery + "': " + ex.getMessage();
        }
    }

    /**
     * Clears all cached directory listings and file contents.
     */
    public void evictAll() {
        this.directoryCache.clear();
        this.fileCache.clear();
    }

    private List<Map<String, Object>> listDirectoryCached(final String directory) {
        final String key = directory == null ? "" : directory.trim();
        return getOrLoad(this.directoryCache, key, () -> {
            final List<Map<String, Object>> entries = gitHubApiClient.listDirectory(key);
            return entries == null ? List.of() : List.copyOf(entries);
        });
    }

    private String getFileContentCached(final String path) {
        final String key = path.trim();
        return getOrLoad(this.fileCache, key, () -> {
            final String content = gitHubApiClient.getFileContent(key);
            return content == null ? "" : content;
        });
    }

    private <T> T getOrLoad(
            final ConcurrentHashMap<String, CacheEntry<T>> cache,
            final String key,
            final Supplier<T> loader
    ) {
        final Instant now = this.clock.instant();
        final CacheEntry<T> existing = cache.get(key);
        if (existing != null && !existing.isExpired(now)) {
            return existing.value();
        }
        // Only cache successful results; exceptions propagate without poisoning the cache.
        final T loaded = loader.get();
        cache.put(key, new CacheEntry<>(loaded, now.plus(this.cacheTtl)));
        return loaded;
    }

    private String loadEntryContentSafe(final Map<String, Object> entry, final String featureLabel) {
        try {
            return loadEntryContent(entry, featureLabel);
        } catch (final ExternalApiException | IllegalArgumentException | IllegalStateException ex) {
            log.debug("Skipping unreadable {} entry '{}': {}", featureLabel, entryPath(entry), ex.getMessage());
            return null;
        }
    }

    private String loadEntryContent(final Map<String, Object> entry, final String featureLabel) {
        final String type = entryType(entry);
        final String path = entryPath(entry);
        if (TYPE_FILE.equals(type)) {
            return getFileContentCached(path);
        }
        if (TYPE_DIR.equals(type)) {
            return loadFolderEntryContent(path, featureLabel);
        }
        return null;
    }

    /**
     * Reads a folder-based item (e.g. {@code projects/praya-ai}) by listing its files first
     * and reading {@code meta.yaml} (if present) plus the primary markdown file (e.g. {@code project.md},
     * {@code blog.md}, or the first {@code .md} file) with zero speculative 404 requests.
     */
    private String loadFolderEntryContent(final String folderPath, final String featureLabel) {
        final List<Map<String, Object>> children = listDirectoryCached(folderPath);
        if (children.isEmpty()) return null;

        String metaPath = null;
        String preferredMdPath = null;
        String fallbackMdPath = null;
        final String preferredMdName = featureLabel.toLowerCase(Locale.ROOT) + ".md";

        for (final Map<String, Object> child : children) {
            if (!TYPE_FILE.equals(entryType(child))) continue;
            final String name = entryName(child);
            final String path = entryPath(child);
            if (name.isBlank() || path.isBlank()) continue;
            final String lowerName = name.toLowerCase(Locale.ROOT);
            if (lowerName.equals(META_FILE_NAME) || lowerName.equals("meta.yml")) {
                metaPath = path;
            } else if (lowerName.equals(preferredMdName)) {
                preferredMdPath = path;
            } else if (fallbackMdPath == null && lowerName.endsWith(".md")) {
                fallbackMdPath = path;
            }
        }

        final String markdownPath = preferredMdPath != null ? preferredMdPath : fallbackMdPath;
        final String metaContent = metaPath != null ? getFileContentCached(metaPath) : "";
        final String markdownContent = markdownPath != null ? getFileContentCached(markdownPath) : "";

        if (!metaContent.isBlank() && !markdownContent.isBlank()) {
            return "### Metadata\n```yaml\n" + metaContent.strip() + "\n```\n\n" + markdownContent.strip();
        }
        if (!markdownContent.isBlank()) {
            return markdownContent;
        }
        if (!metaContent.isBlank()) {
            return "### Metadata\n```yaml\n" + metaContent.strip() + "\n```";
        }
        return null;
    }

    private static Optional<String> findFilePathByNames(
            final List<Map<String, Object>> entries,
            final List<String> preferredFileNames
    ) {
        if (preferredFileNames == null || preferredFileNames.isEmpty()) return Optional.empty();
        for (final String preferred : preferredFileNames) {
            for (final Map<String, Object> entry : entries) {
                if (!TYPE_FILE.equals(entryType(entry))) continue;
                if (entryName(entry).equalsIgnoreCase(preferred)) {
                    final String path = entryPath(entry);
                    if (!path.isBlank()) return Optional.of(path);
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<Map<String, Object>> findMatchingEntry(
            final List<Map<String, Object>> entries,
            final String target
    ) {
        if (target.isEmpty()) return Optional.empty();
        Map<String, Object> partialMatch = null;
        for (final Map<String, Object> entry : entries) {
            final String type = entryType(entry);
            if (!TYPE_DIR.equals(type) && !TYPE_FILE.equals(type)) continue;
            final String name = entryName(entry);
            final String path = entryPath(entry);
            if (name.isBlank() || path.isBlank()) continue;
            final String normalizedName = normalize(TYPE_FILE.equals(type) ? stripExtension(name) : name);
            if (normalizedName.equals(target)) return Optional.of(entry);
            if (partialMatch == null && normalizedName.contains(target)) partialMatch = entry;
        }
        return Optional.ofNullable(partialMatch);
    }

    private static String entryName(final Map<String, Object> entry) {
        return String.valueOf(entry.getOrDefault("name", "")).trim();
    }

    private static String entryPath(final Map<String, Object> entry) {
        return String.valueOf(entry.getOrDefault("path", "")).trim();
    }

    private static String entryType(final Map<String, Object> entry) {
        return String.valueOf(entry.getOrDefault("type", "")).trim().toLowerCase(Locale.ROOT);
    }

    private static String normalize(final String value) {
        return value.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }

    private static String stripExtension(final String fileName) {
        final int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private record CacheEntry<T>(T value, Instant expiresAt) {
        boolean isExpired(final Instant now) {
            return !now.isBefore(this.expiresAt);
        }
    }
}
