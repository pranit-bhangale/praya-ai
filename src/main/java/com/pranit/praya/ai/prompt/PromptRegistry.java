package com.pranit.praya.ai.prompt;

import com.pranit.praya.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class PromptRegistry {

    private final Map<String, AiPrompt> prompts;

    public PromptRegistry(final List<AiPrompt> promptDefinitions) {
        final Map<String, AiPrompt> map = new LinkedHashMap<>();
        for (final AiPrompt prompt : promptDefinitions) {
            if (map.putIfAbsent(prompt.id(), prompt) != null) {
                throw new IllegalStateException("Duplicate prompt id: " + prompt.id());
            }
        }
        this.prompts = Collections.unmodifiableMap(map);
    }

    public List<AiPrompt> findAll() {
        return List.copyOf(prompts.values());
    }

    public AiPrompt getRequired(final String id) {
        return findById(id).orElseThrow(() -> new PromptNotFoundException(id));
    }

    public Optional<AiPrompt> findById(final String id) {
        return Optional.ofNullable(prompts.get(id));
    }

    public static class PromptNotFoundException extends ResourceNotFoundException {
        public PromptNotFoundException(final String id) {
            super("PROMPT_NOT_FOUND", "Prompt not found: " + id);
        }
    }
}
