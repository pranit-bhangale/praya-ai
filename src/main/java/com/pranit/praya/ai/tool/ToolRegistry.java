package com.pranit.praya.ai.tool;

import com.pranit.praya.shared.ai.AiTool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central registry collecting all {@link AiTool} beans (and any programmatically registered tools)
 * to attach to the {@link org.springframework.ai.chat.client.ChatClient}.
 */
@Slf4j
@Component
public class ToolRegistry {

    private final CopyOnWriteArrayList<Object> tools = new CopyOnWriteArrayList<>();

    public ToolRegistry(final List<AiTool> discoveredTools) {
        Objects.requireNonNull(discoveredTools, "discoveredTools must not be null");
        for (AiTool tool : discoveredTools) register(tool);
        log.info("Registered {} AI tool bean(s) in ToolRegistry", this.tools.size());
    }

    public void register(final Object tool) {
        Objects.requireNonNull(tool, "tool must not be null");
        this.tools.addIfAbsent(tool);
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
