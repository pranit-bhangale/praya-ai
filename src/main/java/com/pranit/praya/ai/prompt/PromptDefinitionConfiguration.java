package com.pranit.praya.ai.prompt;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

@Configuration
public class PromptDefinitionConfiguration {

    @Bean
    public List<AiPrompt> promptDefinitions() {
        return List.of(
                AiPrompt.builder()
                        .id("blog-explorer")
                        .label("Blog")
                        .description("Explore and summarize Pranit's available blog posts using verified tool data.")
                        .category(PromptCategory.BLOG)
                        .template("""
                                Help the user explore Pranit's blog topic: {topic}.
                                Use only verified information returned by the available portfolio tools.
                                If no matching blog post exists, state that plainly without guessing.
                                """)
                        .variables(List.of("topic"))
                        .defaults(Map.of("topic", "all available blog content"))
                        .build(),
                AiPrompt.builder()
                        .id("project-explorer")
                        .label("Project")
                        .description("Explore Pranit's available projects using verified tool data.")
                        .category(PromptCategory.PROJECT)
                        .template("""
                                Help the user understand Pranit's project topic: {topic}.
                                Use only verified information returned by the available portfolio tools.
                                If no matching project exists, state that plainly without guessing.
                                """)
                        .variables(List.of("topic"))
                        .defaults(Map.of("topic", "project overview"))
                        .build(),
                AiPrompt.builder()
                        .id("resume-explorer")
                        .label("Resume")
                        .description("Ask about portfolio information supported by available tools.")
                        .category(PromptCategory.RESUME)
                        .template("""
                                Answer questions about: {topic}.
                                Use only verified information returned by the available portfolio tools.
                                If resume details are not provided by any available tool, state that plainly and offer available portfolio topics instead.
                                """)
                        .variables(List.of("topic"))
                        .defaults(Map.of("topic", "professional background"))
                        .build(),
                AiPrompt.builder()
                        .id("general-assistant")
                        .label("General")
                        .description("Ask questions strictly related to Pranit's available portfolio information.")
                        .category(PromptCategory.GENERAL)
                        .template("""
                                Answer the following question strictly using Pranit's available portfolio tools:
                                {question}
                                If the question is outside the available tools, politely decline and list the supported portfolio topics.
                                """)
                        .variables(List.of("question"))
                        .defaults(Map.of())
                        .build()
        );
    }
}
