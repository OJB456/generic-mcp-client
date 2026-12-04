package io.github.ojb456.mcp.api;

import java.util.Map;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/** Negotiated or discovered server protocol metadata. */
@SuppressFBWarnings(value = "EI_EXPOSE_REP", justification = "All exposed JSON values are recursively copied into immutable containers by McpData.")
public record McpServerInfo(String serverId, String protocolProfile, String protocolVersion,
                            String name, String version, String instructions,
                            Map<String, Object> capabilities, Map<String, Object> metadata) {
    public McpServerInfo { capabilities = McpData.immutableMap(capabilities); metadata = McpData.immutableMap(metadata); }
}
