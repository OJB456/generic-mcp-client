# Deployment runbook

1. Build with Java 21 using `./mvnw clean verify -Psbom`.
2. Review the SBOM and vulnerability scan outputs, then run the packaged JAR help and version smoke commands.
3. Install the runtime JAR under an account with no unnecessary privileges. The JAR does not bundle a JVM; deploy a supported Java 21 runtime.
4. Store server credentials in an enterprise secret manager. Set only required environment variables in the service process.
5. Mount a read-only server configuration with only reviewed MCP endpoints and process definitions. Keep `trusted: true` limited to approved STDIO binaries.
6. Use HTTPS endpoints with trusted certificates; configure enterprise CA roots through the JDK truststore if required.
7. Restrict outbound network routes to the configured MCP services, monitor process exit and application logs, and close `McpClientRuntime` during shutdown.
8. Retain the generated SBOM and SHA-256 checksums with release records.

Back up the non-secret configuration under normal change control. Recover credentials by re-provisioning from the secret manager; do not back up resolved environment values as plain text. No client-side state store exists. Validate identity-provider behavior, failover, resource limits and certificate rotation in the deployment environment before production use.
