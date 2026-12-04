# Threat model

## Assets

- Credentials and tenant identity sent to MCP servers.
- Local process and filesystem permissions available to STDIO server processes.
- Integrity of explicit tool calls and their returned data.
- Availability of the Java application and independent server connections.

## Trust boundaries and threats

| Boundary | Threat | Mitigation in this release | Remaining exposure |
|---|---|---|---|
| Config file to process | Malformed YAML, duplicate/unknown keys, secret disclosure | Safe YAML loader, duplicate and property checks, env secret references, redacted diagnostics | File permissions and environment protection are operator responsibilities |
| Config to HTTP | Header injection, credential sent to wrong endpoint, invalid TLS | CR/LF validation, endpoint userinfo rejection, fixed endpoint, default TLS verification, redirects off | No origin allowlist, custom CA management is deployment-level |
| Config to STDIO | Arbitrary local process execution | Explicit `trusted: true`, separate executable/arguments, no shell | No OS sandbox or administrator-controlled executable allowlist |
| Caller to tool invocation | Unauthorized or accidental destructive call | Explicit server/tool/arguments, `McpExecutionPolicy` hook, no automatic execution/retry | Default policy allows all; application must configure rules and server ACLs |
| MCP server to caller | Malformed/large payload, server fault | Official SDK parsing, SDK response bounds, list page cap, timeouts, exception propagation | No application-wide request quota or backpressure policy |
| Logs and diagnostics | Token/argument/result leakage | Project log messages exclude values and diagnostic summaries redact credentials | SDK warnings and deployment logging configuration must be reviewed |
| Multi-server runtime | Credential or state crossing server boundary | Separate configured server, SDK client, transport and connection per ID | Tenant identity design remains application-specific |

## Abuse cases to validate

Review whether an MCP server offers destructive tools, whether authentication is correctly bound to a tenant, whether a compromised STDIO executable could use inherited process permissions, and whether remote content contains sensitive data that should not be returned to the caller. Perform security review and penetration testing in the target environment.
