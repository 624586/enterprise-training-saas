package com.saas.gateway.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 网关 Sentinel 限流与熔断参数。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "saas.gateway.sentinel")
public class SentinelGuardProperties {

    /** 按 Gateway route id 设置每秒请求上限。 */
    private Map<String, Integer> routeQps = new LinkedHashMap<>();

    /** Sentinel 熔断规则。 */
    private CircuitBreaker circuitBreaker = new CircuitBreaker();

    @Getter
    @Setter
    public static class CircuitBreaker {

        /** 与 Gateway CircuitBreaker filter 的 name 一一对应。 */
        private List<String> resources = new ArrayList<>();

        /** 统计窗口内的异常比例阈值。 */
        private double errorRatio = 0.5D;

        /** 达到熔断判断所需的最小请求数。 */
        private int minRequestAmount = 10;

        /** Sentinel 熔断统计窗口，单位毫秒。 */
        private int statIntervalMs = 10000;

        /** 熔断打开时间，单位秒。 */
        private int timeWindowSeconds = 10;
    }
}
