# Generic MCP Client — Java Enterprise Edition

Configuration-driven Java 21 client for explicitly connecting to multiple independent Model Context Protocol (MCP) servers. It discovers each server's tools, resources, templates and prompts, invokes selected operations with caller-supplied arguments, and returns the server's complete result. It contains no LLM, chatbot, agent loop or vendor API connector.

MCP defines how an MCP client talks to an MCP server. A Salesforce, SAP, Jira, database or other enterprise service must be exposed by an MCP server or adapter; this client does not call those native APIs directly.

## Capabilities

- Multiple independently configured server connections with isolated transport state.
- Official MCP Java SDK adapters for legacy session based `2025-11-25` and modern stateless `2026-07-28` profiles.
- STDIO and Streamable HTTP for both protocol profiles; legacy SSE is an optional compatibility transport for the legacy profile.
- Tool, resource, resource template and prompt discovery with SDK pagination support.
- Explicit tool calls, resource reads, prompt retrieval and complete result metadata.
- Sync API plus `CompletableFuture` entry points for the common operations.
- Secure-by-default HTTP TLS verification, loopback-only cleartext HTTP, environment-backed secrets, STDIO trust opt-in, bounded timeouts and redacted operational logs.
- Picocli standalone CLI and shaded executable JAR.

## Requirements and build

- Java 21 LTS.
- Maven Wrapper (Maven 3.10.2).
- Official MCP Java SDK 2.2.0.

```powershell
./mvnw.cmd clean verify -Psbom
```

The build produces `mcp-client-core/target/mcp-client-core-1.0.0.jar` and `mcp-client-cli/target/generic-mcp-client-1.0.0-all.jar`. Run the CLI with `java -jar mcp-client-cli/target/generic-mcp-client-1.0.0-all.jar --help`.

To create the requested release layout and checksums after verification, run `scripts/package-dist.ps1`. It copies the JARs, configuration template, SBOM and checksums into `dist/`.

## Quick start

Copy `config/mcp-client.example.yaml` to a local file and configure a real MCP server. For remote servers, use `https://` and store credentials outside the file. The `${ENV:NAME}` syntax reads a secret from the environment. For STDIO, configure an absolute executable path and separate argument list and set `trusted: true` only after reviewing the executable and its arguments.

```powershell
$env:MCP_ENTERPRISE_TOKEN = 'provide-the-token-in-your-secret-store'
./mvnw.cmd -pl mcp-client-cli -am package
java -jar mcp-client-cli/target/generic-mcp-client-1.0.0-all.jar -c config/servers.yaml config validate
java -jar mcp-client-cli/target/generic-mcp-client-1.0.0-all.jar -c config/servers.yaml tools list modern-enterprise
java -jar mcp-client-cli/target/generic-mcp-client-1.0.0-all.jar -c config/servers.yaml tools inspect modern-enterprise search_records
java -jar mcp-client-cli/target/generic-mcp-client-1.0.0-all.jar -c config/servers.yaml tools call modern-enterprise search_records --args-file request.json
```

`--args` is convenient for non-sensitive values but shell history and process listings can retain it. Use `--args-file` or `--args-file -` for sensitive tool arguments. Credential values are never accepted as command-line options.

Tool calls are denied by default in the Java API unless an application supplies an `McpExecutionPolicy`. The CLI permits a tool only when the server explicitly marks it read-only and non-destructive; write-capable or unclassified tools require `--authorize` after the operator reviews the tool description and schema. Server annotations are advisory, so use scoped server credentials and application policy for sensitive operations.

## Java API

```java
try (McpClientRuntime runtime = McpClientRuntime.builder()
        .configuration(Path.of("config/servers.yaml"))
        .executionPolicy((server, tool, args) -> {
            if (tool.startsWith("admin_")) throw new SecurityException("Administrative tools are disabled");
        })
        .build()) {
    McpServerConnection connection = runtime.connect("modern-enterprise");
    for (McpTool tool : connection.listTools()) {
        System.out.println(tool.name() + " " + tool.inputSchema());
    }
    McpResult result = connection.callTool("search_records", Map.of("query", "example"));
    System.out.println(result.value());
}
```

The public API is in `io.github.ojb456.mcp.api`. `McpResult.value()` contains the SDK mapped MCP result, including content blocks, structured content, metadata and `isError` when returned. The caller is responsible for interpreting a tool result where `isError` is true.

## CLI commands

```text
config validate
server list | connect SERVER_ID | disconnect SERVER_ID | status
tools list SERVER_ID
tools inspect SERVER_ID TOOL_NAME
tools call SERVER_ID TOOL_NAME [--args JSON | --args-file PATH] [--authorize]
resources list SERVER_ID
resources templates SERVER_ID
resources read SERVER_ID URI
prompts list SERVER_ID
prompts get SERVER_ID PROMPT_NAME [--args JSON | --args-file PATH]
doctor
diagnostics
```

Use `--json` for JSON output, `--config` (or `-c`) for a configuration file, `--help` for command help and `--version` for version information. Each CLI process owns and closes its connections before it exits. `server status` checks configured servers independently; a failed server does not prevent checks of the others.

## Protocol and transport compatibility

| Profile | SDK path | Transports | Lifecycle and discovery | Known limits |
|---|---|---|---|---|
| `LEGACY_2025_11_25` | Official legacy SDK client | STDIO, Streamable HTTP, deprecated SSE | `initialize`, version negotiation, capabilities, session, ping | SDK negotiates supported earlier legacy revisions; legacy-only client request handlers are not exposed by the public facade yet |
| `MODERN_2026_07_28` | Official `io.modelcontextprotocol.modern` client | STDIO, Streamable HTTP | Stateless `server/discover`; no initialization or session | SDK 2.2.0 does not implement client-side roots, sampling, MCP logging or extension support; health uses a fresh `server/discover`, since modern MCP has no ping |

Both adapters preserve tool schemas/results and support protocol pagination. The SDK's modern API may change before 3.0. OAuth token acquisition and refresh are not built in; provide short lived credentials through the configured HTTP headers or implement an application credential provider around the library. There is no automatic retry of a tool call after its outcome may be unknown.

## Configuration

See [configuration guide](docs/configuration.md), [authentication guide](docs/authentication.md), [transport guide](docs/transports.md) and [security guide](docs/security.md). Config keys are strict and unknown keys fail validation. `LEGACY_SSE` is rejected for a modern profile. STDIO requires explicit `trusted: true`. Remote cleartext HTTP is rejected; loopback HTTP is allowed for local development. Header names are limited to a conservative allowlist plus `X-*`, and CR/LF header values are rejected.

## Development and limitations

Build and test with `./mvnw clean verify -Psbom`. CI runs Maven verification, Checkstyle, Enforcer dependency convergence, JaCoCo, shaded-JAR smoke checks, CycloneDX SBOM generation and GitHub dependency review on pull requests. See [development](docs/development.md), [architecture](docs/architecture.md), [protocol matrix](docs/protocol-compatibility.md), [API notes](docs/api-reference.md), [threat model](docs/threat-model.md) and [production readiness](docs/production-readiness.md).

This release has not undergone external penetration testing, enterprise IdP validation, infrastructure-specific validation, or performance/memory benchmarking. Do not treat the project as security certified. The current CLI emits one operation per process, and the core's asynchronous convenience methods use the common ForkJoin pool; callers with isolation requirements should schedule them on their own executor. Tool JSON Schema is preserved for inspection and passed through to the MCP server; the client does not independently validate every JSON Schema dialect before transmission.

## License

Apache License 2.0. See [LICENSE](LICENSE).
