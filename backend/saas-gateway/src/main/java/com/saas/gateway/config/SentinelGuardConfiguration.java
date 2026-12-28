package com.saas.gateway.config;

import com.alibaba.csp.sentinel.adapter.gateway.common.SentinelGatewayConstants;
import com.alibaba.csp.sentinel.adapter.gateway.common.rule.GatewayFlowRule;
import com.alibaba.csp.sentinel.adapter.gateway.common.rule.GatewayRuleManager;
import com.alibaba.csp.sentinel.adapter.gateway.sc.callback.GatewayCallbackManager;
import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRule;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRuleManager;
import com.alibaba.csp.sentinel.slots.block.degrade.circuitbreaker.CircuitBreakerStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.ServerResponse;

import javax.annotation.PostConstruct;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 在网关进程内加载 Sentinel 规则，避免依赖未鉴权的远程控制端口。
 */
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(SentinelGuardProperties.class)
public class SentinelGuardConfiguration {

    private final SentinelGuardProperties properties;

    @PostConstruct
    public void loadRules() {
        validateProperties();
        loadGatewayFlowRules();
        loadCircuitBreakerRules();
        configureBlockResponse();
    }

    private void loadGatewayFlowRules() {
        Set<GatewayFlowRule> rules = properties.getRouteQps().entrySet().stream()
                .filter(entry -> entry.getValue() != null && entry.getValue() > 0)
                .map(entry -> new GatewayFlowRule(entry.getKey())
                        .setResourceMode(SentinelGatewayConstants.RESOURCE_MODE_ROUTE_ID)
                        .setGrade(RuleConstant.FLOW_GRADE_QPS)
                        .setCount(entry.getValue())
                        .setIntervalSec(1L)
                        .setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT))
                .collect(Collectors.toCollection(LinkedHashSet::new));

        if (!rules.isEmpty() && !GatewayRuleManager.loadRules(rules)) {
            throw new IllegalStateException("Sentinel 网关限流规则加载失败");
        }
    }

    private void loadCircuitBreakerRules() {
        SentinelGuardProperties.CircuitBreaker config = properties.getCircuitBreaker();
        List<DegradeRule> rules = config.getResources().stream()
                .filter(resource -> resource != null && !resource.trim().isEmpty())
                .distinct()
                .map(resource -> new DegradeRule(resource)
                        .setGrade(CircuitBreakerStrategy.ERROR_RATIO.getType())
                        .setCount(config.getErrorRatio())
                        .setMinRequestAmount(config.getMinRequestAmount())
                        .setStatIntervalMs(config.getStatIntervalMs())
                        .setTimeWindow(config.getTimeWindowSeconds()))
                .collect(Collectors.toList());

        DegradeRuleManager.loadRules(rules);
    }

    private void configureBlockResponse() {
        GatewayCallbackManager.setBlockHandler((exchange, exception) -> ServerResponse
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(responseBody(429, "请求过于频繁，请稍后重试")));
    }

    private Map<String, Object> responseBody(int code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", code);
        body.put("msg", message);
        body.put("data", null);
        return body;
    }

    private void validateProperties() {
        SentinelGuardProperties.CircuitBreaker config = properties.getCircuitBreaker();
        if (config.getErrorRatio() <= 0D || config.getErrorRatio() > 1D) {
            throw new IllegalArgumentException("Sentinel 熔断异常比例必须大于 0 且不超过 1");
        }
        if (config.getMinRequestAmount() < 1 || config.getStatIntervalMs() < 1000
                || config.getTimeWindowSeconds() < 1) {
            throw new IllegalArgumentException("Sentinel 熔断统计参数必须为正数");
        }
    }
}
