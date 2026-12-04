# Protocol compatibility

The project pins the official MCP Java SDK to stable version 2.2.0. The SDK documents support for both the 2025-11-25 legacy generation and the stateless 2026-07-28 generation in separate packages. The profile is required in configuration; no request-based auto-detection is attempted.

| Profile | SDK implementation | Transports | Lifecycle | Implemented client features | Limitations |
|---|---|---|---|---|---|
| `LEGACY_2025_11_25` | `io.modelcontextprotocol.client.McpClient` | SDK STDIO, SDK Streamable HTTP, SDK SSE (deprecated) | `initialize`, negotiated legacy version, session, `ping` | Tools and calls, resource list/read/templates, prompt list/get, metadata, progress logs, pagination, shutdown | SDK supports earlier legacy revisions; application callback APIs for elicitation, roots and sampling are not surfaced in the first public facade |
| `MODERN_2026_07_28` | `io.modelcontextprotocol.modern.client.McpClient` | SDK STDIO, SDK Streamable HTTP | Stateless `server/discover`, per-request version metadata, no `initialize` or session | Tools and calls, resource list/read/templates, prompt list/get, metadata, progress, subscriptions at SDK level, pagination | SDK 2.2.0 client reports no roots/sampling/logging/extensions support. Subscription listening and modern elicitation callbacks are not exposed in this facade. Health checks use a fresh `server/discover` request because this revision has no ping. |

## Transport matrix

| Transport | Legacy profile | Modern profile | Notes |
|---|---:|---:|---|
| STDIO | Yes | Yes | Executable and arguments passed separately; configuration must explicitly set `trusted: true`; SDK owns child lifecycle and stderr stream. |
| Streamable HTTP | Yes | Yes | JDK `HttpClient` implementations from the SDK, verified TLS defaults, connect and exchange timeouts, environment-backed custom headers. |
| Legacy SSE | Optional | No | Deprecated SDK compatibility transport; new deployments should use Streamable HTTP. |

SDK references: [release notes](https://github.com/modelcontextprotocol/java-sdk/releases/tag/v2.2.0), [SDK overview](https://java.sdk.modelcontextprotocol.io/latest/overview/), [legacy client](https://java.sdk.modelcontextprotocol.io/latest/client/), [modern client](https://java.sdk.modelcontextprotocol.io/latest/client-modern/).
