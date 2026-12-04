# Security

## Defaults implemented

- JDK TLS certificate and hostname validation remain enabled.
- Remote cleartext HTTP is rejected; loopback cleartext HTTP is allowed for local development.
- Endpoint userinfo is rejected. Redirect following is not enabled by the SDK transport's default JDK `HttpClient`.
- Header names are allowlisted and header injection via CR/LF is rejected.
- Secrets can be referenced from environment variables and are redacted from config `toString` and diagnostics.
- Tool arguments and complete MCP results are not included in project audit log events.
- STDIO execution is opt-in per configured server and uses an executable plus arguments without a shell.
- List operations have a 100-page cap; the SDK transport bounds individual response bodies.
- Tool execution can be gated by an application-provided `McpExecutionPolicy`.
- The Java API denies tool calls by default. The CLI allows only tools explicitly annotated as read-only and non-destructive; write-capable or unclassified tools require `--authorize` for that invocation.
- Failed servers are isolated in the runtime and CLI status check.

## Operator requirements

Review each MCP server's tool descriptions and schemas before allowing execution. MCP annotations are server supplied and are not a security boundary. Scope credentials to the minimum server capabilities and protect local configuration and environment. Treat STDIO server packages as executable code. Put remote MCP endpoints behind enterprise network controls and validate the server's OAuth/resource-server requirements. Review tenant isolation when one runtime serves multiple tenants; configure one scoped server credential per connection.

The application does not provide OAuth flows/token rotation, server-side authorization, a process sandbox, a configurable executable allowlist, argument-level JSON Schema validation, rate limiting, metrics export, or an audit database in this release. Supply these at the deployment/application layer. No security certification or penetration test has been performed.
