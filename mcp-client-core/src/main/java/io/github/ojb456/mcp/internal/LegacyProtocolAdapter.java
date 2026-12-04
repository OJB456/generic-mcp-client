package io.github.ojb456.mcp.internal;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.ojb456.mcp.api.McpExecutionPolicy;
import io.github.ojb456.mcp.api.McpPrompt;
import io.github.ojb456.mcp.api.McpResource;
import io.github.ojb456.mcp.api.McpResourceTemplate;
import io.github.ojb456.mcp.api.McpResult;
import io.github.ojb456.mcp.api.McpServerInfo;
import io.github.ojb456.mcp.api.McpTool;
import io.github.ojb456.mcp.config.McpConfiguration;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.GetPromptRequest;
import io.modelcontextprotocol.spec.McpSchema.ReadResourceRequest;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.ListToolsResult;
import io.modelcontextprotocol.spec.McpSchema.ListResourcesResult;
import io.modelcontextprotocol.spec.McpSchema.ListResourceTemplatesResult;
import io.modelcontextprotocol.spec.McpSchema.ListPromptsResult;
import io.modelcontextprotocol.spec.McpSchema.InitializeResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

/** SDK adapter for the negotiated, session-based 2025-11-25 protocol generation. */
final class LegacyProtocolAdapter implements ProtocolAdapter {
    private static final Logger LOGGER = LoggerFactory.getLogger(LegacyProtocolAdapter.class);
    private final McpConfiguration.Server server;
    private final McpExecutionPolicy policy;
    private final io.modelcontextprotocol.spec.McpClientTransport transport;
    private final McpSyncClient client;
    private final McpServerInfo serverInfo;
    private final AtomicBoolean closed = new AtomicBoolean();

    LegacyProtocolAdapter(McpConfiguration.Server server, McpExecutionPolicy policy) {
        this.server = server;
        this.policy = policy;
        this.transport = createTransport(server);
        try {
            this.client = McpClient.sync(transport)
                    .clientInfo(new Implementation("generic-mcp-client-java", "1.0.0"))
                    .requestTimeout(server.requestTimeout())
                    .initializationTimeout(server.requestTimeout())
                    .progressConsumer(progress -> LOGGER.atDebug().addKeyValue("server_id", server.id())
                            .addKeyValue("operation_token", progress.progressToken()).log("MCP progress notification received"))
                    .build();
            InitializeResult initialized = this.client.initialize();
            if (!List.of("2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05").contains(initialized.protocolVersion())) {
                throw new IllegalStateException("Legacy profile negotiated unsupported version " + initialized.protocolVersion());
            }
            this.serverInfo = new McpServerInfo(server.id(), server.protocolProfile().name(), initialized.protocolVersion(),
                    initialized.serverInfo().name(), initialized.serverInfo().version(), initialized.instructions(),
                    AdapterSupport.map(initialized.capabilities()), AdapterSupport.map(initialized.meta()));
        } catch (RuntimeException failure) {
            closeTransport();
            throw failure;
        }
    }

    private static io.modelcontextprotocol.spec.McpClientTransport createTransport(McpConfiguration.Server server) {
        return switch (server.transportType()) {
            case STDIO -> {
                ServerParameters parameters = ServerParameters.builder(server.command()).args(server.args()).env(server.environment()).build();
                yield new StdioClientTransport(parameters, io.modelcontextprotocol.json.McpJsonDefaults.getMapper());
            }
            case STREAMABLE_HTTP -> {
                var builder = HttpClientStreamableHttpTransport.builder(server.endpoint()).connectTimeout(server.connectTimeout());
                builder.addHttpRequestCustomizer((request, method, endpoint, body, context) -> addHeaders(request, server.headers()));
                yield builder.build();
            }
            case LEGACY_SSE -> {
                var builder = HttpClientSseClientTransport.builder(server.endpoint()).connectTimeout(server.connectTimeout());
                builder.addHttpRequestCustomizer((request, method, endpoint, body, context) -> addHeaders(request, server.headers()));
                yield builder.build();
            }
        };
    }

    private static void addHeaders(java.net.http.HttpRequest.Builder request, Map<String, String> headers) {
        headers.forEach(request::header);
    }

    @Override public McpServerInfo serverInfo() { return serverInfo; }
    @Override public List<McpTool> listTools() {
        List<McpTool> tools = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            ListToolsResult page = cursor == null ? client.listTools() : client.listTools(cursor);
            page.tools().forEach(tool -> tools.add(AdapterSupport.tool(tool)));
            cursor = page.nextCursor();
            if (++pages > 100) throw new IllegalStateException("Tool listing exceeded 100 pages");
        } while (cursor != null);
        return List.copyOf(tools);
    }
    @Override public McpResult callTool(String name, Map<String, Object> arguments) {
        return new McpResult(AdapterSupport.map(client.callTool(CallToolRequest.builder(name).arguments(arguments).build())));
    }
    @Override public List<McpResource> listResources() {
        List<McpResource> resources = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            ListResourcesResult page = cursor == null ? client.listResources() : client.listResources(cursor);
            page.resources().forEach(resource -> resources.add(AdapterSupport.resource(resource)));
            cursor = page.nextCursor();
            if (++pages > 100) throw new IllegalStateException("Resource listing exceeded 100 pages");
        } while (cursor != null);
        return List.copyOf(resources);
    }
    @Override public List<McpResourceTemplate> listResourceTemplates() {
        List<McpResourceTemplate> templates = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            ListResourceTemplatesResult page = cursor == null ? client.listResourceTemplates() : client.listResourceTemplates(cursor);
            page.resourceTemplates().forEach(template -> templates.add(AdapterSupport.resourceTemplate(template)));
            cursor = page.nextCursor();
            if (++pages > 100) throw new IllegalStateException("Resource template listing exceeded 100 pages");
        } while (cursor != null);
        return List.copyOf(templates);
    }
    @Override public McpResult readResource(String uri) {
        return new McpResult(AdapterSupport.map(client.readResource(ReadResourceRequest.builder(uri).build())));
    }
    @Override public List<McpPrompt> listPrompts() {
        List<McpPrompt> prompts = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            ListPromptsResult page = cursor == null ? client.listPrompts() : client.listPrompts(cursor);
            page.prompts().forEach(prompt -> prompts.add(AdapterSupport.prompt(prompt)));
            cursor = page.nextCursor();
            if (++pages > 100) throw new IllegalStateException("Prompt listing exceeded 100 pages");
        } while (cursor != null);
        return List.copyOf(prompts);
    }
    @Override public McpResult getPrompt(String name, Map<String, String> arguments) {
        Map<String, Object> promptArguments = new LinkedHashMap<>();
        promptArguments.putAll(arguments);
        return new McpResult(AdapterSupport.map(client.getPrompt(GetPromptRequest.builder(name).arguments(promptArguments).build())));
    }
    @Override public McpServerInfo healthCheck() {
        client.ping();
        return serverInfo;
    }
    @Override public void authorize(String name, Map<String, Object> arguments) { policy.authorize(server.id(), name, arguments); }
    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        try { client.closeGracefully(); }
        finally { closeTransport(); }
    }
    private void closeTransport() {
        if (transport instanceof StdioClientTransport stdio) {
            try { stdio.closeGracefully().block(Duration.ofSeconds(10)); }
            catch (RuntimeException ignored) { stdio.close(); }
        } else if (transport instanceof HttpClientStreamableHttpTransport http) {
            http.closeGracefully().block(Duration.ofSeconds(5));
        } else if (transport instanceof HttpClientSseClientTransport sse) {
            sse.closeGracefully().block(Duration.ofSeconds(5));
        }
    }
}
