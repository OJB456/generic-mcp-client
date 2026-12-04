package io.github.ojb456.mcp.integration;

import java.util.List;
import java.util.Map;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.modern.server.McpSyncResponse;
import io.modelcontextprotocol.modern.server.feature.McpSyncTool;
import io.modelcontextprotocol.modern.server.feature.McpSyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.ToolsFeature;
import io.modelcontextprotocol.modern.server.feature.ToolsPage;
import io.modelcontextprotocol.modern.server.transport.StdioMcpTransport;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;

/** SDK-backed subprocess fixture used by protocol integration tests. */
public final class ProtocolFixtureServer {
    private ProtocolFixtureServer() { }

    public static void main(String[] arguments) throws Exception {
        if (arguments.length != 2) throw new IllegalArgumentException("Expected profile and instance name");
        if ("modern".equals(arguments[0])) startModern(arguments[1]);
        else if ("legacy".equals(arguments[0])) startLegacy(arguments[1]);
        else throw new IllegalArgumentException("Unknown protocol fixture profile");
    }

    private static void startLegacy(String instance) throws InterruptedException {
        var provider = new StdioServerTransportProvider(McpJsonDefaults.getMapper());
        var echoTool = McpSchema.Tool.builder("echo", Map.of("type", "object", "properties",
                Map.of("text", Map.of("type", "string")), "required", List.of("text")))
                .description("Returns the supplied text").build();
        var resource = new McpServerFeatures.SyncResourceSpecification(
                McpSchema.Resource.builder("fixture://resource", "fixture-resource").description("Fixture resource").mimeType("text/plain").build(),
                (exchange, request) -> McpSchema.ReadResourceResult.builder(List.of(
                        McpSchema.TextResourceContents.builder(request.uri(), "resource:" + instance).mimeType("text/plain").build())).build());
        var prompt = new McpServerFeatures.SyncPromptSpecification(
                McpSchema.Prompt.builder("fixture-prompt").description("Fixture prompt")
                        .arguments(List.of(McpSchema.PromptArgument.builder("name").description("Name").required(true).build())).build(),
                (exchange, request) -> McpSchema.GetPromptResult.builder(List.of(McpSchema.PromptMessage.builder(
                        McpSchema.Role.USER, McpSchema.TextContent.builder("prompt:" + instance + ":" + request.arguments().get("name")).build()).build()))
                        .description("Fixture prompt result").build());
        McpSyncServer server = McpServer.sync(provider)
                .serverInfo("fixture-" + instance, "1.0.0")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).resources(false, true).prompts(true).build())
                .toolCall(echoTool, (exchange, request) -> McpSchema.CallToolResult.builder()
                        .content(List.of(McpSchema.TextContent.builder("echo:" + instance + ":" + request.arguments().get("text")).build()))
                        .isError(false).build())
                .resources(resource)
                .prompts(prompt)
                .build();
        // The parent owns this trusted test process and terminates it after closing the SDK transport.
        Thread.currentThread().join();
        server.closeGracefully();
    }

    private static void startModern(String instance) {
        var schema = Map.<String, Object>of("type", "object", "properties", Map.of("text", Map.of("type", "string")), "required", List.of("text"));
        var echo = McpSyncTool.of(io.modelcontextprotocol.modern.McpSchema.Tool.builder("echo", schema).description("Returns supplied text").build(),
                (context, request) -> McpSyncResponse.result(io.modelcontextprotocol.modern.McpSchema.CallToolResult.builder()
                        .addContent(io.modelcontextprotocol.modern.McpSchema.TextContent.builder("echo:" + instance + ":" + request.arguments().get("text")).build()).build()));
        McpSyncToolRepository repository = new McpSyncToolRepository() {
            @Override public ToolsPage list(io.modelcontextprotocol.modern.server.McpRequestContext context, String cursor) {
                return ToolsPage.of(List.of(echo.definition()));
            }
            @Override public McpSyncTool find(io.modelcontextprotocol.modern.server.McpRequestContext context, String name) {
                return "echo".equals(name) ? echo : null;
            }
        };
        var server = io.modelcontextprotocol.modern.server.McpServer.builder()
                .serverInfo(io.modelcontextprotocol.modern.McpSchema.Implementation.builder("fixture-" + instance, "1.0.0").build())
                .feature(ToolsFeature.ofSync(repository))
                .build();
        new StdioMcpTransport(server, McpJsonDefaults.getMapper()).start().block();
    }
}
