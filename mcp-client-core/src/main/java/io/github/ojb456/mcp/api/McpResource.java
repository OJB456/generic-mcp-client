package io.github.ojb456.mcp.api;

import java.util.Map;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/** Resource metadata returned by an MCP server. */
@SuppressFBWarnings(value = "EI_EXPOSE_REP", justification = "All exposed JSON values are recursively copied into immutable containers by McpData.")
public record McpResource(String uri, String name, String title, String description, String mimeType,
                          Map<String, Object> metadata, Map<String, Object> raw) {
    public McpResource { metadata = McpData.immutableMap(metadata); raw = McpData.immutableMap(raw); }
}
