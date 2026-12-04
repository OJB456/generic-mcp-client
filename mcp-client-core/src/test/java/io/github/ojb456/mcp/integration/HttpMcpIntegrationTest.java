package io.github.ojb456.mcp.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import io.github.ojb456.mcp.api.McpClientRuntime;
import io.github.ojb456.mcp.api.McpExecutionPolicy;
import io.github.ojb456.mcp.api.McpResult;
import io.github.ojb456.mcp.config.McpConfiguration;
import io.modelcontextprotocol.modern.server.McpSyncResponse;
import io.modelcontextprotocol.modern.server.feature.McpSyncTool;
import io.modelcontextprotocol.modern.server.feature.McpSyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.ToolsFeature;
import io.modelcontextprotocol.modern.server.feature.ToolsPage;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import org.apache.catalina.Context;
import org.apache.catalina.Wrapper;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HttpMcpIntegrationTest {
    @TempDir Path tempDirectory;

    @Test
    void legacyAndModernStreamableHttpUseTheirSdkServersAndCustomHeaders() throws Exception {
        verifyLegacyServer();
        verifyModernServer();
    }

    private void verifyLegacyServer() throws Exception {
        HttpServletStreamableServerTransportProvider transport = HttpServletStreamableServerTransportProvider.builder()
                .mcpEndpoint("/mcp")
                .contextExtractor(request -> io.modelcontextprotocol.common.McpTransportContext.create(
                        Map.of("testHeader", request.getHeader("X-Test-Header"))))
                .build();
        var tool = McpSchema.Tool.builder("header_echo", Map.of("type", "object")).build();
        McpSyncServer server = McpServer.sync(transport).serverInfo("legacy-http-fixture", "1.0.0")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).build())
                .toolCall(tool, (exchange, request) -> McpSchema.CallToolResult.builder()
                        .addTextContent("legacy:" + exchange.transportContext().get("testHeader")).isError(false).build())
                .build();
        Tomcat tomcat = startTomcat(transport);
        try (McpClientRuntime runtime = runtime("legacy-http", "LEGACY_2025_11_25", tomcat, "legacy-key")) {
            var connection = runtime.connect("legacy-http");
            assertEquals("2025-11-25", connection.serverInfo().protocolVersion());
            assertTrue(connection.listTools().stream().anyMatch(value -> value.name().equals("header_echo")));
            assertEquals("legacy:legacy-key", firstText(connection.callTool("header_echo", Map.of())));
        } finally {
            stopTomcat(tomcat);
            server.closeGracefully();
        }
    }

    private void verifyModernServer() throws Exception {
        var tool = McpSyncTool.of(io.modelcontextprotocol.modern.McpSchema.Tool.builder("header_echo", Map.of("type", "object")).build(),
                (context, request) -> McpSyncResponse.result(io.modelcontextprotocol.modern.McpSchema.CallToolResult.builder()
                        .addContent(io.modelcontextprotocol.modern.McpSchema.TextContent.builder(
                                "modern:" + context.transportContext().get("testHeader")).build()).build()));
        McpSyncToolRepository repository = new McpSyncToolRepository() {
            @Override public ToolsPage list(io.modelcontextprotocol.modern.server.McpRequestContext context, String cursor) {
                return ToolsPage.of(List.of(tool.definition()));
            }
            @Override public McpSyncTool find(io.modelcontextprotocol.modern.server.McpRequestContext context, String name) {
                return "header_echo".equals(name) ? tool : null;
            }
        };
        var server = io.modelcontextprotocol.modern.server.McpServer.builder()
                .serverInfo(io.modelcontextprotocol.modern.McpSchema.Implementation.builder("modern-http-fixture", "1.0.0").build())
                .feature(ToolsFeature.ofSync(repository)).build();
        var transport = io.modelcontextprotocol.modern.server.transport.HttpServletMcpTransport.builder(server)
                .endpoint("/mcp")
                .contextExtractor(request -> io.modelcontextprotocol.common.McpTransportContext.create(
                        Map.of("testHeader", request.getHeader("X-Test-Header"))))
                .build();
        Tomcat tomcat = startTomcat(transport);
        try (McpClientRuntime runtime = runtime("modern-http", "MODERN_2026_07_28", tomcat, "modern-key")) {
            var connection = runtime.connect("modern-http");
            assertEquals("2026-07-28", connection.serverInfo().protocolVersion());
            assertTrue(connection.listTools().stream().anyMatch(value -> value.name().equals("header_echo")));
            assertEquals("modern:modern-key", firstText(connection.callTool("header_echo", Map.of())));
        } finally {
            stopTomcat(tomcat);
            server.closeGracefully();
        }
    }

    private McpClientRuntime runtime(String id, String profile, Tomcat tomcat, String header) {
        Map<String, Object> server = Map.of("id", id, "protocolProfile", profile,
                "transport", Map.of("type", "STREAMABLE_HTTP", "endpoint", "http://127.0.0.1:"
                        + tomcat.getConnector().getLocalPort() + "/mcp"),
                "headers", Map.of("X-Test-Header", header));
        return McpClientRuntime.builder().configuration(McpConfiguration.fromMap(Map.of("servers", List.of(server))))
                .executionPolicy(McpExecutionPolicy.allowAll()).build();
    }

    private Tomcat startTomcat(jakarta.servlet.Servlet servlet) throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(tempDirectory.toString());
        tomcat.setPort(port);
        Context context = tomcat.addContext("", tempDirectory.toString());
        Wrapper wrapper = context.createWrapper();
        wrapper.setName("mcp");
        wrapper.setServlet(servlet);
        wrapper.setLoadOnStartup(1);
        wrapper.setAsyncSupported(true);
        context.addChild(wrapper);
        context.addServletMappingDecoded("/*", "mcp");
        tomcat.getConnector().setProperty("address", "127.0.0.1");
        tomcat.start();
        return tomcat;
    }

    private static void stopTomcat(Tomcat tomcat) throws Exception {
        tomcat.stop();
        tomcat.destroy();
    }

    @SuppressWarnings("unchecked")
    private static String firstText(McpResult result) {
        List<Map<String, Object>> content = (List<Map<String, Object>>) result.value().get("content");
        return (String) content.get(0).get("text");
    }
}
