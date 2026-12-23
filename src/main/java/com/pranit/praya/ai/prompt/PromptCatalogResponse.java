package com.pranit.praya.ai.prompt;

import lombok.Builder;

@Builder
public record PromptCatalogResponse(
        String id,
        String label,
        String description,
        PromptCategory category
) {
}
