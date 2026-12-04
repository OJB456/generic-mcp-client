# Contributing

Use Java 21 and the Maven Wrapper. Run `./mvnw clean verify -Psbom` before proposing a change. Changes to MCP protocol behavior must use the official MCP Java SDK, maintain the separate legacy and modern adapters, include an accurate compatibility note, and add coverage for the behavior changed.

Do not add vendor-native API integrations, LLMs, chatbot interfaces, or secret material. Keep MCP arguments and result payloads out of diagnostic logs. Update the configuration reference and protocol matrix when changing supported settings or profiles.
