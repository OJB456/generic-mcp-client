package io.github.ojb456.mcp.api;

import java.util.List;
import java.util.Map;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/** Prompt metadata and its declared arguments. */
@SuppressFBWarnings(value = "EI_EXPOSE_REP", justification = "All exposed JSON values are recursively copied into immutable containers by McpData.")
public record McpPrompt(String name, String title, String description, List<Map<String, Object>> arguments,
                        Map<String, Object> metadata, Map<String, Object> raw) {
    public McpPrompt {
        arguments = arguments == null ? List.of() : arguments.stream().map(McpData::immutableMap).toList();
        metadata = McpData.immutableMap(metadata);
        raw = McpData.immutableMap(raw);
    }
}
