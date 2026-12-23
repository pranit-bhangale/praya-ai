package com.pranit.praya.client.internal.config;

import lombok.experimental.UtilityClass;

/**
 * Shared URL, header, query parameter, and default constants for the GitHub public repository client.
 */
@UtilityClass
public class GitHubConstant {

    public static final String DEFAULT_BASE_URL = "https://api.github.com";
    public static final String DEFAULT_API_VERSION = "2022-11-28";
    public static final String DEFAULT_USER_AGENT = "praya-ai";
    public static final String DEFAULT_OWNER = "pranit-bhangale";
    public static final String DEFAULT_REPO = "portfolio-data";
    public static final String DEFAULT_BRANCH = "main";

    // REST API paths
    public static final String REPO_PATH = "/repos/{owner}/{repo}";
    public static final String TREE_PATH = "/repos/{owner}/{repo}/git/trees/{branch}";
    public static final String CONTENTS_PATH = "/repos/{owner}/{repo}/contents";

    // Query parameters
    public static final String QUERY_PARAM_RECURSIVE = "recursive";
    public static final String QUERY_PARAM_RECURSIVE_VALUE = "1";
    public static final String QUERY_PARAM_REF = "ref";

    // Headers and auth
    public static final String HEADER_API_VERSION = "X-GitHub-Api-Version";
    public static final String HEADER_BEARER_PREFIX = "Bearer ";

    // Media types
    public static final String MEDIA_TYPE_JSON = "application/vnd.github+json";
    public static final String MEDIA_TYPE_RAW = "application/vnd.github.raw+json";
}
