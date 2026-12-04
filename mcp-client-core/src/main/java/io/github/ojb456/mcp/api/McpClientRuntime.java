package io.github.ojb456.mcp.api;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.ojb456.mcp.config.McpConfiguration;
import io.github.ojb456.mcp.internal.ConnectionFactory;
import io.github.ojb456.mcp.internal.SdkMcpServerConnection;

/** Owns configured server connections and closes each connection independently. */
public final class McpClientRuntime implements AutoCloseable {
    private final McpConfiguration configuration;
    private final McpExecutionPolicy executionPolicy;
    private final ConcurrentMap<String, SdkMcpServerConnection> connections = new ConcurrentHashMap<>();
    private final AtomicBoolean closed = new AtomicBoolean();

    private McpClientRuntime(Builder builder) {
        this.configuration = Objects.requireNonNull(builder.configuration, "configuration");
        this.executionPolicy = builder.executionPolicy;
    }

    public static Builder builder() { return new Builder(); }
    public List<McpConfiguration.Server> servers() { return configuration.servers(); }
    public McpConfiguration configuration() { return configuration; }

    public McpServerConnection connect(String serverId) {
        if (closed.get()) throw new IllegalStateException("MCP client runtime is closed");
        McpConfiguration.Server server = configuration.server(serverId);
        return connections.computeIfAbsent(serverId, ignored -> ConnectionFactory.connect(server, executionPolicy));
    }

    public void disconnect(String serverId) {
        SdkMcpServerConnection connection = connections.remove(serverId);
        if (connection != null) connection.close();
    }

    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        RuntimeException firstFailure = null;
        for (var entry : List.copyOf(connections.entrySet())) {
            try { entry.getValue().close(); }
            catch (RuntimeException failure) { if (firstFailure == null) firstFailure = failure; else firstFailure.addSuppressed(failure); }
        }
        connections.clear();
        if (firstFailure != null) throw firstFailure;
    }

    public static final class Builder {
        private McpConfiguration configuration;
        private McpExecutionPolicy executionPolicy = McpExecutionPolicy.denyAll();
        private Builder() { }
        public Builder configuration(Path path) { this.configuration = McpConfiguration.load(path); return this; }
        public Builder configuration(McpConfiguration value) { this.configuration = Objects.requireNonNull(value); return this; }
        public Builder executionPolicy(McpExecutionPolicy value) { this.executionPolicy = Objects.requireNonNull(value); return this; }
        public McpClientRuntime build() { return new McpClientRuntime(this); }
    }
}
