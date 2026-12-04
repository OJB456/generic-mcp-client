# Transports

## STDIO

Set `transport.type: STDIO`, an absolute `command` path, a separate `args` list, optional child `environment`, and `trusted: true`. The SDK builds a process invocation directly and does not use a shell. The modern SDK transport captures stderr separately; this client omits stderr contents from logs. The SDK terminates the child when the connection closes and uses a bounded shutdown interval. The SDK currently provides no separate configurable startup-process timeout; the first protocol exchange is bounded by the configured request timeout.

## Streamable HTTP

Use a full MCP endpoint URL, normally HTTPS. The official SDK's JDK `HttpClient` transports implement profile-specific wire behavior. `connectTimeoutSeconds` bounds connection establishment; `requestTimeoutSeconds` bounds protocol exchanges. TLS certificate validation and hostname checks use JDK defaults. No custom trust-all SSL context is provided. The Java HTTP client does not follow redirects by default.

Headers are added through the SDK's customization hook. A configured bearer or API key is sent only to the configured endpoint. Modern MCP controls protocol headers; custom configuration cannot override them. Application-level retries for calls whose server-side outcome is unknown are deliberately not performed.

## Legacy SSE

`LEGACY_SSE` is available only with `LEGACY_2025_11_25`. It exists for interoperability with earlier servers and is deprecated by the SDK in favor of Streamable HTTP. It is not a modern profile transport.
