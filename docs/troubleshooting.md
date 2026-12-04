# Troubleshooting

Run `config validate` first. It checks YAML, required profile/transport fields, header rules, trust flags and environment references without opening a connection.

- `Unknown MCP server id`: compare the requested ID to `server list`.
- `protocol profile ...`: set the exact generation expected by the server. No auto-detection is performed.
- Connection timeout: check DNS, firewall, endpoint, TLS and `connectTimeoutSeconds`.
- HTTP 401/403: provide a valid server-specific credential. The current client does not refresh OAuth tokens.
- HTTP cleartext rejected: use HTTPS for remote endpoints. HTTP is intentionally limited to loopback.
- STDIO startup failure: verify the executable is installed and trusted, the argument list is correct, required child environment is set, and stderr is clean of protocol output.
- Missing tool/resource/prompt: discover that capability from the selected MCP server; the client does not invent server capabilities.
- `isError: true`: the server completed the protocol operation with a tool-level error. Inspect the returned MCP content and structured result.
- Timeout/response lost after a tool call: the server may have acted. The client does not retry; inspect the remote system before manually repeating a non-idempotent operation.

CLI error output intentionally avoids raw response bodies and tokens. Set `-Dorg.slf4j.simpleLogger.defaultLogLevel=debug` only when using a safe local test server; debug logs can include SDK diagnostic details.
