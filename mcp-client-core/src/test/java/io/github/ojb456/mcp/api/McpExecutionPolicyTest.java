package io.github.ojb456.mcp.api;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;

import org.junit.jupiter.api.Test;

class McpExecutionPolicyTest {
    @Test
    void denyAllRejectsToolCallsAndAllowAllPermitsExplicitPolicies() {
        assertThrows(SecurityException.class, () -> McpExecutionPolicy.denyAll()
                .authorize("server-a", "update_record", Map.of("id", "1")));
        assertDoesNotThrow(() -> McpExecutionPolicy.allowAll()
                .authorize("server-a", "read_record", Map.of("id", "1")));
    }
}
