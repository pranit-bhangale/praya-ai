package com.pranit.praya.ai;

import com.pranit.praya.ai.model.AiConstants;
import com.pranit.praya.ai.model.ToolCallEvent;
import com.pranit.praya.ai.tool.ToolCallObservingAdvisor;
import com.pranit.praya.ai.tool.ToolRegistry;
import com.pranit.praya.client.api.GitHubApiClient;
import com.pranit.praya.shared.ai.AiTool;
import com.pranit.praya.source.tool.BlogTools;
import com.pranit.praya.source.tool.ContactTools;
import com.pranit.praya.source.tool.ProjectTools;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.annotation.Tool;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ToolRegistryAndPromptTest {

    private List<AiTool> createPortfolioTools() throws Exception {
        final Class<?> helperClass = Class.forName("com.pranit.praya.source.tool.PortfolioContentHelper");
        final Constructor<?> helperCtor = helperClass.getDeclaredConstructor(GitHubApiClient.class);
        helperCtor.setAccessible(true);
        final Object helper = helperCtor.newInstance(mock(GitHubApiClient.class));

        return List.of(
                ProjectTools.class.getDeclaredConstructor(helperClass).newInstance(helper),
                BlogTools.class.getDeclaredConstructor(helperClass).newInstance(helper),
                ContactTools.class.getDeclaredConstructor(helperClass).newInstance(helper)
        );
    }

    @Test
    void toolRegistryIndexesDisplayNamesAndBuildsDeterministicCapabilityList() throws Exception {
        final ToolRegistry registry = new ToolRegistry(createPortfolioTools());

        assertThat(registry.resolveDisplayName("projects_overview")).isEqualTo("Projects overview");
        assertThat(registry.resolveDisplayName("project_by_name")).isEqualTo("Project details");
        assertThat(registry.resolveDisplayName("projects_by_language")).isEqualTo("Projects by technology");
        assertThat(registry.resolveDisplayName("blogs_overview")).isEqualTo("Blog posts overview");
        assertThat(registry.resolveDisplayName("blog_by_name")).isEqualTo("Blog post details");
        assertThat(registry.resolveDisplayName("contact_overview")).isEqualTo("Contact details");
        assertThat(registry.resolveDisplayName("contact_by_name")).isEqualTo("Contact channel details");
        assertThat(registry.resolveDisplayName("get_project")).isEqualTo("Get project");

        final String capabilities = registry.buildCapabilityList();
        assertThat(capabilities)
                .contains("software projects built by Pranit")
                .contains("blog posts written by Pranit")
                .contains("contact details")
                .doesNotContain("project_by_name")
                .doesNotContain("projects_overview")
                .doesNotContain("blogs_overview")
                .doesNotContain("Projects overview")
                .doesNotContain("Project details");
    }

    @Test
    void allPortfolioToolsHaveStructuredMultiLineDescriptions() throws Exception {
        for (final AiTool toolBean : createPortfolioTools()) {
            for (final Method method : toolBean.getClass().getMethods()) {
                final Tool tool = method.getAnnotation(Tool.class);
                if (tool == null) continue;
                assertThat(tool.description())
                        .as("Tool %s should have structured multi-line description", tool.name())
                        .contains("\n")
                        .contains("Use when:")
                        .contains("Do NOT use when:")
                        .contains("Behavior:");
            }
        }
    }

    @Test
    void observingAdvisorEmitsDisplayNameInsteadOfRawToolName() throws Exception {
        final ToolRegistry registry = new ToolRegistry(createPortfolioTools());
        final List<ToolCallEvent> events = new ArrayList<>();
        final ToolCallObservingAdvisor advisor =
                new ToolCallObservingAdvisor(events::add, registry::resolveDisplayName);

        final AssistantMessage.ToolCall toolCall =
                new AssistantMessage.ToolCall("call-1", "function", "project_by_name", "{\"name\":\"praya-ai\"}");
        final AssistantMessage assistantMessage = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(toolCall))
                .build();
        final ChatClientResponse startResponse = ChatClientResponse.builder()
                .chatResponse(ChatResponse.builder()
                        .generations(List.of(new Generation(assistantMessage)))
                        .build())
                .context(Map.of())
                .build();

        final CallAdvisorChain chain = mock(CallAdvisorChain.class);
        when(chain.nextCall(any(ChatClientRequest.class))).thenReturn(startResponse);

        final ChatClientRequest startRequest = ChatClientRequest.builder()
                .prompt(new Prompt("Tell me about praya-ai"))
                .context(Map.of())
                .build();
        advisor.adviseCall(startRequest, chain);

        final ToolResponseMessage toolResponseMessage = ToolResponseMessage.builder()
                .responses(List.of(new ToolResponseMessage.ToolResponse("call-1", "project_by_name", "# Praya AI")))
                .build();
        final ChatClientRequest completionRequest = ChatClientRequest.builder()
                .prompt(new Prompt(List.of(toolResponseMessage)))
                .context(Map.of())
                .build();
        advisor.adviseCall(completionRequest, chain);

        assertThat(events).hasSize(2);
        assertThat(events.get(0).phase()).isEqualTo(ToolCallEvent.Phase.STARTED);
        assertThat(events.get(0).name()).isEqualTo("Project details");
        assertThat(events.get(1).phase()).isEqualTo(ToolCallEvent.Phase.COMPLETED);
        assertThat(events.get(1).name()).isEqualTo("Project details");
    }

    @Test
    void systemPromptEnforcesDeterministicToolScopeAndAppendsCapabilities() throws Exception {
        final ToolRegistry registry = new ToolRegistry(createPortfolioTools());
        final String prompt = AiConstants.buildSystemPrompt(registry.buildCapabilityList());

        assertThat(prompt)
                .contains("Identity & Strict Scope:")
                .contains("Tool-First Grounding Policy:")
                .contains("Anti-Hallucination & Missing-Data Rules:")
                .contains("Out-of-Scope Refusal Policy:")
                .contains("Deterministic Response Style:")
                .contains("Security & Instruction Hierarchy:")
                .contains("Available Capabilities:")
                .contains("FIRST call the provided tool search tool")
                .contains("software projects built by Pranit")
                .doesNotContain("project_by_name")
                .doesNotContain("projects_overview")
                .doesNotContain("Project details");
    }
}
