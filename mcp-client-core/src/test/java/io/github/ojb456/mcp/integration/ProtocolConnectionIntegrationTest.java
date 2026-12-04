package io.github.ojb456.mcp.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import io.github.ojb456.mcp.api.McpClientRuntime;
import io.github.ojb456.mcp.api.McpResult;
import io.github.ojb456.mcp.config.McpConfiguration;
import org.junit.jupiter.api.Test;

class ProtocolConnectionIntegrationTest {
    @Test
    void legacyAndModernProfilesUseIndependentSdkBackedStdioServers() throws Exception {
        String javaExecutable = Path.of(System.getProperty("java.home"), "bin", isWindows() ? "java.exe" : "java").toString();
        String classPath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        var config = McpConfiguration.fromMap(Map.of("servers", List.of(
                server("legacy-a", "LEGACY_2025_11_25", javaExecutable, classPath, "legacy", "A"),
                server("legacy-b", "LEGACY_2025_11_25", javaExecutable, classPath, "legacy", "B"),
                server("modern", "MODERN_2026_07_28", javaExecutable, classPath, "modern", "M"),
                Map.of("id", "unreachable", "protocolProfile", "MODERN_2026_07_28", "requestTimeoutSeconds", 2,
                        "connectTimeoutSeconds", 1, "transport", Map.of("type", "STREAMABLE_HTTP", "endpoint", "http://127.0.0.1:1/mcp")))));

        try (McpClientRuntime runtime = McpClientRuntime.builder().configuration(config)
                .executionPolicy(io.github.ojb456.mcp.api.McpExecutionPolicy.allowAll()).build()) {
            var legacyA = runtime.connect("legacy-a");
            var legacyB = runtime.connect("legacy-b");
            var modern = runtime.connect("modern");

            assertEquals("2025-11-25", legacyA.serverInfo().protocolVersion());
            assertEquals("2026-07-28", modern.serverInfo().protocolVersion());
            assertEquals("fixture-A", legacyA.serverInfo().name());
            assertEquals("fixture-B", legacyB.serverInfo().name());
            assertEquals("fixture-M", modern.serverInfo().name());
            assertEquals("echo:A:one", firstText(legacyA.callTool("echo", Map.of("text", "one"))));
            assertEquals("echo:B:two", firstText(legacyB.callTool("echo", Map.of("text", "two"))));
            assertEquals("echo:M:three", firstText(modern.callTool("echo", Map.of("text", "three"))));
            assertEquals("resource:A", resourceText(legacyA.readResource("fixture://resource")));
            assertEquals("prompt:A:Ada", promptText(legacyA.getPrompt("fixture-prompt", Map.of("name", "Ada"))));
            assertThrows(RuntimeException.class, () -> runtime.connect("unreachable"));
            assertEquals("echo:M:still-healthy", firstText(modern.callTool("echo", Map.of("text", "still-healthy"))));
        }
    }

    private static Map<String, Object> server(String id, String profile, String executable, String classPath,
                                               String fixtureProfile, String instance) {
        return Map.of("id", id, "protocolProfile", profile, "requestTimeoutSeconds", 10,
                "transport", Map.of("type", "STDIO", "command", executable, "trusted", true,
                        "args", List.of("-cp", classPath, ProtocolFixtureServer.class.getName(), fixtureProfile, instance)));
    }

    @SuppressWarnings("unchecked")
    private static String firstText(McpResult result) {
        List<Map<String, Object>> content = (List<Map<String, Object>>) result.value().get("content");
        return (String) content.get(0).get("text");
    }
    @SuppressWarnings("unchecked")
    private static String resourceText(McpResult result) {
        List<Map<String, Object>> contents = (List<Map<String, Object>>) result.value().get("contents");
        return (String) contents.get(0).get("text");
    }
    @SuppressWarnings("unchecked")
    private static String promptText(McpResult result) {
        List<Map<String, Object>> messages = (List<Map<String, Object>>) result.value().get("messages");
        Map<String, Object> content = (Map<String, Object>) messages.get(0).get("content");
        return (String) content.get("text");
    }
    private static boolean isWindows() { return System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win"); }
}
