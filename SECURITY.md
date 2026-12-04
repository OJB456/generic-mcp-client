# Security policy

Report suspected vulnerabilities privately through the GitHub Security Advisories feature for this repository. Do not file public issues containing exploit details or credentials.

The client validates TLS certificates with the JDK defaults, rejects remote cleartext HTTP, limits header configuration and redacts request arguments/results from its own logs. STDIO processes require explicit `trusted: true` configuration and are launched as an executable plus an argument list without a shell. Secrets should be supplied through environment references and managed by the deployment's secret store.

This project has not received an independent security audit or penetration test. Operators must review each STDIO executable and MCP server, scope credentials to least privilege, and validate OAuth/identity-provider and network policies in their own environment. See [the threat model](docs/threat-model.md).
