# Authentication

The SDK transports support request header customization, and the configuration currently supplies static headers. A common setup is a bearer token resolved from a deployment environment variable:

```yaml
headers:
  Authorization: "Bearer ${ENV:CRM_MCP_ACCESS_TOKEN}"
```

The secret is not stored in YAML, printed by diagnostics or included in project logs. Use a short-lived token and a secret manager to set the environment at process start. The configured token is isolated to the server whose config contains it.

The first release does not acquire, refresh or revoke OAuth/OIDC tokens. It does not implement client credentials, device login or an identity-provider-specific flow. Applications that need refresh should supply a credential provider at the application boundary and update the per-server configuration/transport through an integration layer, or add a focused provider module. Avoid putting credentials in endpoint userinfo or CLI arguments.

STDIO environment variables are passed only to the child process environment created by the official SDK. The SDK inherits its documented safe platform environment subset and merges the configured values. Configure the minimum environment required by the executable.
