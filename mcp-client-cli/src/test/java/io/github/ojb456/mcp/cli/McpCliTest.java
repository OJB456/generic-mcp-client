package io.github.ojb456.mcp.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class McpCliTest {
    @Test
    void validatesConfigAndSupportsJsonOutput() throws Exception {
        Path config = Files.createTempFile("mcp-cli-test", ".yaml");
        Files.writeString(config, "servers:\n  - id: test\n    protocolProfile: LEGACY_2025_11_25\n    transport:\n      type: STREAMABLE_HTTP\n      endpoint: https://localhost/mcp\n", StandardCharsets.UTF_8);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        CommandLine command = new CommandLine(new McpCli());
        command.setOut(new PrintWriter(stdout, true, StandardCharsets.UTF_8));

        int exit = command.execute("--json", "--config", config.toString(), "config", "validate");

        assertEquals(0, exit);
        assertTrue(stdout.toString(StandardCharsets.UTF_8).contains("\"valid\":true"));
        Files.deleteIfExists(config);
    }

    @Test
    void helpAndVersionAreAvailable() {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        CommandLine command = new CommandLine(new McpCli());
        command.setOut(new PrintWriter(stdout, true, StandardCharsets.UTF_8));

        assertEquals(0, command.execute("--help"));
        assertTrue(stdout.toString(StandardCharsets.UTF_8).contains("tools"));
        stdout.reset();
        assertEquals(0, command.execute("--version"));
        assertTrue(stdout.toString(StandardCharsets.UTF_8).contains("1.0.0"));
        stdout.reset();
        assertEquals(0, command.execute("tools", "call", "--help"));
        assertTrue(stdout.toString(StandardCharsets.UTF_8).contains("--authorize"));
    }

    @Test
    void diagnosticsAndServerListDoNotRevealEndpointQuerySecrets() throws Exception {
        Path config = Files.createTempFile("mcp-cli-secret-test", ".yaml");
        Files.writeString(config, "servers:\n  - id: test\n    protocolProfile: LEGACY_2025_11_25\n    transport:\n      type: STREAMABLE_HTTP\n      endpoint: https://example.test/mcp?token=DO_NOT_PRINT\n", StandardCharsets.UTF_8);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        CommandLine command = new CommandLine(new McpCli());
        command.setOut(new PrintWriter(stdout, true, StandardCharsets.UTF_8));

        assertEquals(0, command.execute("--json", "--config", config.toString(), "diagnostics"));
        assertTrue(stdout.toString(StandardCharsets.UTF_8).contains("https://example.test/mcp"));
        assertTrue(!stdout.toString(StandardCharsets.UTF_8).contains("DO_NOT_PRINT"));
        stdout.reset();
        assertEquals(0, command.execute("--json", "--config", config.toString(), "server", "list"));
        assertTrue(!stdout.toString(StandardCharsets.UTF_8).contains("DO_NOT_PRINT"));
        Files.deleteIfExists(config);
    }
}
