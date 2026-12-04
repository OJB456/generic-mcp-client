package io.github.ojb456.mcp.api;

import java.util.Map;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/** Tool metadata returned by an MCP server, including its JSON Schema documents. */
@SuppressFBWarnings(value = "EI_EXPOSE_REP", justification = "All exposed JSON values are recursively copied into immutable containers by McpData.")
public record McpTool(String name, String title, String description, Map<String, Object> inputSchema,
                      Map<String, Object> outputSchema, Map<String, Object> annotations,
                      Map<String, Object> metadata) {
    public McpTool {
        inputSchema = McpData.immutableMap(inputSchema);
        outputSchema = McpData.immutableMap(outputSchema);
        annotations = McpData.immutableMap(annotations);
        metadata = McpData.immutableMap(metadata);
    }
}
