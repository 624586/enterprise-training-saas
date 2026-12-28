package com.saas.gateway.filter.factory;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.client.circuitbreaker.ReactiveCircuitBreakerFactory;
import org.springframework.cloud.gateway.filter.factory.SpringCloudCircuitBreakerFilterFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.DispatcherHandler;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

/**
 * 将 Spring Cloud Gateway 的 CircuitBreaker 路由配置接到 Sentinel Reactive CircuitBreaker。
 */
@Component
public class SentinelCircuitBreakerGatewayFilterFactory extends SpringCloudCircuitBreakerFilterFactory {

    public SentinelCircuitBreakerGatewayFilterFactory(
            ReactiveCircuitBreakerFactory<?, ?> reactiveCircuitBreakerFactory,
            ObjectProvider<DispatcherHandler> dispatcherHandlerProvider) {
        super(reactiveCircuitBreakerFactory, dispatcherHandlerProvider);
    }

    @Override
    protected Mono<Void> handleErrorWithoutFallback(Throwable throwable, boolean resumeWithoutError) {
        if (resumeWithoutError) {
            return Mono.empty();
        }
        return Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "服务暂不可用，请稍后重试", throwable));
    }
}
