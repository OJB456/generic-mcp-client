# API reference

Package: `io.github.ojb456.mcp.api`.

- `McpClientRuntime.builder().configuration(Path).executionPolicy(...).build()` loads the validated registry and manages live connections.
- `McpClientRuntime.connect(serverId)` returns a cached connection for that server within the runtime.
- `McpServerConnection.listTools()` discovers all pages; `inspectTool(name)` returns schema and metadata.
- `callTool(name, arguments)` invokes the selected tool after `McpExecutionPolicy.authorize` succeeds.
- Runtime builders deny tool calls by default; provide an explicit policy. `McpExecutionPolicy.allowAll()` is available for applications that intentionally authorize every call.
- `listResources`, `listResourceTemplates`, `readResource(uri)`, `listPrompts` and `getPrompt(name, stringArguments)` expose the corresponding MCP features.
- `healthCheck()` sends `ping` for legacy, and a fresh `server/discover` for modern.
- `listToolsAsync`, `callToolAsync`, `readResourceAsync` and `getPromptAsync` are `CompletableFuture` convenience methods over the synchronous SDK adapter. They use the common pool; applications needing isolation should dispatch these operations on their own executor.
- `McpResult.value()` returns a complete JSON-shaped result map. `isError()` checks the MCP tool result flag; an `isError` tool result is a protocol result, not a transport exception.
- `close()` shuts down the selected transport and, for legacy, the SDK session.

The facade deliberately does not expose volatile SDK-specific classes. JSON Schema is retained as a map for inspection. The MCP server remains authoritative for its schema enforcement. MCP server application errors, transport errors and protocol errors are propagated as runtime exceptions with the original failure as the cause; logs omit argument and result content.
