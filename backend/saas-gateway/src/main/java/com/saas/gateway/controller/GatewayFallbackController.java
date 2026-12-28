package com.saas.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 下游服务熔断时由网关内部转发到此处，统一返回暂不可用响应。
 */
@RestController
public class GatewayFallbackController {

    @RequestMapping("/_gateway/fallback")
    public ResponseEntity<Map<String, Object>> fallback() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", 503);
        body.put("msg", "服务暂不可用，请稍后重试");
        body.put("data", null);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(body);
    }
}
