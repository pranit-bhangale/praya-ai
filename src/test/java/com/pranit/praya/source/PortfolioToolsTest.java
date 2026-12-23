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
import static org.mockito.Mockito.mock;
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
    void featureToolsQueryProjectsBlogsAndContactGracefully() throws Exception {
        final GitHubApiClient client = mock(GitHubApiClient.class);
        when(client.getFileContent(anyString()))
                .thenThrow(new ExternalApiException(HttpStatus.NOT_FOUND, "not found", null));

        // Projects
        when(client.listDirectory("projects")).thenReturn(List.of(
                Map.of("name", "praya-ai.md", "path", "projects/praya-ai.md", "type", "file"),
                Map.of("name", "notes-app.md", "path", "projects/notes-app.md", "type", "file")
        ));
        when(client.getFileContent("projects/praya-ai.md")).thenReturn("# Praya AI\nBuilt with Java and Spring Boot");
        when(client.getFileContent("projects/notes-app.md")).thenReturn("# Notes App\nBuilt with TypeScript");

        // Blogs
        when(client.listDirectory("blogs")).thenReturn(List.of(
                Map.of("name", "spring-boot.md", "path", "blogs/spring-boot.md", "type", "file")
        ));
        when(client.getFileContent("blogs/spring-boot.md")).thenReturn("# Spring Boot Tips");

        // Contact
        when(client.listDirectory("contact")).thenReturn(List.of(
                Map.of("name", "linkedin.md", "path", "contact/linkedin.md", "type", "file")
        ));
        when(client.getFileContent("contact/linkedin.md")).thenReturn("LinkedIn: https://linkedin.com/in/pranit");

        final Class<?> helperClass = Class.forName("com.pranit.praya.source.tool.PortfolioContentHelper");
        final Constructor<?> helperCtor = helperClass.getDeclaredConstructor(GitHubApiClient.class);
        helperCtor.setAccessible(true);
        final Object helper = helperCtor.newInstance(client);

        final ProjectTools projectTools = ProjectTools.class.getDeclaredConstructor(helperClass).newInstance(helper);
        final BlogTools blogTools = BlogTools.class.getDeclaredConstructor(helperClass).newInstance(helper);
        final ContactTools contactTools = ContactTools.class.getDeclaredConstructor(helperClass).newInstance(helper);

        assertThat(projectTools.projectsOverview()).contains("praya-ai.md").contains("notes-app.md");
        assertThat(projectTools.projectByName("Praya AI")).contains("Built with Java and Spring Boot");
        assertThat(projectTools.projectsByLanguage("Java")).contains("praya-ai").doesNotContain("notes-app");
        assertThat(projectTools.projectByName("missing-project")).contains("No project found");

        assertThat(blogTools.blogsOverview()).contains("spring-boot.md");
        assertThat(blogTools.blogByName("Spring Boot")).isEqualTo("# Spring Boot Tips");

        assertThat(contactTools.contactOverview()).contains("linkedin.md");
        assertThat(contactTools.contactByName("linkedin")).contains("https://linkedin.com/in/pranit");
    }
}
