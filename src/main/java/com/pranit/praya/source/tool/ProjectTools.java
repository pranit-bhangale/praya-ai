package com.pranit.praya.source.tool;

import com.pranit.praya.shared.ai.AiTool;
import com.pranit.praya.shared.ai.ToolDisplayName;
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
    private static final List<String> OVERVIEW_CANDIDATES = List.of("overview.md", "index.md");

    private final PortfolioContentHelper contentHelper;

    public ProjectTools(final PortfolioContentHelper contentHelper) {
        this.contentHelper = Objects.requireNonNull(contentHelper, "contentHelper must not be null");
    }

    @Tool(
            name = "projects_overview",
            description = """
                    Return an overview and catalog of all software projects built by Pranit.

                    Use when:
                    - The user asks what projects Pranit has built, wants a portfolio project list, or asks for an overview of his work.
                    - You need to discover valid project names or slugs before looking up a specific project.

                    Do NOT use when:
                    - The user asks for full details of one named project (search for and use the specific project details tool instead).
                    - The user asks to filter projects by a specific language, framework, or technology (search for and use the projects-by-technology tool instead).

                    Behavior:
                    - Returns the overview file if available, or a JSON list of project entries.
                    - Returns an unavailable or empty message if no projects are found; never invent project names or details.
                    """
    )
    @ToolDisplayName("Projects overview")
    public String projectsOverview() {
        return contentHelper.overview(DIRECTORY, OVERVIEW_CANDIDATES, "projects");
    }

    @Tool(
            name = "project_by_name",
            description = """
                    Fetch detailed information for one specific project built by Pranit.

                    Use when:
                    - The user asks about a specific project by name, title, or slug (for example "praya-ai").
                    - The user wants architecture, features, design, or implementation details for one named project.

                    Do NOT use when:
                    - The user wants a list of all projects (search for and use the projects overview tool instead).
                    - The user wants to search or filter projects by programming language or framework (search for and use the projects-by-technology tool instead).

                    Behavior:
                    - Performs an exact slug match first, then a partial match against project files.
                    - Returns a "No project found" or "Unable to fetch" message when unavailable; do not fabricate missing details.
                    """
    )
    @ToolDisplayName("Project details")
    public String projectByName(
            @ToolParam(description = "Exact or partial name, title, or slug of the project to look up (for example 'praya-ai').") final String name
    ) {
        return contentHelper.findByName(DIRECTORY, name, "project");
    }

    @Tool(
            name = "projects_by_language",
            description = """
                    Find Pranit's projects built with a specific programming language, framework, or technology.

                    Use when:
                    - The user asks which projects use a technology (for example "Java", "Spring Boot", "TypeScript", "Python").
                    - The user asks about Pranit's project work in a particular technical stack.

                    Do NOT use when:
                    - The user asks for all projects without a technology filter (search for and use the projects overview tool instead).
                    - The user asks for details of one specific named project (search for and use the specific project details tool instead).

                    Behavior:
                    - Searches project filenames and file contents case-insensitively.
                    - Returns a "No projects found" message if nothing matches; never assume a technology is used without tool evidence.
                    """
    )
    @ToolDisplayName("Projects by technology")
    public String projectsByLanguage(
            @ToolParam(description = "Programming language, framework, or technology keyword to filter projects by (for example 'Java', 'Spring Boot').") final String language
    ) {
        return contentHelper.findByKeyword(DIRECTORY, language, "projects", "language");
    }
}
