package io.github.ojb456.mcp.api;

import java.util.Map;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/** Complete wire-shaped result returned by a server operation. */
@SuppressFBWarnings(value = "EI_EXPOSE_REP", justification = "All exposed JSON values are recursively copied into immutable containers by McpData.")
public record McpResult(Map<String, Object> value) {
    public McpResult { value = McpData.immutableMap(value); }
    public boolean isError() { return Boolean.TRUE.equals(value.get("isError")); }
}
