package io.github.ojb456.mcp.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;

import io.github.ojb456.mcp.api.McpClientRuntime;
import io.github.ojb456.mcp.api.McpExecutionPolicy;
import io.github.ojb456.mcp.api.McpPrompt;
import io.github.ojb456.mcp.api.McpResource;
import io.github.ojb456.mcp.api.McpResourceTemplate;
import io.github.ojb456.mcp.api.McpResult;
import io.github.ojb456.mcp.api.McpServerConnection;
import io.github.ojb456.mcp.api.McpTool;
import io.github.ojb456.mcp.config.McpConfiguration;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.TypeRef;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParentCommand;
import picocli.CommandLine.Model.CommandSpec;

/** Standalone, non-interactive CLI for direct MCP operations. */
@Command(name = "generic-mcp-client", mixinStandardHelpOptions = true, version = "generic-mcp-client 1.0.0",
        description = "Connect to configured MCP servers and invoke their capabilities explicitly.",
        subcommands = {McpCli.ConfigCommand.class, McpCli.ServerCommand.class, McpCli.ToolsCommand.class,
                McpCli.ResourcesCommand.class, McpCli.PromptsCommand.class, McpCli.DoctorCommand.class,
                McpCli.DiagnosticsCommand.class})
public final class McpCli implements Callable<Integer> {
    @Option(names = {"-c", "--config"}, description = "Configuration file (default: ${DEFAULT-VALUE})", defaultValue = "config/mcp-client.yaml", scope = CommandLine.ScopeType.INHERIT)
    private Path configFile;
    @Option(names = "--json", description = "Print machine-readable JSON", scope = CommandLine.ScopeType.INHERIT)
    private boolean json;
    @CommandLine.Spec private CommandSpec spec;

    public static void main(String[] arguments) {
        CommandLine command = new CommandLine(new McpCli());
        command.setExecutionExceptionHandler((failure, line, parseResult) -> {
            line.getErr().println("ERROR: " + safeFailure(failure));
            return 1;
        });
        System.exit(command.execute(arguments));
    }

    @Override public Integer call() {
        new CommandLine(this).usage(System.out);
        return 0;
    }

    private McpConfiguration load() { return McpConfiguration.load(configFile); }
    private McpClientRuntime runtime() { return runtime(McpExecutionPolicy.denyAll()); }
    private McpClientRuntime runtime(McpExecutionPolicy executionPolicy) {
        return McpClientRuntime.builder().configuration(load()).executionPolicy(executionPolicy).build();
    }
    private void print(Object value) {
        if (json) {
            try { output().println(McpJsonDefaults.getMapper().writeValueAsString(value)); }
            catch (IOException exception) { throw new IllegalStateException("Could not serialize command output", exception); }
        } else {
            output().println(value);
        }
    }
    private void printTable(String[] headers, List<String[]> rows) {
        if (json) { print(rows.stream().map(row -> rowObject(headers, row)).toList()); return; }
        int[] widths = new int[headers.length];
        for (int i = 0; i < headers.length; i++) widths[i] = headers[i].length();
        for (String[] row : rows) for (int i = 0; i < widths.length; i++) widths[i] = Math.max(widths[i], row[i] == null ? 0 : row[i].length());
        StringBuilder format = new StringBuilder();
        for (int width : widths) format.append("%-").append(width + 2).append("s");
        output().printf(format + "%n", (Object[]) headers);
        for (String[] row : rows) output().printf(format + "%n", (Object[]) row);
    }
    private java.io.PrintWriter output() {
        return spec == null ? new java.io.PrintWriter(System.out, true, java.nio.charset.StandardCharsets.UTF_8) : spec.commandLine().getOut();
    }
    private static Map<String, String> rowObject(String[] headers, String[] values) {
        Map<String, String> row = new LinkedHashMap<>();
        for (int i = 0; i < headers.length; i++) row.put(headers[i], values[i]);
        return row;
    }
    private static String safeFailure(Throwable failure) {
        if (failure instanceof McpConfiguration.ConfigurationException) return failure.getMessage();
        return "Operation failed (" + failure.getClass().getSimpleName() + "). Check the server profile, endpoint, credentials and transport.";
    }
    private static Map<String, Object> readArguments(String inline, Path file) {
        if (inline != null && file != null) throw new IllegalArgumentException("Use either --args or --args-file, not both");
        String jsonText = inline;
        try {
            if (file != null) jsonText = "-".equals(file.toString()) ? new String(System.in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                    : Files.readString(file);
            if (jsonText == null || jsonText.isBlank()) jsonText = "{}";
            Map<String, Object> values = McpJsonDefaults.getMapper().readValue(jsonText, new TypeRef<>() { });
            if (values == null) throw new IllegalArgumentException("Tool arguments must be a JSON object");
            return java.util.Collections.unmodifiableMap(new LinkedHashMap<>(values));
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read tool arguments as a JSON object", exception);
        }
    }
    private static Map<String, String> promptArguments(String inline, Path file) {
        Map<String, Object> values = readArguments(inline, file);
        Map<String, String> strings = new LinkedHashMap<>();
        values.forEach((key, value) -> {
            if (!(value instanceof String text)) throw new IllegalArgumentException("Prompt argument '" + key + "' must be a string");
            strings.put(key, text);
        });
        return Map.copyOf(strings);
    }

    @Command(name = "config", description = "Validate configuration", subcommands = ConfigValidateCommand.class)
    public static final class ConfigCommand implements Callable<Integer> {
        @ParentCommand McpCli parent;
        @Override public Integer call() { new CommandLine(this).usage(System.out); return 0; }
    }
    @Command(name = "validate", description = "Parse and validate the configuration without connecting")
    public static final class ConfigValidateCommand implements Callable<Integer> {
        @ParentCommand ConfigCommand command;
        @Override public Integer call() {
            McpConfiguration configuration = command.parent.load();
            command.parent.print(Map.of("valid", true, "serverCount", configuration.servers().size(), "config", command.parent.configFile.toString()));
            return 0;
        }
    }

    @Command(name = "server", description = "Inspect and connect to configured servers", subcommands = {
            ServerListCommand.class, ServerConnectCommand.class, ServerDisconnectCommand.class, ServerStatusCommand.class})
    public static final class ServerCommand implements Callable<Integer> {
        @ParentCommand McpCli parent;
        @Override public Integer call() { new CommandLine(this).usage(System.out); return 0; }
    }
    @Command(name = "list", description = "List configured servers")
    public static final class ServerListCommand implements Callable<Integer> {
        @ParentCommand ServerCommand command;
        @Override public Integer call() {
            var rows = command.parent.load().servers().stream().map(server -> new String[] {server.id(), server.protocolProfile().name(), server.transportType().name(), displayTarget(server)}).toList();
            command.parent.printTable(new String[] {"ID", "PROFILE", "TRANSPORT", "TARGET"}, rows);
            return 0;
        }
    }
    @Command(name = "connect", description = "Open a connection, verify server health, and close it")
    public static final class ServerConnectCommand implements Callable<Integer> {
        @ParentCommand ServerCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @Override public Integer call() {
            try (McpClientRuntime runtime = command.parent.runtime()) {
                var info = runtime.connect(serverId).healthCheck();
                command.parent.print(Map.of("serverId", info.serverId(), "status", "CONNECTED", "protocol", info.protocolVersion(), "name", info.name() == null ? "" : info.name(), "version", info.version() == null ? "" : info.version()));
            }
            return 0;
        }
    }
    @Command(name = "disconnect", description = "Disconnect any connection in this process")
    public static final class ServerDisconnectCommand implements Callable<Integer> {
        @ParentCommand ServerCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @Override public Integer call() {
            try (McpClientRuntime runtime = command.parent.runtime()) { runtime.disconnect(serverId); }
            command.parent.print(Map.of("serverId", serverId, "status", "NOT_CONNECTED", "detail", "CLI connections live only for the duration of one command"));
            return 0;
        }
    }
    @Command(name = "status", description = "Connect to each configured server and report health")
    public static final class ServerStatusCommand implements Callable<Integer> {
        @ParentCommand ServerCommand command;
        @Override public Integer call() {
            boolean failed = false;
            try (McpClientRuntime runtime = command.parent.runtime()) {
                for (var server : runtime.servers()) {
                    try {
                        var info = runtime.connect(server.id()).healthCheck();
                        command.parent.print(Map.of("serverId", server.id(), "status", "CONNECTED", "protocol", info.protocolVersion()));
                    } catch (RuntimeException failure) {
                        failed = true;
                        command.parent.print(Map.of("serverId", server.id(), "status", "FAILED", "error", safeFailure(failure)));
                    }
                }
            }
            return failed ? 1 : 0;
        }
    }

    @Command(name = "tools", description = "Discover, inspect and invoke tools", subcommands = {ToolListCommand.class, ToolInspectCommand.class, ToolCallCommand.class})
    public static final class ToolsCommand implements Callable<Integer> {
        @ParentCommand McpCli parent;
        @Override public Integer call() { new CommandLine(this).usage(System.out); return 0; }
    }
    @Command(name = "list", description = "List tools exposed by a server")
    public static final class ToolListCommand implements Callable<Integer> {
        @ParentCommand ToolsCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @Override public Integer call() {
            try (McpClientRuntime runtime = command.parent.runtime()) {
                List<McpTool> tools = runtime.connect(serverId).listTools();
                if (command.parent.json) command.parent.print(tools);
                else command.parent.printTable(new String[] {"NAME", "DESCRIPTION"}, tools.stream().map(tool -> new String[] {tool.name(), clean(tool.description())}).toList());
            }
            return 0;
        }
    }
    @Command(name = "inspect", description = "Show description and JSON Schemas for a tool")
    public static final class ToolInspectCommand implements Callable<Integer> {
        @ParentCommand ToolsCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @CommandLine.Parameters(index = "1", paramLabel = "TOOL_NAME") String toolName;
        @Override public Integer call() {
            try (McpClientRuntime runtime = command.parent.runtime()) { command.parent.print(runtime.connect(serverId).inspectTool(toolName)); }
            return 0;
        }
    }
    @Command(name = "call", mixinStandardHelpOptions = true, description = "Invoke a selected tool with explicit JSON arguments")
    public static final class ToolCallCommand implements Callable<Integer> {
        @ParentCommand ToolsCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @CommandLine.Parameters(index = "1", paramLabel = "TOOL_NAME") String toolName;
        @Option(names = "--args", description = "JSON object (avoid secrets; shell history may record this)") String inline;
        @Option(names = "--args-file", description = "Read JSON object from a file, or '-' for stdin") Path file;
        @Option(names = "--authorize", description = "Explicitly authorize this write-capable or unclassified tool call") boolean authorize;
        @Override public Integer call() {
            Set<String> readOnlyTools = new java.util.HashSet<>();
            McpExecutionPolicy policy = (selectedServer, selectedTool, arguments) -> {
                if (authorize || readOnlyTools.contains(selectedTool)) return;
                throw new SecurityException("Tool call is not authorized; use --authorize after reviewing the tool metadata");
            };
            try (McpClientRuntime runtime = command.parent.runtime(policy)) {
                McpServerConnection connection = runtime.connect(serverId);
                McpTool tool = connection.inspectTool(toolName);
                boolean readOnly = Boolean.TRUE.equals(tool.annotations().get("readOnlyHint"))
                        && Boolean.FALSE.equals(tool.annotations().get("destructiveHint"));
                if (readOnly) readOnlyTools.add(tool.name());
                if (!readOnly && !authorize) {
                    throw new SecurityException("Tool is write-capable or unclassified; review its metadata and rerun with --authorize");
                }
                McpResult result = connection.callTool(toolName, readArguments(inline, file));
                command.parent.print(result.value());
                return result.isError() ? 2 : 0;
            }
        }
    }

    @Command(name = "resources", description = "Discover and read resources", subcommands = {ResourceListCommand.class, ResourceTemplateListCommand.class, ResourceReadCommand.class})
    public static final class ResourcesCommand implements Callable<Integer> {
        @ParentCommand McpCli parent;
        @Override public Integer call() { new CommandLine(this).usage(System.out); return 0; }
    }
    @Command(name = "list", description = "List resources exposed by a server")
    public static final class ResourceListCommand implements Callable<Integer> {
        @ParentCommand ResourcesCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @Override public Integer call() {
            try (McpClientRuntime runtime = command.parent.runtime()) {
                List<McpResource> values = runtime.connect(serverId).listResources();
                if (command.parent.json) command.parent.print(values);
                else command.parent.printTable(new String[] {"URI", "NAME", "MIME TYPE"}, values.stream().map(value -> new String[] {value.uri(), value.name(), value.mimeType()}).toList());
            }
            return 0;
        }
    }
    @Command(name = "templates", description = "List resource URI templates exposed by a server")
    public static final class ResourceTemplateListCommand implements Callable<Integer> {
        @ParentCommand ResourcesCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @Override public Integer call() {
            try (McpClientRuntime runtime = command.parent.runtime()) {
                List<McpResourceTemplate> values = runtime.connect(serverId).listResourceTemplates();
                if (command.parent.json) command.parent.print(values);
                else command.parent.printTable(new String[] {"URI TEMPLATE", "NAME", "MIME TYPE"}, values.stream().map(value -> new String[] {value.uriTemplate(), value.name(), value.mimeType()}).toList());
            }
            return 0;
        }
    }
    @Command(name = "read", description = "Read a resource by URI")
    public static final class ResourceReadCommand implements Callable<Integer> {
        @ParentCommand ResourcesCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @CommandLine.Parameters(index = "1", paramLabel = "URI") String uri;
        @Override public Integer call() {
            try (McpClientRuntime runtime = command.parent.runtime()) { command.parent.print(runtime.connect(serverId).readResource(uri).value()); }
            return 0;
        }
    }

    @Command(name = "prompts", description = "Discover and retrieve prompts", subcommands = {PromptListCommand.class, PromptGetCommand.class})
    public static final class PromptsCommand implements Callable<Integer> {
        @ParentCommand McpCli parent;
        @Override public Integer call() { new CommandLine(this).usage(System.out); return 0; }
    }
    @Command(name = "list", description = "List prompts exposed by a server")
    public static final class PromptListCommand implements Callable<Integer> {
        @ParentCommand PromptsCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @Override public Integer call() {
            try (McpClientRuntime runtime = command.parent.runtime()) {
                List<McpPrompt> values = runtime.connect(serverId).listPrompts();
                if (command.parent.json) command.parent.print(values);
                else command.parent.printTable(new String[] {"NAME", "DESCRIPTION"}, values.stream().map(value -> new String[] {value.name(), clean(value.description())}).toList());
            }
            return 0;
        }
    }
    @Command(name = "get", description = "Retrieve a prompt using explicit string arguments")
    public static final class PromptGetCommand implements Callable<Integer> {
        @ParentCommand PromptsCommand command;
        @CommandLine.Parameters(index = "0", paramLabel = "SERVER_ID") String serverId;
        @CommandLine.Parameters(index = "1", paramLabel = "PROMPT_NAME") String promptName;
        @Option(names = "--args", description = "JSON string map") String inline;
        @Option(names = "--args-file", description = "Read JSON string map from file, or '-' for stdin") Path file;
        @Override public Integer call() {
            try (McpClientRuntime runtime = command.parent.runtime()) {
                command.parent.print(runtime.connect(serverId).getPrompt(promptName, promptArguments(inline, file)).value());
            }
            return 0;
        }
    }

    @Command(name = "doctor", description = "Check runtime prerequisites and configuration")
    public static final class DoctorCommand implements Callable<Integer> {
        @ParentCommand McpCli parent;
        @Override public Integer call() {
            int javaFeature = Runtime.version().feature();
            if (javaFeature < 21) throw new IllegalStateException("Java 21 or newer is required");
            var config = parent.load();
            parent.print(Map.of("status", "READY", "javaFeature", javaFeature, "configuredServers", config.servers().size(), "configuration", parent.configFile.toString()));
            return 0;
        }
    }
    @Command(name = "diagnostics", description = "Report redacted client configuration diagnostics")
    public static final class DiagnosticsCommand implements Callable<Integer> {
        @ParentCommand McpCli parent;
        @Override public Integer call() {
            var rows = parent.load().servers().stream().map(server -> Map.of("serverId", server.id(), "profile", server.protocolProfile().name(), "transport", server.transportType().name(), "target", displayTarget(server), "credentials", server.headers().isEmpty() ? "not configured" : "configured (redacted)")).toList();
            parent.print(Map.of("javaFeature", Runtime.version().feature(), "configuration", parent.configFile.toString(), "servers", rows));
            return 0;
        }
    }

    private static String clean(String value) { return value == null ? "" : value.replace('\n', ' ').replace('\r', ' '); }
    private static String displayTarget(McpConfiguration.Server server) {
        if (server.endpoint() == null) {
            Path executable = Path.of(server.command()).getFileName();
            return executable == null ? "<local process>" : executable.toString();
        }
        java.net.URI endpoint = java.net.URI.create(server.endpoint());
        String host = endpoint.getHost();
        if (host.contains(":") && !host.startsWith("[")) host = "[" + host + "]";
        String port = endpoint.getPort() < 0 ? "" : ":" + endpoint.getPort();
        String path = endpoint.getRawPath() == null ? "" : endpoint.getRawPath();
        return endpoint.getScheme() + "://" + host + port + path;
    }
}
