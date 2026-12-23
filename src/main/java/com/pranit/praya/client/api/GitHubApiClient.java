package com.pranit.praya.client.api;

import java.util.List;
import java.util.Map;

/**
 * Thread-safe GitHub REST client scoped strictly to reading data from a single
 * configured public repository and branch (no commit endpoints).
 */
public interface GitHubApiClient {

    /**
     * Fetches metadata for the configured repository.
     */
    Map<String, Object> getRepository();

    /**
     * Fetches the recursive Git tree listing all directories and files for the configured branch.
     */
    Map<String, Object> getRepoTree();

    /**
     * Lists entries inside a directory (e.g. {@code blogs}, {@code resume}, or {@code ""} for root)
     * on the configured branch.
     */
    List<Map<String, Object>> listDirectory(String path);

    /**
     * Fetches the raw UTF-8 content of a file at {@code path} on the configured branch
     * using {@code application/vnd.github.raw+json} to avoid base64 overhead.
     */
    String getFileContent(String path);
}
