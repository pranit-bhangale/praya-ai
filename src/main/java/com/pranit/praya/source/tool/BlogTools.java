package com.pranit.praya.source.tool;

import com.pranit.praya.shared.ai.AiTool;
import com.pranit.praya.shared.ai.ToolDisplayName;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * Feature-specific AI tools for querying portfolio blog posts from the configured GitHub repository.
 */
@Component
public class BlogTools implements AiTool {

    private static final String DIRECTORY = "blogs";
    private static final List<String> OVERVIEW_CANDIDATES = List.of("overview.md", "index.md");

    private final PortfolioContentHelper contentHelper;

    public BlogTools(final PortfolioContentHelper contentHelper) {
        this.contentHelper = Objects.requireNonNull(contentHelper, "contentHelper must not be null");
    }

    @Tool(
            name = "blogs_overview",
            description = """
                    Return an overview and catalog of all available blog posts written by Pranit.

                    Use when:
                    - The user asks what blog posts or articles Pranit has written or wants a summary list of available blogs.
                    - You need to discover valid blog titles or slugs before reading a specific post.

                    Do NOT use when:
                    - The user asks to read or summarize one specific named blog post (search for and use the specific blog post tool instead).

                    Behavior:
                    - Returns the blog overview file if available, or a JSON list of blog entries.
                    - Returns an unavailable or empty message if no blog posts exist; never invent blog titles or topics.
                    """
    )
    @ToolDisplayName("Blog posts overview")
    public String blogsOverview() {
        return contentHelper.overview(DIRECTORY, OVERVIEW_CANDIDATES, "blogs");
    }

    @Tool(
            name = "blog_by_name",
            description = """
                    Fetch the full content of one specific blog post written by Pranit.

                    Use when:
                    - The user asks to read, explain, or summarize a specific blog post by title, name, or slug (for example "spring-boot").

                    Do NOT use when:
                    - The user wants a list of all available blog posts (search for and use the blog overview tool instead).

                    Behavior:
                    - Performs an exact slug match first, then a partial match against blog files.
                    - Returns a "No blog found" or "Unable to fetch" message when unavailable; never fabricate article content or links.
                    """
    )
    @ToolDisplayName("Blog post details")
    public String blogByName(
            @ToolParam(description = "Exact or partial title, name, or slug of the blog post to read (for example 'spring-boot').") final String name
    ) {
        return contentHelper.findByName(DIRECTORY, name, "blog");
    }
}
