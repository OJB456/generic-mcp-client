package io.github.ojb456.mcp.internal;

/** Unmodified MCP operation failure with server and operation context. */
public final class McpOperationException extends RuntimeException {
    public McpOperationException(String message) { super(message); }
    public McpOperationException(String message, Throwable cause) { super(message, cause); }
}
