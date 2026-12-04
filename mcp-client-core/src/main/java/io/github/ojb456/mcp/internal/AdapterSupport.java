package io.github.ojb456.mcp.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.github.ojb456.mcp.api.McpPrompt;
import io.github.ojb456.mcp.api.McpResource;
import io.github.ojb456.mcp.api.McpResourceTemplate;
import io.github.ojb456.mcp.api.McpTool;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.TypeRef;

final class AdapterSupport {
    static final TypeRef<Map<String, Object>> MAP_TYPE = new TypeRef<>() { };
    private AdapterSupport() { }

    static Map<String, Object> map(Object value) {
        if (value == null) return Map.of();
        return immutableMap(McpJsonDefaults.getMapper().convertValue(value, MAP_TYPE));
    }
    static Map<String, Object> immutableMap(Map<String, Object> value) {
        return java.util.Collections.unmodifiableMap(new LinkedHashMap<>(value));
    }
    static List<Map<String, Object>> maps(List<?> values) {
        List<Map<String, Object>> result = new ArrayList<>(values.size());
        for (Object value : values) result.add(map(value));
        return List.copyOf(result);
    }
    static McpTool tool(Object value) {
        Map<String, Object> raw = map(value);
        return new McpTool(text(raw, "name"), text(raw, "title"), text(raw, "description"), object(raw, "inputSchema"),
                nullableObject(raw.get("outputSchema")), nullableObject(raw.get("annotations")), nullableObject(raw.get("_meta")));
    }
    static McpResource resource(Object value) {
        Map<String, Object> raw = map(value);
        return new McpResource(text(raw, "uri"), text(raw, "name"), text(raw, "title"), text(raw, "description"),
                text(raw, "mimeType"), nullableObject(raw.get("_meta")), raw);
    }
    static McpResourceTemplate resourceTemplate(Object value) {
        Map<String, Object> raw = map(value);
        return new McpResourceTemplate(text(raw, "uriTemplate"), text(raw, "name"), text(raw, "title"),
                text(raw, "description"), text(raw, "mimeType"), nullableObject(raw.get("_meta")), raw);
    }
    static McpPrompt prompt(Object value) {
        Map<String, Object> raw = map(value);
        Object args = raw.get("arguments");
        List<Map<String, Object>> arguments = args instanceof List<?> list ? maps(list) : List.of();
        return new McpPrompt(text(raw, "name"), text(raw, "title"), text(raw, "description"), arguments,
                nullableObject(raw.get("_meta")), raw);
    }
    static String text(Map<String, Object> raw, String key) {
        Object value = raw.get(key);
        return value == null ? null : value.toString();
    }
    @SuppressWarnings("unchecked")
    static Map<String, Object> object(Map<String, Object> raw, String key) {
        Object value = raw.get(key);
        if (!(value instanceof Map<?, ?> map)) return Map.of();
        return immutableMap((Map<String, Object>) map);
    }
    @SuppressWarnings("unchecked")
    static Map<String, Object> nullableObject(Object value) {
        if (!(value instanceof Map<?, ?> map)) return Map.of();
        return immutableMap((Map<String, Object>) map);
    }
}
