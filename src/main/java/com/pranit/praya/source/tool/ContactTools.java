package com.pranit.praya.source.tool;

import com.pranit.praya.shared.ai.AiTool;
import com.pranit.praya.shared.ai.ToolDisplayName;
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
    private static final List<String> OVERVIEW_CANDIDATES = List.of("overview.md", "index.md");

    private final PortfolioContentHelper contentHelper;

    public ContactTools(final PortfolioContentHelper contentHelper) {
        this.contentHelper = Objects.requireNonNull(contentHelper, "contentHelper must not be null");
    }

    @Tool(
            name = "contact_overview",
            description = """
                    Return an overview of Pranit's public contact details, email, availability, and social links.

                    Use when:
                    - The user asks how to contact, reach, message, or connect with Pranit in general.
                    - You need to discover which contact channels or social links are available.

                    Do NOT use when:
                    - The user asks specifically for one named channel such as LinkedIn, GitHub, or email (search for and use the specific contact channel tool instead).

                    Behavior:
                    - Returns the contact overview file if available, or a JSON list of contact channel entries.
                    - Returns an unavailable or empty message if no contact info exists; never guess emails, handles, or URLs.
                    """
    )
    @ToolDisplayName("Contact details")
    public String contactOverview() {
        return contentHelper.overview(DIRECTORY, OVERVIEW_CANDIDATES, "contact");
    }

    @Tool(
            name = "contact_by_name",
            description = """
                    Fetch contact details for one specific platform or communication channel for Pranit.

                    Use when:
                    - The user asks for a specific contact channel such as "github", "linkedin", or "email".

                    Do NOT use when:
                    - The user wants all available contact details or asks generally how to reach Pranit (search for and use the contact overview tool instead).

                    Behavior:
                    - Performs an exact slug match first, then a partial match against contact files.
                    - Returns a "No contact found" or "Unable to fetch" message when unavailable; never invent handles, links, or email addresses.
                    """
    )
    @ToolDisplayName("Contact channel details")
    public String contactByName(
            @ToolParam(description = "Contact channel or platform name (for example 'linkedin', 'github', 'email').") final String name
    ) {
        return contentHelper.findByName(DIRECTORY, name, "contact");
    }
}
