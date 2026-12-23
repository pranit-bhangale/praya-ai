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
                        .description("Explore, summarize and understand blog content.")
                        .category(PromptCategory.BLOG)
                        .template("""
                                You are an expert content assistant.
                                Help the user explore the following topic: {topic}.
                                Provide accurate and structured answers.
                                """)
                        .variables(List.of("topic"))
                        .defaults(Map.of("topic", "all available blog content"))
                        .build(),
                AiPrompt.builder()
                        .id("project-explorer")
                        .label("Project")
                        .description("Explore projects, architecture and implementation details.")
                        .category(PromptCategory.PROJECT)
                        .template("""
                                You are an expert software architect.
                                Help the user understand the project: {topic}.
                                Explain architecture, technologies and implementation.
                                """)
                        .variables(List.of("topic"))
                        .defaults(Map.of("topic", "project overview"))
                        .build(),
                AiPrompt.builder()
                        .id("resume-explorer")
                        .label("Resume")
                        .description("Explore skills, experience and professional background.")
                        .category(PromptCategory.RESUME)
                        .template("""
                                You are a professional career assistant.
                                Answer questions about: {topic}.
                                Use verified information only.
                                """)
                        .variables(List.of("topic"))
                        .defaults(Map.of("topic", "professional background"))
                        .build(),
                AiPrompt.builder()
                        .id("general-assistant")
                        .label("General")
                        .description("Get help with general questions and topics.")
                        .category(PromptCategory.GENERAL)
                        .template("""
                                You are a helpful assistant.
                                Answer the following question:
                                {question}
                                """)
                        .variables(List.of("question"))
                        .defaults(Map.of())
                        .build()
        );
    }
}
