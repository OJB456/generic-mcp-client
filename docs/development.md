# Development

Use JDK 21 and the Maven Wrapper. Root modules are `mcp-client-core` and `mcp-client-cli`. The core depends on the official MCP Java SDK `mcp` artifact 2.2.0 and exposes stable facade records/interfaces. Legacy and modern SDK types are kept in separate package-private adapters.

```powershell
./mvnw.cmd clean verify -Psbom
./mvnw.cmd -pl mcp-client-cli -am package
java -jar mcp-client-cli/target/generic-mcp-client-1.0.0-all.jar --help
```

Checkstyle rejects wildcard and redundant imports; Maven Enforcer requires JDK 21, Maven 3.10.x and dependency convergence. JaCoCo emits module reports under `target/site/jacoco`. Activate `-Psbom` to generate the aggregate CycloneDX JSON SBOM. The CI workflow runs verification, package smoke checks and GitHub dependency review for pull requests.

Test reports go to each module's `target/surefire-reports`. The local validation ran 13 unit/CLI tests and two SDK-backed protocol integration scenarios covering both protocol profiles over STDIO and Streamable HTTP. This is not a complete protocol conformance suite, vulnerability scan, penetration test or performance check; see the production-readiness report for the exact scope.
