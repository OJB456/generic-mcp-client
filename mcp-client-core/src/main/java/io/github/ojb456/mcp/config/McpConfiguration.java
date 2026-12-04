package io.github.ojb456.mcp.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/** Strict, secret-aware configuration loader for MCP server registrations. */
public final class McpConfiguration {
    private static final Pattern ENV_REFERENCE = Pattern.compile("\\$\\{ENV:([A-Za-z_][A-Za-z0-9_]*)}");
    private static final Set<String> ALLOWED_HEADER_NAMES = Set.of("authorization", "accept", "content-type", "x-api-key", "x-tenant-id", "user-agent");
    private final List<Server> servers;

    private McpConfiguration(List<Server> servers) {
        this.servers = List.copyOf(servers);
    }

    public static McpConfiguration load(Path path) {
        Objects.requireNonNull(path, "path");
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(20);
        options.setNestingDepthLimit(40);
        try (InputStream input = Files.newInputStream(path)) {
            Object loaded = new Yaml(new SafeConstructor(options)).load(input);
            if (!(loaded instanceof Map<?, ?> root)) {
                throw new ConfigurationException("Configuration root must be a YAML mapping");
            }
            return fromMap(root);
        } catch (IOException | RuntimeException exception) {
            if (exception instanceof ConfigurationException configException) {
                throw configException;
            }
            throw new ConfigurationException("Could not load configuration file " + path + ". Check YAML syntax and configuration values.", exception);
        }
    }

    public static McpConfiguration fromMap(Map<?, ?> root) {
        Object configuredServers = root.get("servers");
        if (!(configuredServers instanceof List<?> list)) {
            throw new ConfigurationException("'servers' must be a YAML list");
        }
        List<Server> parsed = new ArrayList<>();
        for (int index = 0; index < list.size(); index++) {
            if (!(list.get(index) instanceof Map<?, ?> raw)) {
                throw new ConfigurationException("servers[" + index + "] must be a mapping");
            }
            parsed.add(parseServer(raw, index));
        }
        if (parsed.isEmpty()) {
            throw new ConfigurationException("At least one MCP server must be configured");
        }
        Set<String> ids = new java.util.HashSet<>();
        for (Server server : parsed) {
            if (!ids.add(server.id())) {
                throw new ConfigurationException("Duplicate server id: " + server.id());
            }
        }
        return new McpConfiguration(parsed);
    }

    private static Server parseServer(Map<?, ?> values, int index) {
        String prefix = "servers[" + index + "]";
        rejectUnknown(values, Set.of("id", "protocolProfile", "transport", "headers", "requestTimeoutSeconds", "connectTimeoutSeconds"), prefix);
        String id = requiredString(values, "id", prefix);
        if (!id.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) {
            throw new ConfigurationException(prefix + ".id must contain 1-64 letters, digits, dots, underscores or hyphens");
        }
        Profile profile = enumValue(Profile.class, requiredString(values, "protocolProfile", prefix), prefix + ".protocolProfile");
        Map<?, ?> transportValues = asMap(values.get("transport"), prefix + ".transport");
        rejectUnknown(transportValues, Set.of("type", "endpoint", "command", "args", "environment", "trusted"), prefix + ".transport");
        TransportType transportType = enumValue(TransportType.class,
                requiredString(transportValues, "type", prefix + ".transport"), prefix + ".transport.type");
        Map<String, String> headers = parseHeaders(values.get("headers"), prefix + ".headers");
        Map<String, String> environment = parseStringMap(transportValues.get("environment"), prefix + ".transport.environment");
        List<String> args = parseStringList(transportValues.get("args"), prefix + ".transport.args");
        String endpoint = optionalString(transportValues.get("endpoint"), prefix + ".transport.endpoint");
        String command = optionalString(transportValues.get("command"), prefix + ".transport.command");
        boolean trusted = Boolean.TRUE.equals(transportValues.get("trusted"));
        if (transportType == TransportType.STDIO) {
            if (command == null || command.isBlank()) {
                throw new ConfigurationException(prefix + ".transport.command is required for STDIO");
            }
            if (!trusted) {
                throw new ConfigurationException(prefix + ".transport.trusted must be true for STDIO process execution");
            }
            if (!Path.of(command).isAbsolute()) {
                throw new ConfigurationException(prefix + ".transport.command must be an absolute executable path");
            }
        } else {
            if (endpoint == null || endpoint.isBlank()) {
                throw new ConfigurationException(prefix + ".transport.endpoint is required for HTTP transports");
            }
            validateEndpoint(endpoint, profile, transportType, prefix);
        }
        if (profile == Profile.MODERN_2026_07_28 && transportType == TransportType.LEGACY_SSE) {
            throw new ConfigurationException("LEGACY_SSE is only available with LEGACY_2025_11_25");
        }
        int requestSeconds = positiveInt(values.get("requestTimeoutSeconds"), 30, prefix + ".requestTimeoutSeconds");
        int connectSeconds = positiveInt(values.get("connectTimeoutSeconds"), 10, prefix + ".connectTimeoutSeconds");
        Map<String, String> resolvedEnvironment = resolveEnvironment(environment, prefix + ".transport.environment");
        Map<String, String> resolvedHeaders = resolveEnvironment(headers, prefix + ".headers");
        validateHeaderValues(resolvedHeaders, prefix);
        return new Server(id, profile, transportType, endpoint, command, args, resolvedEnvironment, trusted,
                resolvedHeaders, Duration.ofSeconds(requestSeconds), Duration.ofSeconds(connectSeconds));
    }

    private static void validateEndpoint(String endpoint, Profile profile, TransportType transport, String prefix) {
        try {
            java.net.URI uri = java.net.URI.create(endpoint);
            if (!uri.isAbsolute() || uri.getHost() == null || uri.getUserInfo() != null) {
                throw new ConfigurationException(prefix + ".transport.endpoint must be an absolute HTTP(S) URI without user information");
            }
            String scheme = uri.getScheme().toLowerCase(java.util.Locale.ROOT);
            if (!scheme.equals("https") && !scheme.equals("http")) {
                throw new ConfigurationException(prefix + ".transport.endpoint must use HTTP or HTTPS");
            }
            if (scheme.equals("http") && !isLoopback(uri.getHost())) {
                throw new ConfigurationException("Cleartext HTTP is allowed only for loopback endpoints");
            }
            if (transport == TransportType.LEGACY_SSE && profile != Profile.LEGACY_2025_11_25) {
                throw new ConfigurationException("LEGACY_SSE requires the legacy protocol profile");
            }
        } catch (IllegalArgumentException exception) {
            throw new ConfigurationException(prefix + ".transport.endpoint is not a valid URI", exception);
        }
    }

    private static boolean isLoopback(String host) {
        String normalized = host.toLowerCase(java.util.Locale.ROOT);
        return normalized.equals("localhost") || normalized.equals("127.0.0.1") || normalized.equals("::1") || normalized.equals("[::1]");
    }

    private static Map<String, String> parseHeaders(Object value, String path) {
        Map<String, String> result = parseStringMap(value, path);
        for (String name : result.keySet()) {
            if (!ALLOWED_HEADER_NAMES.contains(name.toLowerCase(java.util.Locale.ROOT)) && !name.toLowerCase(java.util.Locale.ROOT).startsWith("x-")) {
                throw new ConfigurationException(path + " contains a header that is not allowed: " + name);
            }
            if (name.toLowerCase(java.util.Locale.ROOT).startsWith("mcp-") || name.equalsIgnoreCase("host") || name.equalsIgnoreCase("content-length")) {
                throw new ConfigurationException(path + " may not override transport-controlled headers");
            }
        }
        return result;
    }

    private static void validateHeaderValues(Map<String, String> headers, String path) {
        headers.forEach((name, value) -> {
            if (value.contains("\r") || value.contains("\n")) {
                throw new ConfigurationException(path + " contains an invalid header value for " + name);
            }
        });
    }

    private static Map<String, String> resolveEnvironment(Map<String, String> input, String path) {
        Map<String, String> result = new LinkedHashMap<>();
        input.forEach((key, original) -> result.put(key, resolve(original, path + "." + key)));
        return Map.copyOf(result);
    }

    private static String resolve(String value, String path) {
        Matcher matcher = ENV_REFERENCE.matcher(value);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String secret = System.getenv(matcher.group(1));
            if (secret == null) {
                throw new ConfigurationException(path + " references an unset environment variable " + matcher.group(1));
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(secret));
        }
        matcher.appendTail(result);
        if (result.indexOf("${ENV:") >= 0) {
            throw new ConfigurationException(path + " contains a malformed environment reference");
        }
        return result.toString();
    }

    private static Map<String, String> parseStringMap(Object value, String path) {
        if (value == null) return Map.of();
        Map<?, ?> raw = asMap(value, path);
        Map<String, String> result = new LinkedHashMap<>();
        raw.forEach((key, item) -> {
            if (!(key instanceof String name) || !(item instanceof String text)) {
                throw new ConfigurationException(path + " must contain string keys and string values");
            }
            result.put(name, text);
        });
        return result;
    }

    private static List<String> parseStringList(Object value, String path) {
        if (value == null) return List.of();
        if (!(value instanceof List<?> list)) throw new ConfigurationException(path + " must be a list");
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof String text)) throw new ConfigurationException(path + " must contain strings");
            result.add(text);
        }
        return List.copyOf(result);
    }

    private static int positiveInt(Object raw, int fallback, String path) {
        if (raw == null) return fallback;
        if (!(raw instanceof Number number) || number.intValue() < 1) throw new ConfigurationException(path + " must be a positive integer");
        return number.intValue();
    }

    private static String requiredString(Map<?, ?> values, String key, String path) {
        String value = optionalString(values.get(key), path + "." + key);
        if (value == null || value.isBlank()) throw new ConfigurationException(path + "." + key + " is required");
        return value;
    }

    private static String optionalString(Object value, String path) {
        if (value == null) return null;
        if (!(value instanceof String text)) throw new ConfigurationException(path + " must be a string");
        return text;
    }

    private static Map<?, ?> asMap(Object value, String path) {
        if (!(value instanceof Map<?, ?> map)) throw new ConfigurationException(path + " must be a mapping");
        return map;
    }

    private static void rejectUnknown(Map<?, ?> values, Set<String> allowed, String path) {
        for (Object key : values.keySet()) {
            if (!(key instanceof String name) || !allowed.contains(name)) {
                throw new ConfigurationException(path + " contains an unknown property: " + key);
            }
        }
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String value, String path) {
        try {
            return Enum.valueOf(type, value.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ConfigurationException(path + " has an unsupported value: " + value, exception);
        }
    }

    public List<Server> servers() { return servers; }

    public Server server(String id) {
        return servers.stream().filter(server -> server.id().equals(id)).findFirst()
                .orElseThrow(() -> new ConfigurationException("Unknown MCP server id: " + id));
    }

    public enum Profile { LEGACY_2025_11_25, MODERN_2026_07_28 }
    public enum TransportType { STDIO, STREAMABLE_HTTP, LEGACY_SSE }

    /** One fully validated server connection definition. Secrets are never rendered by toString. */
    public record Server(String id, Profile protocolProfile, TransportType transportType, String endpoint,
                         String command, List<String> args, Map<String, String> environment,
                         boolean trusted, Map<String, String> headers, Duration requestTimeout,
                         Duration connectTimeout) {
        public Server {
            args = List.copyOf(args);
            environment = Map.copyOf(environment);
            headers = Map.copyOf(headers);
        }
        @Override public String toString() {
            return "Server[id=" + id + ", protocolProfile=" + protocolProfile + ", transportType=" + transportType + ", target=<redacted>, trusted=" + trusted + ", credentials=<redacted>]";
        }
    }

    public static final class ConfigurationException extends IllegalArgumentException {
        public ConfigurationException(String message) { super(message); }
        public ConfigurationException(String message, Throwable cause) { super(message, cause); }
    }
}
