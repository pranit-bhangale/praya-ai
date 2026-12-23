package com.pranit.praya.source.tool;

import com.pranit.praya.shared.ai.AiTool;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * Feature-specific AI tools for querying contact details and social links from the configured GitHub repository.
 */
@Component
public class ContactTools implements AiTool {

    private static final String DIRECTORY = "contact";
    private static final List<String> OVERVIEW_CANDIDATES = List.of(
            "contact/overview.md",
            "contact/index.md",
            "contact.json",
            "contact.md"
    );

    private final PortfolioContentHelper contentHelper;

    public ContactTools(final PortfolioContentHelper contentHelper) {
        this.contentHelper = Objects.requireNonNull(contentHelper, "contentHelper must not be null");
    }

    @Tool(
            name = "contact_overview",
            description = "Returns an overview of Pranit's contact details, email, availability, and social links."
    )
    public String contactOverview() {
        return contentHelper.overview(DIRECTORY, OVERVIEW_CANDIDATES, "contact");
    }

    @Tool(
            name = "contact_by_name",
            description = "Fetches contact information for a specific platform or channel (for example 'github', 'linkedin', 'email')."
    )
    public String contactByName(
            @ToolParam(description = "Contact channel or platform name (for example 'linkedin', 'github', 'email').") final String name
    ) {
        return contentHelper.findByName(DIRECTORY, name, "contact");
    }
}
