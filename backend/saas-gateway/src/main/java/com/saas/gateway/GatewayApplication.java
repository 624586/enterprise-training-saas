package com.saas.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * 网关服务启动类。
 * <p>统一入口：路由转发、鉴权、跨域、请求头透传（user-info / tenant-id）。</p>
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    /** 服务发现 WebClient，用于内部权限校验。 */
    @Bean
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }

    /** 登录限流只使用 TCP 连接的来源地址，不采信客户端可伪造的转发头。 */
    @Bean
    public KeyResolver remoteAddressKeyResolver() {
        return exchange -> Mono.justOrEmpty(exchange.getRequest().getRemoteAddress())
                .map(address -> address.getAddress() == null
                        ? address.getHostString()
                        : address.getAddress().getHostAddress())
                .filter(StringUtils::hasText)
                .defaultIfEmpty("unknown");
    }
}
