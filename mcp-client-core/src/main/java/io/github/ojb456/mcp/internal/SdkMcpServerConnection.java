package io.github.ojb456.mcp.internal;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.ojb456.mcp.api.McpPrompt;
import io.github.ojb456.mcp.api.McpResource;
import io.github.ojb456.mcp.api.McpResourceTemplate;
import io.github.ojb456.mcp.api.McpResult;
import io.github.ojb456.mcp.api.McpServerConnection;
import io.github.ojb456.mcp.api.McpServerInfo;
import io.github.ojb456.mcp.api.McpTool;
import io.github.ojb456.mcp.config.McpConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Adapter-backed public connection object. */
public final class SdkMcpServerConnection implements McpServerConnection {
    private static final Logger LOGGER = LoggerFactory.getLogger(SdkMcpServerConnection.class);
    private final McpConfiguration.Server server;
    private final ProtocolAdapter adapter;
    private final AtomicBoolean closed = new AtomicBoolean();

    SdkMcpServerConnection(McpConfiguration.Server server, ProtocolAdapter adapter) {
        this.server = server;
        this.adapter = adapter;
    }

    @Override public String serverId() { return server.id(); }
    @Override public McpServerInfo serverInfo() { ensureOpen(); return adapter.serverInfo(); }
    @Override public List<McpTool> listTools() { ensureOpen(); return adapter.listTools(); }
    @Override public McpTool inspectTool(String name) {
        return listTools().stream().filter(tool -> tool.name().equals(name)).findFirst()
                .orElseThrow(() -> new McpOperationException("Server '" + server.id() + "' does not expose tool '" + name + "'"));
    }
    @Override public McpResult callTool(String name, Map<String, Object> arguments) {
        ensureOpen();
        Map<String, Object> safeArguments = arguments == null ? Map.of() : java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(arguments));
        long started = System.nanoTime();
        String requestId = java.util.UUID.randomUUID().toString();
        try {
            adapter.authorize(name, safeArguments);
            McpResult result = adapter.callTool(name, safeArguments);
            LOGGER.atInfo().addKeyValue("server_id", server.id()).addKeyValue("operation", "tools/call")
                    .addKeyValue("tool_name", name).addKeyValue("request_id", requestId)
                    .addKeyValue("duration_ms", elapsedMillis(started)).addKeyValue("is_error", result.isError())
                    .log("MCP tool call completed");
            return result;
        } catch (RuntimeException failure) {
            LOGGER.atWarn().addKeyValue("server_id", server.id()).addKeyValue("operation", "tools/call")
                    .addKeyValue("tool_name", name).addKeyValue("request_id", requestId)
                    .addKeyValue("duration_ms", elapsedMillis(started)).log("MCP tool call failed");
            throw failure;
        }
    }
    @Override public List<McpResource> listResources() { ensureOpen(); return adapter.listResources(); }
    @Override public List<McpResourceTemplate> listResourceTemplates() { ensureOpen(); return adapter.listResourceTemplates(); }
    @Override public McpResult readResource(String uri) { ensureOpen(); return adapter.readResource(uri); }
    @Override public List<McpPrompt> listPrompts() { ensureOpen(); return adapter.listPrompts(); }
    @Override public McpResult getPrompt(String name, Map<String, String> arguments) { ensureOpen(); return adapter.getPrompt(name, arguments == null ? Map.of() : Map.copyOf(arguments)); }
    @Override public McpServerInfo healthCheck() { ensureOpen(); return adapter.healthCheck(); }
    @Override public CompletableFuture<List<McpTool>> listToolsAsync() { return CompletableFuture.supplyAsync(this::listTools); }
    @Override public CompletableFuture<McpResult> callToolAsync(String name, Map<String, Object> arguments) { return CompletableFuture.supplyAsync(() -> callTool(name, arguments)); }
    @Override public CompletableFuture<McpResult> readResourceAsync(String uri) { return CompletableFuture.supplyAsync(() -> readResource(uri)); }
    @Override public CompletableFuture<McpResult> getPromptAsync(String name, Map<String, String> arguments) { return CompletableFuture.supplyAsync(() -> getPrompt(name, arguments)); }
    @Override public void close() { if (closed.compareAndSet(false, true)) adapter.close(); }

    private void ensureOpen() { if (closed.get()) throw new IllegalStateException("MCP server connection is closed: " + server.id()); }
    private static long elapsedMillis(long started) { return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started); }
}
