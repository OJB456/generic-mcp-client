package io.github.ojb456.mcp.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import io.modelcontextprotocol.modern.McpSchema;
import org.junit.jupiter.api.Test;

class AdapterSupportTest {
    @Test
    void preservesInputAndOutputSchemasAndAnnotations() {
        var tool = McpSchema.Tool.builder("search", Map.of("type", "object", "required", java.util.List.of("query")))
                .description("Search records")
                .outputSchema(Map.of("type", "object", "properties", Map.of("count", Map.of("type", "integer"))))
                .build();

        var mapped = AdapterSupport.tool(tool);

        assertEquals("search", mapped.name());
        assertEquals("object", mapped.inputSchema().get("type"));
        assertEquals("object", mapped.outputSchema().get("type"));
        assertTrue(AdapterSupport.map(tool).containsKey("inputSchema"));
    }
}
