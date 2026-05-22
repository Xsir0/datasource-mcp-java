package com.databasemcp.web;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> mcp = new LinkedHashMap<>();
        mcp.put("streamable_http", "/mcp");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("status", "ok");
        body.put("service", "database-mcp");
        body.put("mcp", mcp);
        return ResponseEntity.ok(body);
    }
}
