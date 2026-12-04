# Configuration

The CLI defaults to `config/mcp-client.yaml`; use `--config`/`-c` to select another YAML file. The parser uses SnakeYAML's safe constructor, rejects duplicate keys and unknown properties, validates IDs and endpoint schemes, and requires at least one server.

```yaml
servers:
  - id: records
    protocolProfile: LEGACY_2025_11_25
    requestTimeoutSeconds: 30
    connectTimeoutSeconds: 5
    transport:
      type: STREAMABLE_HTTP
      endpoint: https://mcp.example.com/mcp
    headers:
      Authorization: "Bearer ${ENV:RECORDS_MCP_TOKEN}"

  - id: local-files
    protocolProfile: MODERN_2026_07_28
    transport:
      type: STDIO
      command: C:/Program Files/Java/jdk-21/bin/java.exe
      args: ["-jar", "C:/opt/mcp/files.jar"]
      environment:
        SERVICE_TOKEN: "${ENV:FILES_TOKEN}"
      trusted: true
```

Supported server properties are `id`, `protocolProfile`, `transport`, `headers`, `requestTimeoutSeconds` and `connectTimeoutSeconds`. The profile values are exactly `LEGACY_2025_11_25` or `MODERN_2026_07_28`. A transport has a `type` plus an `endpoint` for HTTP or an absolute `command` path, separate `args`, optional `environment` and `trusted` for STDIO.

HTTP transport types are `STREAMABLE_HTTP` and `LEGACY_SSE`; `LEGACY_SSE` is rejected with modern profile. Standard remote endpoints must use HTTPS. Plain HTTP is permitted only for localhost/loopback test endpoints. Userinfo in endpoint URLs is rejected.

`headers` supports standard `Authorization`, `Accept`, `Content-Type`, `X-Api-Key`, `X-Tenant-Id`, `User-Agent` and other `X-*` headers. MCP protocol, host and content-length headers cannot be overridden. Header values containing CR or LF fail validation. Use `${ENV:NAME}` for environment substitution; a missing variable fails validation without displaying its value. Keep local credential configuration out of source control.

`trusted: true` is an explicit policy assertion that the configured local executable and arguments have been reviewed. It is not a sandbox or executable allowlist. Never interpolate untrusted input into an executable or argument.
