# Architecture

```mermaid
flowchart TD
  App[Java caller or CLI] --> API[Public runtime and connection API]
  API --> Registry[Configuration-backed server registry]
  Registry --> Factory[Explicit protocol profile selection]
  Factory --> Legacy[Legacy SDK adapter]
  Factory --> Modern[Modern SDK adapter]
  Legacy --> LegacySDK[Official MCP Java SDK legacy client]
  Modern --> ModernSDK[Official MCP Java SDK modern client]
  LegacySDK --> LegacyTransports[STDIO / Streamable HTTP / deprecated SSE]
  ModernSDK --> ModernTransports[STDIO / Streamable HTTP]
  LegacyTransports --> Server1[MCP server A]
  ModernTransports --> Server2[MCP server B]
```

Each configured server ID maps to one independent connection object. `McpClientRuntime` memoizes an open connection by ID and closes connections independently. The SDK handles MCP JSON-RPC, serialization, pagination mechanics, protocol lifecycle and transport framing. The public facade maps SDK result records into documented Java records and result maps.

## Connection sequence

```mermaid
sequenceDiagram
  participant Caller
  participant Runtime as McpClientRuntime
  participant Factory as ConnectionFactory
  participant SDK as Official SDK adapter
  participant Server as Selected MCP server
  Caller->>Runtime: connect(serverId)
  Runtime->>Factory: validated server + explicit profile
  Factory->>SDK: create profile-specific client and transport
  alt legacy profile
    SDK->>Server: initialize / negotiate session
  else modern profile
    SDK->>Server: server/discover (no session)
  end
  Server-->>SDK: protocol version, capabilities, server metadata
  SDK-->>Caller: McpServerConnection
```

## Tool call

```mermaid
sequenceDiagram
  participant App as Application
  participant Conn as McpServerConnection
  participant Policy as McpExecutionPolicy
  participant SDK as SDK client
  participant Server as Explicitly selected MCP server
  App->>Conn: callTool(name, explicit arguments)
  Conn->>Policy: authorize(serverId, name, arguments)
  Policy-->>Conn: allow or throw
  Conn->>SDK: protocol-specific tools/call
  SDK->>Server: tools/call
  Server-->>SDK: MCP result (including isError/content/metadata)
  SDK-->>App: McpResult with complete mapped value
```

## Multiple servers

```mermaid
flowchart LR
  Runtime --> A[Connection A: profile + credentials + state]
  Runtime --> B[Connection B: profile + credentials + state]
  Runtime --> C[Connection C: profile + credentials + state]
  A --> SA[MCP server A]
  B --> SB[MCP server B]
  C --> SC[MCP server C]
```

Protocol types do not cross adapter boundaries. A failed connection is reported to the caller while existing connections stay open. The CLI creates a runtime for one command and closes it before exit.
