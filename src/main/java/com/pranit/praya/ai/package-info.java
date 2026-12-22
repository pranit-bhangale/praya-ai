@ApplicationModule(
        displayName = "AI",
        allowedDependencies = {"shared", "sse::api", "guardrail::advisor", "guardrail::exception"}
)
package com.pranit.praya.ai;

import org.springframework.modulith.ApplicationModule;
