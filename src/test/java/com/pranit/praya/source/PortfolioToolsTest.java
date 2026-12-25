package com.pranit.praya.source;

import com.pranit.praya.ai.controller.ChatController;
import com.pranit.praya.ai.prompt.PromptCatalogResponse;
import com.pranit.praya.ai.prompt.PromptCategory;
import com.pranit.praya.ai.prompt.PromptDefinitionConfiguration;
import com.pranit.praya.ai.prompt.PromptRegistry;
import com.pranit.praya.ai.prompt.PromptRenderer;
import com.pranit.praya.ai.prompt.PromptService;
import com.pranit.praya.ai.service.ChatRateLimiter;
import com.pranit.praya.ai.service.ChatService;
import com.pranit.praya.client.api.ExternalApiException;
import com.pranit.praya.client.api.GitHubApiClient;
import com.pranit.praya.source.tool.BlogTools;
import com.pranit.praya.source.tool.ContactTools;
import com.pranit.praya.source.tool.ProjectTools;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PortfolioToolsTest {

    @Test
    void promptServiceRendersValidatesAndExposesCatalogForUi() {
        final PromptRegistry registry = new PromptRegistry(
                new PromptDefinitionConfiguration().promptDefinitions()
        );
        final PromptService service = new PromptService(registry, new PromptRenderer());

        assertThat(service.render("project-explorer", Map.of("topic", "Praya AI")))
                .contains("Praya AI");
        assertThat(service.render("project-explorer", Map.of()))
                .contains("project overview");
        assertThat(service.render("resume-explorer", Map.of()))
                .contains("professional background");
        assertThat(service.render("blog-explorer", Map.of("topic", "Spring Boot")))
                .contains("Spring Boot");

        assertThatThrownBy(() -> service.render("general-assistant", Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("question");
        assertThatThrownBy(() -> service.getPrompt("unknown"))
                .isInstanceOf(PromptRegistry.PromptNotFoundException.class);

        final ChatController controller = new ChatController(
                mock(ChatService.class),
                mock(ChatRateLimiter.class),
                service
        );
        final List<PromptCatalogResponse> catalog = controller.promptCatalog().getBody();
        assertThat(catalog).hasSize(4);
        assertThat(catalog)
                .extracting(PromptCatalogResponse::category)
                .containsExactly(
                        PromptCategory.BLOG,
                        PromptCategory.PROJECT,
                        PromptCategory.RESUME,
                        PromptCategory.GENERAL
                );
    }

    @Test
    void featureToolsSupportFolderMetaYamlMarkdownAndCacheReads() throws Exception {
        final GitHubApiClient client = mock(GitHubApiClient.class);
        doThrow(new ExternalApiException(HttpStatus.NOT_FOUND, "not found", null))
                .when(client).getFileContent(anyString());

        // Projects (folder-per-item layout matching portfolio-data repo)
        when(client.listDirectory("projects")).thenReturn(List.of(
                Map.of("name", "praya-ai", "path", "projects/praya-ai", "type", "dir"),
                Map.of("name", "notes-app", "path", "projects/notes-app", "type", "dir")
        ));
        when(client.listDirectory("projects/praya-ai")).thenReturn(List.of(
                Map.of("name", "meta.yaml", "path", "projects/praya-ai/meta.yaml", "type", "file"),
                Map.of("name", "project.md", "path", "projects/praya-ai/project.md", "type", "file")
        ));
        when(client.listDirectory("projects/notes-app")).thenReturn(List.of(
                Map.of("name", "meta.yaml", "path", "projects/notes-app/meta.yaml", "type", "file"),
                Map.of("name", "project.md", "path", "projects/notes-app/project.md", "type", "file")
        ));
        doReturn("title: Praya AI\ntags: [Java, Spring Boot]")
                .when(client).getFileContent("projects/praya-ai/meta.yaml");
        doReturn("# Praya AI\nBuilt with Java and Spring Boot")
                .when(client).getFileContent("projects/praya-ai/project.md");
        doReturn("title: Notes App\ntags: [TypeScript]")
                .when(client).getFileContent("projects/notes-app/meta.yaml");
        doReturn("# Notes App\nBuilt with TypeScript")
                .when(client).getFileContent("projects/notes-app/project.md");

        // Blogs (folder-per-item layout)
        when(client.listDirectory("blogs")).thenReturn(List.of(
                Map.of(
                        "name", "Building Production AI Agents with Spring AI",
                        "path", "blogs/Building Production AI Agents with Spring AI",
                        "type", "dir"
                )
        ));
        when(client.listDirectory("blogs/Building Production AI Agents with Spring AI")).thenReturn(List.of(
                Map.of("name", "meta.yaml", "path", "blogs/Building Production AI Agents with Spring AI/meta.yaml", "type", "file"),
                Map.of("name", "blog.md", "path", "blogs/Building Production AI Agents with Spring AI/blog.md", "type", "file")
        ));
        doReturn("title: Building Production AI Agents with Spring AI\ntags: [Spring AI]")
                .when(client).getFileContent("blogs/Building Production AI Agents with Spring AI/meta.yaml");
        doReturn("# Spring AI Agents Guide")
                .when(client).getFileContent("blogs/Building Production AI Agents with Spring AI/blog.md");

        // Contact (flat file layout still supported)
        when(client.listDirectory("contact")).thenReturn(List.of(
                Map.of("name", "linkedin.md", "path", "contact/linkedin.md", "type", "file")
        ));
        doReturn("LinkedIn: https://linkedin.com/in/pranit")
                .when(client).getFileContent("contact/linkedin.md");

        final Class<?> helperClass = Class.forName("com.pranit.praya.source.tool.PortfolioContentHelper");
        final Constructor<?> helperCtor = helperClass.getDeclaredConstructor(GitHubApiClient.class);
        helperCtor.setAccessible(true);
        final Object helper = helperCtor.newInstance(client);

        final ProjectTools projectTools = ProjectTools.class.getDeclaredConstructor(helperClass).newInstance(helper);
        final BlogTools blogTools = BlogTools.class.getDeclaredConstructor(helperClass).newInstance(helper);
        final ContactTools contactTools = ContactTools.class.getDeclaredConstructor(helperClass).newInstance(helper);

        // Zero speculative 404 calls on overview; only clean names returned (no internal paths/types)
        assertThat(projectTools.projectsOverview())
                .contains("praya-ai")
                .contains("notes-app")
                .doesNotContain("path")
                .doesNotContain("type")
                .doesNotContain("projects/");
        assertThat(projectTools.projectByName("Praya AI"))
                .contains("title: Praya AI")
                .contains("Built with Java and Spring Boot");
        assertThat(projectTools.projectsByLanguage("Java"))
                .contains("praya-ai")
                .doesNotContain("notes-app");
        assertThat(projectTools.projectByName("missing-project")).contains("No project found");

        assertThat(blogTools.blogsOverview())
                .contains("Building Production AI Agents with Spring AI")
                .doesNotContain("path")
                .doesNotContain("type")
                .doesNotContain("blogs/");
        assertThat(blogTools.blogByName("AI Agents"))
                .contains("tags: [Spring AI]")
                .contains("# Spring AI Agents Guide");

        assertThat(contactTools.contactOverview())
                .contains("linkedin")
                .doesNotContain("path")
                .doesNotContain("type")
                .doesNotContain("contact/");
        assertThat(contactTools.contactByName("linkedin")).contains("https://linkedin.com/in/pranit");

        // Verify in-memory cache reused directory and file reads across overview + lookup + keyword search
        verify(client, times(1)).listDirectory("projects");
        verify(client, times(1)).listDirectory("projects/praya-ai");
        verify(client, times(1)).getFileContent("projects/praya-ai/meta.yaml");
        verify(client, times(1)).getFileContent("projects/praya-ai/project.md");
    }
}
