package com.pranit.praya.shared.ai;

/**
 * Marker interface for Spring beans that expose Spring AI {@code @Tool}-annotated methods.
 * Any module may implement this interface so its tools are automatically discovered and
 * registered with the central {@code AiToolRegistry} without depending on {@code ai} internals.
 */
public interface AiTool {
}
