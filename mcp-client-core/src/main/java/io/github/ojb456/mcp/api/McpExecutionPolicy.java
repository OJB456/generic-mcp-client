package io.github.ojb456.mcp.api;

import java.util.Map;

/** Application policy invoked before a tool call; the runtime denies calls unless a policy is supplied. */
@FunctionalInterface
public interface McpExecutionPolicy {
    void authorize(String serverId, String toolName, Map<String, Object> arguments);

    static McpExecutionPolicy allowAll() { return (serverId, toolName, arguments) -> { }; }

    static McpExecutionPolicy denyAll() {
        return (serverId, toolName, arguments) -> {
            throw new SecurityException("Tool execution has not been authorized for server '" + serverId + "'");
        };
    }
}
