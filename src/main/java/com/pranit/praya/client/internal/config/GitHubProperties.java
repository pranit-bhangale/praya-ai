package com.pranit.praya.client.internal.config;

import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties scoping {@link com.pranit.praya.client.api.GitHubApiClient}
 * to a single target public repository and branch.
 */
@Builder
@ConfigurationProperties("praya.github")
public record GitHubProperties(
        @DefaultValue(GitHubConstant.DEFAULT_BASE_URL) String baseUrl,
        @DefaultValue(GitHubConstant.DEFAULT_API_VERSION) String apiVersion,
        @DefaultValue(GitHubConstant.DEFAULT_USER_AGENT) String userAgent,
        @DefaultValue(GitHubConstant.DEFAULT_OWNER) String owner,
        @DefaultValue(GitHubConstant.DEFAULT_REPO) String repo,
        @DefaultValue(GitHubConstant.DEFAULT_BRANCH) String branch,
        @DefaultValue("") String accessToken
) {
    public GitHubProperties {
        baseUrl = baseUrl == null || baseUrl.isBlank() ? GitHubConstant.DEFAULT_BASE_URL : baseUrl.trim();
        apiVersion = apiVersion == null || apiVersion.isBlank() ? GitHubConstant.DEFAULT_API_VERSION : apiVersion.trim();
        userAgent = userAgent == null || userAgent.isBlank() ? GitHubConstant.DEFAULT_USER_AGENT : userAgent.trim();
        owner = owner == null ? "" : owner.trim();
        repo = repo == null ? "" : repo.trim();
        branch = branch == null || branch.isBlank() ? GitHubConstant.DEFAULT_BRANCH : branch.trim();
        accessToken = accessToken == null ? "" : accessToken.trim();
    }

    public boolean hasAccessToken() {
        return !accessToken.isBlank();
    }

    public void requireConfigured() {
        if (!isConfigured()) {
            throw new IllegalStateException(
                    "GitHub target repository is not configured. Set praya.github.owner and praya.github.repo.");
        }
    }

    public boolean isConfigured() {
        return !owner.isBlank() && !repo.isBlank();
    }
}
