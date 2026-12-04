package io.github.ojb456.mcp.internal;

import java.util.List;
import java.util.Map;

import io.github.ojb456.mcp.api.McpExecutionPolicy;
import io.github.ojb456.mcp.api.McpPrompt;
import io.github.ojb456.mcp.api.McpResource;
import io.github.ojb456.mcp.api.McpResourceTemplate;
import io.github.ojb456.mcp.api.McpResult;
import io.github.ojb456.mcp.api.McpServerInfo;
import io.github.ojb456.mcp.api.McpTool;

interface ProtocolAdapter extends AutoCloseable {
    McpServerInfo serverInfo();
    List<McpTool> listTools();
    McpResult callTool(String name, Map<String, Object> arguments);
    List<McpResource> listResources();
    List<McpResourceTemplate> listResourceTemplates();
    McpResult readResource(String uri);
    List<McpPrompt> listPrompts();
    McpResult getPrompt(String name, Map<String, String> arguments);
    McpServerInfo healthCheck();
    void authorize(String name, Map<String, Object> arguments);
    @Override void close();
}
