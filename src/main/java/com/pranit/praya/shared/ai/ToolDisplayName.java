package com.pranit.praya.shared.ai;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Human-readable display name for a Spring AI {@code @Tool}-annotated method.
 * Used by backend observers (for example SSE events) without changing the
 * underlying tool/function name sent to the language model.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface ToolDisplayName {

    /**
     * Human-readable label shown to clients (for example {@code "Project details"}).
     */
    String value();
}
