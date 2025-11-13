package com.sohamkamani.mcp_shopping_list;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;

import java.util.Map;
import java.util.List;
import java.util.HashMap;

@RestController
@RequestMapping("/mcp")
public class McpController {

    private final WeatherService weatherService;

    public McpController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> handleMcp(@RequestBody Map<String, Object> request) {
        System.out.println("📩 Received MCP request: " + request);

        Object id = request.get("id");
        String method = (String) request.get("method");

        if (method == null) {
            return buildError(id, 400, "Missing 'method' in request");
        }

        try {
            switch (method) {
                // ✅ Step 1: Gemini always calls this first
                case "initialize": {
                    Map<String, Object> initResult = new HashMap<>();
                    initResult.put("protocolVersion", "2024-11-05");
                    initResult.put("serverInfo", Map.of(
                            "name", "spring-ai-weather-tool",
                            "version", "1.0.0"
                    ));
                    initResult.put("capabilities", Map.of("tools", Map.of()));
                    return buildResult(id, initResult);
                }

                // ✅ Step 2: Gemini calls this to list tools
                case "tools/list":
                case "get_capabilities": {
                    Map<String, Object> toolSchema = new HashMap<>();
                    toolSchema.put("type", "object");
                    toolSchema.put("properties", Map.of("city", Map.of("type", "string")));
                    toolSchema.put("required", List.of("city"));

                    Map<String, Object> getWeatherTool = new HashMap<>();
                    getWeatherTool.put("name", "getWeather");
                    getWeatherTool.put("description", "Get the current weather for a given city.");
                    getWeatherTool.put("inputSchema", toolSchema);

                    Map<String, Object> toolsResult = Map.of("tools", List.of(getWeatherTool));
                    return buildResult(id, toolsResult);
                }

                // ✅ Step 3: Gemini uses this to execute tools
                case "tools/call": {
                    Map<String, Object> params = (Map<String, Object>) request.get("params");
                    if (params == null) return buildError(id, 400, "Missing 'params'");

                    String toolName = (String) params.get("name");
                    Map<String, Object> args = (Map<String, Object>) params.get("arguments");
                    if (toolName == null) return buildError(id, 400, "Missing tool name");

                    if ("getWeather".equals(toolName)) {
                        String city = (String) args.get("city");
                        if (city == null) return buildError(id, 400, "Missing 'city' argument");

                        String weather = weatherService.getWeather(city);
                        Map<String, Object> content = Map.of(
                                "type", "text",
                                "text", weather
                        );
                        return buildResult(id, Map.of("content", List.of(content)));
                    }

                    return buildError(id, 404, "Unknown tool: " + toolName);
                }

                default:
                    return buildError(id, 404, "Unknown method: " + method);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return buildError(id, 500, "Internal Server Error: " + e.getMessage());
        }
    }

    // ✅ JSON-RPC success response
    private ResponseEntity<Map<String, Object>> buildResult(Object id, Map<String, Object> result) {
        Map<String, Object> response = new HashMap<>();
        response.put("jsonrpc", "2.0");
        response.put("id", id);
        response.put("result", result);
        return ResponseEntity.ok(response);
    }

    // ✅ JSON-RPC error response (null-safe)
    private ResponseEntity<Map<String, Object>> buildError(Object id, int code, String message) {
        Map<String, Object> error = new HashMap<>();
        error.put("code", code);
        error.put("message", message);

        Map<String, Object> response = new HashMap<>();
        response.put("jsonrpc", "2.0");
        response.put("id", id);
        response.put("error", error);

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<String> testMcp() {
        return ResponseEntity.ok("MCP endpoint is live now..Working fine");
    }
}
