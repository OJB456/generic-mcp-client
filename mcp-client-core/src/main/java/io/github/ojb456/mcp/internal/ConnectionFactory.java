package io.github.ojb456.mcp.internal;

import java.time.Duration;

import io.github.ojb456.mcp.api.McpExecutionPolicy;
import io.github.ojb456.mcp.config.McpConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Selects the SDK implementation explicitly from the configured protocol generation. */
public final class ConnectionFactory {
    private static final Logger LOGGER = LoggerFactory.getLogger(ConnectionFactory.class);
    private ConnectionFactory() { }

    public static SdkMcpServerConnection connect(McpConfiguration.Server server, McpExecutionPolicy policy) {
        long started = System.nanoTime();
        try {
            ProtocolAdapter adapter = switch (server.protocolProfile()) {
                case LEGACY_2025_11_25 -> new LegacyProtocolAdapter(server, policy);
                case MODERN_2026_07_28 -> new ModernProtocolAdapter(server, policy);
            };
            LOGGER.atInfo().addKeyValue("server_id", server.id()).addKeyValue("protocol_profile", server.protocolProfile())
                    .addKeyValue("transport", server.transportType()).addKeyValue("duration_ms", elapsed(started))
                    .log("MCP server connection established");
            return new SdkMcpServerConnection(server, adapter);
        } catch (RuntimeException failure) {
            LOGGER.atWarn().addKeyValue("server_id", server.id()).addKeyValue("protocol_profile", server.protocolProfile())
                    .addKeyValue("transport", server.transportType()).addKeyValue("duration_ms", elapsed(started))
                    .log("MCP server connection failed");
            throw new McpOperationException("Could not connect to configured MCP server '" + server.id() + "' using "
                    + server.protocolProfile() + " over " + server.transportType() + ". Verify the endpoint, credentials, and profile.", failure);
        }
    }
    private static long elapsed(long started) { return Duration.ofNanos(System.nanoTime() - started).toMillis(); }
}
