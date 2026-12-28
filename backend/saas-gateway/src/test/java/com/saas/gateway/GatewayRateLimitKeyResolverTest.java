package com.saas.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GatewayRateLimitKeyResolverTest {

    private final KeyResolver keyResolver = new GatewayApplication().remoteAddressKeyResolver();

    @Test
    void usesSocketAddressAndIgnoresForwardedAddressHeaders() {
        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/as/auth/login")
                        .remoteAddress(new InetSocketAddress("192.0.2.10", 12345))
                        .header("X-Forwarded-For", "203.0.113.8")
                        .build());

        assertEquals("192.0.2.10", keyResolver.resolve(exchange).block());
    }

    @Test
    void returnsFallbackWhenSocketAddressIsMissing() {
        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/as/auth/login").build());

        assertEquals("unknown", keyResolver.resolve(exchange).block());
    }
}
