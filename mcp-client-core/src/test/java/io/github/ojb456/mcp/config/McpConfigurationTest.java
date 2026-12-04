package io.github.ojb456.mcp.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class McpConfigurationTest {
    @Test
    void parsesIndependentLegacyHttpAndModernStdioServers() {
        McpConfiguration configuration = McpConfiguration.fromMap(Map.of("servers", List.of(
                Map.of("id", "alpha", "protocolProfile", "LEGACY_2025_11_25", "transport",
                        Map.of("type", "STREAMABLE_HTTP", "endpoint", "https://localhost/mcp")),
                Map.of("id", "beta", "protocolProfile", "MODERN_2026_07_28", "transport",
                        Map.of("type", "STDIO", "command", javaExecutable(), "args", List.of("-version"), "trusted", true)))));

        assertEquals(2, configuration.servers().size());
        assertEquals(McpConfiguration.Profile.MODERN_2026_07_28, configuration.server("beta").protocolProfile());
        assertEquals(McpConfiguration.TransportType.STDIO, configuration.server("beta").transportType());
    }

    @Test
    void rejectsDuplicateIds() {
        Map<String, Object> server = Map.of("id", "same", "protocolProfile", "LEGACY_2025_11_25", "transport",
                Map.of("type", "STREAMABLE_HTTP", "endpoint", "https://localhost/mcp"));
        assertThrows(McpConfiguration.ConfigurationException.class,
                () -> McpConfiguration.fromMap(Map.of("servers", List.of(server, server))));
    }

    @Test
    void requiresExplicitTrustForStdio() {
        Map<String, Object> server = Map.of("id", "local", "protocolProfile", "LEGACY_2025_11_25", "transport",
                Map.of("type", "STDIO", "command", "java"));
        assertTrue(assertThrows(McpConfiguration.ConfigurationException.class,
                () -> McpConfiguration.fromMap(Map.of("servers", List.of(server)))).getMessage().contains("trusted"));
    }

    @Test
    void requiresAnAbsoluteStdioExecutablePath() {
        Map<String, Object> server = Map.of("id", "local", "protocolProfile", "LEGACY_2025_11_25", "transport",
                Map.of("type", "STDIO", "command", "java", "trusted", true));
        assertTrue(assertThrows(McpConfiguration.ConfigurationException.class,
                () -> McpConfiguration.fromMap(Map.of("servers", List.of(server)))).getMessage().contains("absolute"));
    }

    @Test
    void rejectsNonLoopbackCleartextAndModernSse() {
        Map<String, Object> remoteHttp = Map.of("id", "remote", "protocolProfile", "LEGACY_2025_11_25", "transport",
                Map.of("type", "STREAMABLE_HTTP", "endpoint", "http://mcp.example.com/mcp"));
        assertThrows(McpConfiguration.ConfigurationException.class,
                () -> McpConfiguration.fromMap(Map.of("servers", List.of(remoteHttp))));

        Map<String, Object> modernSse = Map.of("id", "modern", "protocolProfile", "MODERN_2026_07_28", "transport",
                Map.of("type", "LEGACY_SSE", "endpoint", "https://mcp.example.com/sse"));
        assertThrows(McpConfiguration.ConfigurationException.class,
                () -> McpConfiguration.fromMap(Map.of("servers", List.of(modernSse))));
    }

    @Test
    void blocksHeaderInjectionAndUnknownProperties() {
        Map<String, Object> injected = new LinkedHashMap<>();
        injected.put("id", "remote");
        injected.put("protocolProfile", "LEGACY_2025_11_25");
        injected.put("transport", Map.of("type", "STREAMABLE_HTTP", "endpoint", "https://localhost/mcp"));
        injected.put("headers", Map.of("X-Test", "a\r\nInjected: yes"));
        assertThrows(McpConfiguration.ConfigurationException.class,
                () -> McpConfiguration.fromMap(Map.of("servers", List.of(injected))));

        Map<String, Object> typo = new LinkedHashMap<>(injected);
        typo.remove("headers");
        typo.put("protolProfile", "LEGACY_2025_11_25");
        assertThrows(McpConfiguration.ConfigurationException.class,
                () -> McpConfiguration.fromMap(Map.of("servers", List.of(typo))));
    }

    @Test
    void redactsHeadersAndProcessArgumentsFromServerString() {
        McpConfiguration configuration = McpConfiguration.fromMap(Map.of("servers", List.of(Map.of(
                "id", "local", "protocolProfile", "LEGACY_2025_11_25", "headers", Map.of("Authorization", "Bearer hidden"),
                "transport", Map.of("type", "STDIO", "command", javaExecutable(), "args", List.of("secret"), "trusted", true)))));
        String printable = configuration.server("local").toString();
        assertFalse(printable.contains("hidden"));
        assertFalse(printable.contains("secret"));
    }

    private static String javaExecutable() {
        return Path.of(System.getProperty("java.home"), "bin", System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java").toString();
    }
}
