package com.pranit.praya.source.tool;

import com.pranit.praya.shared.ai.AiTool;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * Feature-specific AI tools for querying portfolio projects from the configured GitHub repository.
 */
@Component
public class ProjectTools implements AiTool {

    private static final String DIRECTORY = "projects";
    private static final List<String> OVERVIEW_CANDIDATES = List.of(
            "projects/overview.md",
            "projects/index.md",
            "projects.json",
            "projects.md"
    );

    private final PortfolioContentHelper contentHelper;

    public ProjectTools(final PortfolioContentHelper contentHelper) {
        this.contentHelper = Objects.requireNonNull(contentHelper, "contentHelper must not be null");
    }

    @Tool(
            name = "projects_overview",
            description = "Returns an overview and list of Pranit's software projects."
    )
    public String projectsOverview() {
        return contentHelper.overview(DIRECTORY, OVERVIEW_CANDIDATES, "projects");
    }

    @Tool(
            name = "project_by_name",
            description = "Fetches detailed information for a specific project by its name or slug (for example 'praya-ai')."
    )
    public String projectByName(
            @ToolParam(description = "Name or slug of the project to look up.") final String name
    ) {
        return contentHelper.findByName(DIRECTORY, name, "project");
    }

    @Tool(
            name = "projects_by_language",
            description = "Finds projects built with a specific programming language or technology (for example 'Java', 'Spring Boot', 'TypeScript')."
    )
    public String projectsByLanguage(
            @ToolParam(description = "Programming language or technology to filter projects by.") final String language
    ) {
        return contentHelper.findByKeyword(DIRECTORY, language, "projects", "language");
    }
}
