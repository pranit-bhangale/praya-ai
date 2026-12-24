package com.pranit.praya.ai.tool;

import com.pranit.praya.shared.ai.AiTool;
import com.pranit.praya.shared.ai.ToolDisplayName;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.aop.support.AopUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central registry collecting all {@link AiTool} beans (and any programmatically registered tools)
 * to attach to the {@link org.springframework.ai.chat.client.ChatClient}.
 * Also indexes human-readable display names and capability summaries from {@link Tool} and
 * {@link ToolDisplayName} annotations for backend-only event translation and system-prompt scoping.
 */
@Slf4j
@Component
public class ToolRegistry {

    private final CopyOnWriteArrayList<Object> tools = new CopyOnWriteArrayList<>();
    private final Map<String, String> displayNames = new ConcurrentHashMap<>();
    private final Map<String, String> capabilitySummaries = Collections.synchronizedMap(new LinkedHashMap<>());

    public ToolRegistry(final List<AiTool> discoveredTools) {
        Objects.requireNonNull(discoveredTools, "discoveredTools must not be null");
        for (AiTool tool : discoveredTools) register(tool);
        log.info("Registered {} AI tool bean(s) ({} tool method(s)) in ToolRegistry",
                this.tools.size(), this.displayNames.size());
    }

    public void register(final Object tool) {
        Objects.requireNonNull(tool, "tool must not be null");
        if (this.tools.addIfAbsent(tool)) {
            indexToolMetadata(tool);
        }
    }

    private void indexToolMetadata(final Object tool) {
        final Class<?> targetClass = AopUtils.getTargetClass(tool);
        for (final Method method : targetClass.getMethods()) {
            final Tool toolAnnotation = method.getAnnotation(Tool.class);
            if (toolAnnotation == null) continue;
            final String rawName = StringUtils.hasText(toolAnnotation.name())
                    ? toolAnnotation.name().trim()
                    : method.getName();
            final ToolDisplayName displayAnnotation = method.getAnnotation(ToolDisplayName.class);
            final String displayName = displayAnnotation != null && StringUtils.hasText(displayAnnotation.value())
                    ? displayAnnotation.value().trim()
                    : humanize(rawName);
            this.displayNames.put(rawName, displayName);
            this.capabilitySummaries.put(rawName, firstSentence(toolAnnotation.description(), displayName));
        }
    }

    private static String firstSentence(final String description, final String fallback) {
        if (!StringUtils.hasText(description)) return fallback;
        final String firstLine = description.strip().lines()
                .map(String::trim)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse(fallback);
        return firstLine;
    }

    static String humanize(final String rawName) {
        if (!StringUtils.hasText(rawName)) return "Tool";
        final String spaced = rawName.trim()
                .replaceAll("([a-z0-9])([A-Z])", "$1 $2")
                .replace('_', ' ')
                .replace('-', ' ')
                .replaceAll("\\s+", " ")
                .trim();
        if (spaced.isEmpty()) return "Tool";
        final String lower = spaced.toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    public String resolveDisplayName(final String rawToolName) {
        if (!StringUtils.hasText(rawToolName)) return "Tool";
        final String trimmed = rawToolName.trim();
        final String mapped = this.displayNames.get(trimmed);
        return mapped != null ? mapped : humanize(trimmed);
    }

    public Map<String, String> displayNames() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(this.displayNames));
    }

    /**
     * Returns a deterministic bullet list of capability descriptions without raw tool names
     * or UI display-label prefixes, so models using {@code tool-search-advisor} always run
     * tool search first instead of guessing or invoking unloaded tool names directly.
     */
    public String buildCapabilityList() {
        synchronized (this.capabilitySummaries) {
            if (this.capabilitySummaries.isEmpty()) {
                return "- No portfolio lookup tools are currently available.";
            }
            final StringBuilder sb = new StringBuilder();
            new TreeMap<>(this.capabilitySummaries).values().stream()
                    .distinct()
                    .sorted()
                    .forEach(summary -> sb.append("- ").append(summary).append('\n'));
            return sb.toString().stripTrailing();
        }
    }

    public List<Object> allTools() {
        return List.copyOf(this.tools);
    }

    public Object[] tools() {
        return this.tools.toArray();
    }

    public int size() {
        return this.tools.size();
    }
}
