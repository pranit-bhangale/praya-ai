package com.pranit.praya.ai.prompt;

import lombok.Builder;

import java.util.List;
import java.util.Map;

@Builder
public record AiPrompt(
        String id,
        String label,
        String description,
        PromptCategory category,
        String template,
        List<String> variables,
        Map<String, Object> defaults
) {
    public AiPrompt {
        variables = variables == null ? List.of() : List.copyOf(variables);
        defaults = defaults == null ? Map.of() : Map.copyOf(defaults);
    }

    public PromptCatalogResponse toCatalogResponse() {
        return PromptCatalogResponse.builder()
                .id(id)
                .label(label)
                .description(description)
                .category(category)
                .build();
    }
}
