package com.pranit.praya.ai.prompt;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PromptService {

    private final PromptRegistry promptRegistry;
    private final PromptRenderer promptRenderer;

    public List<PromptCatalogResponse> catalog() {
        return promptRegistry.findAll()
                .stream()
                .map(AiPrompt::toCatalogResponse)
                .toList();
    }

    public AiPrompt getPrompt(final String id) {
        return promptRegistry.getRequired(id);
    }

    public String render(final String id, final Map<String, Object> variables) {
        final AiPrompt prompt = promptRegistry.getRequired(id);
        return promptRenderer.render(prompt, variables);
    }
}
