package io.github.ojb456.mcp.internal;

import java.util.ArrayList;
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
import io.modelcontextprotocol.modern.McpSchema;
import io.modelcontextprotocol.modern.McpSchema.DiscoverResult;
import io.modelcontextprotocol.modern.McpSchema.ListToolsResult;
import io.modelcontextprotocol.modern.McpSchema.ListResourcesResult;
import io.modelcontextprotocol.modern.McpSchema.ListResourceTemplatesResult;
import io.modelcontextprotocol.modern.McpSchema.ListPromptsResult;
import io.modelcontextprotocol.modern.client.McpClient;
import io.modelcontextprotocol.modern.client.McpSyncClient;
import io.modelcontextprotocol.modern.client.transport.HttpClientMcpTransport;
import io.modelcontextprotocol.modern.client.transport.McpClientTransport;
import io.modelcontextprotocol.modern.client.transport.McpHttpRequestCustomizer;
import io.modelcontextprotocol.modern.client.transport.StdioMcpClientTransport;
import io.modelcontextprotocol.client.transport.ServerParameters;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** SDK adapter for the explicitly selected stateless 2026-07-28 protocol generation. */
final class ModernProtocolAdapter implements ProtocolAdapter {
    private static final Logger LOGGER = LoggerFactory.getLogger(ModernProtocolAdapter.class);
    private final McpConfiguration.Server server;
    private final McpExecutionPolicy policy;
    private final McpClientTransport transport;
    private final McpSyncClient client;
    private final McpServerInfo serverInfo;
    private final AtomicBoolean closed = new AtomicBoolean();

    ModernProtocolAdapter(McpConfiguration.Server server, McpExecutionPolicy policy) {
        this.server = server;
        this.policy = policy;
        this.transport = createTransport(server);
        try {
            this.client = McpClient.sync(transport)
                    .roundTimeout(server.requestTimeout())
                    .callTimeout(server.requestTimeout())
                    .clientInfo(McpSchema.Implementation.builder("generic-mcp-client-java", "1.0.0").build())
                    .progress(progress -> {
                        LOGGER.atDebug().addKeyValue("server_id", server.id()).log("MCP progress notification received");
                    })
                    .build();
            DiscoverResult discovered = this.client.discover();
            Map<String, Object> meta = AdapterSupport.map(discovered.meta());
            Map<String, Object> serverInfoMap = AdapterSupport.nullableObject(meta.get("io.modelcontextprotocol/serverInfo"));
            this.serverInfo = new McpServerInfo(server.id(), server.protocolProfile().name(), "2026-07-28",
                    AdapterSupport.text(serverInfoMap, "name"), AdapterSupport.text(serverInfoMap, "version"),
                    discovered.instructions(), AdapterSupport.map(discovered.capabilities()), meta);
            if (!discovered.supportedVersions().contains("2026-07-28")) {
                throw new IllegalStateException("Server discovery did not advertise protocol version 2026-07-28");
            }
        } catch (RuntimeException failure) {
            closeTransport();
            throw failure;
        }
    }

    private static McpClientTransport createTransport(McpConfiguration.Server server) {
        return switch (server.transportType()) {
            case STDIO -> {
                ServerParameters parameters = ServerParameters.builder(server.command()).args(server.args()).env(server.environment()).build();
                yield StdioMcpClientTransport.builder(parameters)
                        .shutdownTimeout(java.time.Duration.ofSeconds(5))
                        .stderrConsumer(line -> LOGGER.atDebug().addKeyValue("server_id", server.id())
                                .log("MCP server emitted stderr output (content omitted)"))
                        .start();
            }
            case STREAMABLE_HTTP -> {
                HttpClientMcpTransport.Builder builder = HttpClientMcpTransport.builder(server.endpoint()).connectTimeout(server.connectTimeout());
                if (!server.headers().isEmpty()) {
                    builder.requestCustomizer(McpHttpRequestCustomizer.fromSync((request, headers, context) ->
                            server.headers().forEach(headers::set)));
                }
                yield builder.build();
            }
            case LEGACY_SSE -> throw new IllegalArgumentException("The modern protocol uses Streamable HTTP or STDIO");
        };
    }

    @Override public McpServerInfo serverInfo() { return serverInfo; }
    @Override public List<McpTool> listTools() {
        List<McpTool> tools = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            ListToolsResult page = cursor == null ? client.tools().list() : client.tools().cursor(cursor).list();
            page.tools().forEach(tool -> tools.add(AdapterSupport.tool(tool)));
            cursor = page.nextCursor();
            if (++pages > 100) throw new IllegalStateException("Tool listing exceeded 100 pages");
        } while (cursor != null);
        return List.copyOf(tools);
    }
    @Override public McpResult callTool(String name, Map<String, Object> arguments) {
        return new McpResult(AdapterSupport.map(client.tool(name).arguments(arguments).call()));
    }
    @Override public List<McpResource> listResources() {
        List<McpResource> resources = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            ListResourcesResult page = cursor == null ? client.resources().list() : client.resources().cursor(cursor).list();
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
            ListResourceTemplatesResult page = cursor == null ? client.resourceTemplates().list() : client.resourceTemplates().cursor(cursor).list();
            page.resourceTemplates().forEach(template -> templates.add(AdapterSupport.resourceTemplate(template)));
            cursor = page.nextCursor();
            if (++pages > 100) throw new IllegalStateException("Resource template listing exceeded 100 pages");
        } while (cursor != null);
        return List.copyOf(templates);
    }
    @Override public McpResult readResource(String uri) { return new McpResult(AdapterSupport.map(client.resource(uri).read())); }
    @Override public List<McpPrompt> listPrompts() {
        List<McpPrompt> prompts = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            ListPromptsResult page = cursor == null ? client.prompts().list() : client.prompts().cursor(cursor).list();
            page.prompts().forEach(prompt -> prompts.add(AdapterSupport.prompt(prompt)));
            cursor = page.nextCursor();
            if (++pages > 100) throw new IllegalStateException("Prompt listing exceeded 100 pages");
        } while (cursor != null);
        return List.copyOf(prompts);
    }
    @Override public McpResult getPrompt(String name, Map<String, String> arguments) {
        return new McpResult(AdapterSupport.map(client.prompt(name).arguments(arguments).get()));
    }
    @Override public McpServerInfo healthCheck() {
        DiscoverResult result = McpClient.sync(transport).roundTimeout(server.requestTimeout())
                .callTimeout(server.requestTimeout()).build().discover();
        if (!result.supportedVersions().contains("2026-07-28")) {
            throw new IllegalStateException("Server no longer advertises protocol version 2026-07-28");
        }
        return serverInfo;
    }
    @Override public void authorize(String name, Map<String, Object> arguments) { policy.authorize(server.id(), name, arguments); }
    @Override public void close() { if (closed.compareAndSet(false, true)) closeTransport(); }
    private void closeTransport() {
        if (transport instanceof StdioMcpClientTransport stdio) stdio.close();
    }
}
