package com.pranit.praya.client;

import com.pranit.praya.client.api.ApiClient;
import com.pranit.praya.client.internal.config.GitHubConstant;
import com.pranit.praya.client.internal.config.GitHubProperties;
import com.pranit.praya.client.internal.service.GitHubApiClientImpl;
import com.pranit.praya.client.internal.service.RestApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitHubApiClientImplTest {

    @Test
    void getRepoTreeCallsRecursiveMainBranchEndpointWithOptionalToken() {
        final Fixture fixture = createFixture(configuredProperties("ghp_testtoken"));
        fixture.server().expect(requestTo(
                        "https://api.github.com/repos/pranit-bhangale/portfolio-data/git/trees/main?recursive=1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.ACCEPT, GitHubConstant.MEDIA_TYPE_JSON))
                .andExpect(header(GitHubConstant.HEADER_API_VERSION, GitHubConstant.DEFAULT_API_VERSION))
                .andExpect(header(HttpHeaders.USER_AGENT, GitHubConstant.DEFAULT_USER_AGENT))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer ghp_testtoken"))
                .andRespond(withSuccess("{\"tree\":[{\"path\":\"blogs\",\"type\":\"tree\"}]}", MediaType.APPLICATION_JSON));

        final Map<String, Object> tree = fixture.client().getRepoTree();
        assertThat(tree).containsKey("tree");
        fixture.server().verify();
    }

    private static Fixture createFixture(final GitHubProperties properties) {
        final RestClient.Builder builder = RestClient.builder();
        final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        final RestClient restClient = builder
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
        final ApiClient apiClient = new RestApiClient(restClient);
        return new Fixture(new GitHubApiClientImpl(apiClient, properties), server);
    }

    private static GitHubProperties configuredProperties(final String accessToken) {
        return GitHubProperties.builder()
                .baseUrl(GitHubConstant.DEFAULT_BASE_URL)
                .apiVersion(GitHubConstant.DEFAULT_API_VERSION)
                .userAgent(GitHubConstant.DEFAULT_USER_AGENT)
                .owner(GitHubConstant.DEFAULT_OWNER)
                .repo(GitHubConstant.DEFAULT_REPO)
                .branch(GitHubConstant.DEFAULT_BRANCH)
                .accessToken(accessToken)
                .build();
    }

    @Test
    void listDirectoryFetchesRootAndSubdirectoriesWithoutAuthHeader() {
        final Fixture fixture = createFixture(configuredProperties(""));
        fixture.server().expect(requestTo(
                        "https://api.github.com/repos/pranit-bhangale/portfolio-data/contents?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.ACCEPT, GitHubConstant.MEDIA_TYPE_JSON))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andRespond(withSuccess("[{\"name\":\"blogs\",\"type\":\"dir\"},{\"name\":\"resume\",\"type\":\"dir\"}]",
                        MediaType.APPLICATION_JSON));

        final List<Map<String, Object>> root = fixture.client().listDirectory("");
        assertThat(root).hasSize(2);

        fixture.server().reset();
        fixture.server().expect(requestTo(
                        "https://api.github.com/repos/pranit-bhangale/portfolio-data/contents/blogs?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"name\":\"spring-boot.md\",\"type\":\"file\"}]",
                        MediaType.APPLICATION_JSON));

        final List<Map<String, Object>> blogs = fixture.client().listDirectory("/blogs/");
        assertThat(blogs).hasSize(1);
        assertThat(blogs.getFirst()).containsEntry("name", "spring-boot.md");
        fixture.server().verify();
    }

    @Test
    void getFileContentRequestsRawMediaTypeAndRefBranch() {
        final Fixture fixture = createFixture(configuredProperties(""));
        fixture.server().expect(requestTo(
                        "https://api.github.com/repos/pranit-bhangale/portfolio-data/contents/resume/profile.md?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.ACCEPT, GitHubConstant.MEDIA_TYPE_RAW))
                .andRespond(withSuccess("# Pranit Bhangale", MediaType.TEXT_PLAIN));

        assertThat(fixture.client().getFileContent("/resume/profile.md")).isEqualTo("# Pranit Bhangale");
        fixture.server().verify();
    }

    @Test
    void getRepositoryCallsConfiguredRepoOnly() {
        final Fixture fixture = createFixture(configuredProperties(""));
        fixture.server().expect(requestTo("https://api.github.com/repos/pranit-bhangale/portfolio-data"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.ACCEPT, GitHubConstant.MEDIA_TYPE_JSON))
                .andRespond(withSuccess("{\"name\":\"portfolio-data\"}", MediaType.APPLICATION_JSON));

        assertThat(fixture.client().getRepository()).containsEntry("name", "portfolio-data");
        fixture.server().verify();
    }

    @Test
    void rejectsUnconfiguredRepoAndInvalidPaths() {
        final GitHubProperties unconfigured = GitHubProperties.builder().owner("").repo("").build();
        final Fixture unconfiguredFixture = createFixture(unconfigured);
        assertThatThrownBy(() -> unconfiguredFixture.client().getRepoTree())
                .isInstanceOf(IllegalStateException.class);

        final Fixture fixture = createFixture(configuredProperties(""));
        assertThatThrownBy(() -> fixture.client().getFileContent("  "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fixture.client().getFileContent("../secret.txt"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fixture.client().listDirectory("../other"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private record Fixture(GitHubApiClientImpl client, MockRestServiceServer server) {
    }
}
