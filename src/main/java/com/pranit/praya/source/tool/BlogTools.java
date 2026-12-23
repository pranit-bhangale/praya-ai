package com.pranit.praya.source.tool;

import com.pranit.praya.shared.ai.AiTool;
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
    private static final List<String> OVERVIEW_CANDIDATES = List.of(
            "blogs/overview.md",
            "blogs/index.md",
            "blogs.json",
            "blogs.md"
    );

    private final PortfolioContentHelper contentHelper;

    public BlogTools(final PortfolioContentHelper contentHelper) {
        this.contentHelper = Objects.requireNonNull(contentHelper, "contentHelper must not be null");
    }

    @Tool(
            name = "blogs_overview",
            description = "Returns an overview and list of all available blog posts."
    )
    public String blogsOverview() {
        return contentHelper.overview(DIRECTORY, OVERVIEW_CANDIDATES, "blogs");
    }

    @Tool(
            name = "blog_by_name",
            description = "Fetches the full content of a specific blog post by its title, name, or slug (for example 'spring-boot')."
    )
    public String blogByName(
            @ToolParam(description = "Title, name, or slug of the blog post to read.") final String name
    ) {
        return contentHelper.findByName(DIRECTORY, name, "blog");
    }
}
