package io.github.ojb456.mcp.api;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** A live, independent connection to one configured MCP server. */
public interface McpServerConnection extends AutoCloseable {
    String serverId();
    McpServerInfo serverInfo();
    List<McpTool> listTools();
    McpTool inspectTool(String name);
    McpResult callTool(String name, Map<String, Object> arguments);
    List<McpResource> listResources();
    List<McpResourceTemplate> listResourceTemplates();
    McpResult readResource(String uri);
    List<McpPrompt> listPrompts();
    McpResult getPrompt(String name, Map<String, String> arguments);
    McpServerInfo healthCheck();
    CompletableFuture<List<McpTool>> listToolsAsync();
    CompletableFuture<McpResult> callToolAsync(String name, Map<String, Object> arguments);
    CompletableFuture<McpResult> readResourceAsync(String uri);
    CompletableFuture<McpResult> getPromptAsync(String name, Map<String, String> arguments);
    @Override void close();
}
