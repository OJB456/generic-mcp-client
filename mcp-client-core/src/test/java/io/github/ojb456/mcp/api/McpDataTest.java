package io.github.ojb456.mcp.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class McpDataTest {
    @Test
    @SuppressWarnings("unchecked")
    void toolSchemasAreDeeplyCopiedAndImmutable() {
        Map<String, Object> property = new LinkedHashMap<>();
        property.put("type", "string");
        List<String> required = new ArrayList<>(List.of("name"));
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("properties", new LinkedHashMap<>(Map.of("name", property)));
        schema.put("required", required);

        McpTool tool = new McpTool("example", null, null, schema, null, null, null);
        property.put("type", "integer");
        required.add("other");

        Map<?, ?> properties = (Map<?, ?>) tool.inputSchema().get("properties");
        Map<?, ?> name = (Map<?, ?>) properties.get("name");
        assertEquals("string", name.get("type"));
        assertEquals(List.of("name"), tool.inputSchema().get("required"));
        assertThrows(UnsupportedOperationException.class, () -> ((List<Object>) tool.inputSchema().get("required")).add("other"));
        assertThrows(UnsupportedOperationException.class, () -> ((Map<Object, Object>) name).put("type", "integer"));
    }
}
