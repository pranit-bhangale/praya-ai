package com.pranit.praya.ai.prompt;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class PromptRenderer {

    public String render(final AiPrompt prompt, final Map<String, Object> variables) {
        final Map<String, Object> resolved = new LinkedHashMap<>(prompt.defaults());
        if (variables != null) {
            variables.forEach((key, value) -> {
                if (key != null && value != null && !(value instanceof String s && s.isBlank())) {
                    resolved.put(key, value instanceof String s ? s.trim() : value);
                }
            });
        }
        validateVariables(prompt, resolved);
        return new PromptTemplate(prompt.template()).render(resolved);
    }

    private void validateVariables(final AiPrompt prompt, final Map<String, Object> variables) {
        for (final String variable : prompt.variables()) {
            if (variables.get(variable) == null) {
                throw new IllegalArgumentException("Missing required variable: " + variable);
            }
        }
    }
}
