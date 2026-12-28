package com.saas.gateway.filter;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTValidator;
import cn.hutool.jwt.signers.JWTSignerUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.reactive.ReactorLoadBalancerExchangeFilterFunction;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.annotation.PostConstruct;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 网关鉴权过滤器。按路径类型分流，每个请求只会走其中一条路径：
 * <ol>
 *   <li>白名单路径（登录、注册、接口文档）：直接放行；</li>
 *   <li>内部接口：只允许服务间直连，经网关访问一律 403；</li>
 *   <li>其余路径：校验 JWT 签名、有效期，并比对 Redis 中的 jti（登出或改密后失效）；
 *       平台路径检查平台角色，业务路径在开启 RBAC 且携带 tenant-id 时检查权限。</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class AuthFilter implements GlobalFilter, Ordered {

    /** 平台角色：普通用户 / 平台超级管理员 */
    private static final String PLATFORM_ROLE_NONE = "NONE";
    private static final String PLATFORM_ROLE_ADMIN = "PLATFORM_ADMIN";

    /** 无需登录即可访问的路径 */
    private static final List<String> WHITE = Arrays.asList(
            "/as/auth/login",
            "/us/users/register",
            "/us/users/register-admin",
            "/us/users/register-employee",
            "/doc.html",
            "/v2/api-docs",
            "/v3/api-docs",
            "/swagger-resources/**",
            "/webjars/**",
            "/mds/files/**",
            "/mds/media/*/playback/manifest",
            "/mds/media/*/playback/key",
            "/favicon.ico"
    );

    /**
     * 只需登录、无需 RBAC 权限校验的路径：用户自己的身份、加入企业、查看我的企业。
     */
    private static final List<String> RBAC_WHITE = Arrays.asList(
            "/as/auth/**",
            "/as/permissions/current",
            "/us/members/join",
            "/us/members/my-tenants",
            "/mds/media/*/playback"
    );

    /** 平台专属路径，无论是否携带 tenant-id 都走平台角色校验。 */
    private static final List<String> PLATFORM_PATHS = Arrays.asList(
            "/ops/**",
            "/us/users/internal/platform/**",
            "/ts/tenants/internal/platform/**"
    );

    /** 仅平台超级管理员可访问。 */
    private static final List<String> PLATFORM_ADMIN_PATHS = Arrays.asList(
            "/ops/tenants/*/branding",
            "/ops/tenants/*/status",
            "/ops/tenants/points",
            "/ops/exchange-codes",
            "/ops/exchange-codes/**",
            "/ops/invoices/**",
            "/ops/operators/**",
            "/ops/applications/**",
            "/ops/audit-logs/**",
            "/us/users/internal/platform/**",
            "/ts/tenants/internal/platform/**"
    );

    /**
     * 内部接口拦截规则（INTERNAL_DENY）：这些接口只允许服务间 Feign 直连调用，
     * 任何经过网关的请求一律返回 403，且不做 JWT 校验。
     * <p>平台运营接口（/internal/platform/**）通过网关对平台管理员开放，由 PLATFORM_* 规则另行校验，因此不在拦截范围内。</p>
     */
    private static final List<String> INTERNAL_DENY_PATTERNS = Arrays.asList(
            "/us/users/phone/**",
            "/us/members/ids",
            "/us/members/internal/**",
            "/ts/tenants/batch"
    );

    /** 平台运营内部接口：包含 /internal/ 但仍允许经网关访问（由平台角色校验）。 */
    private static final List<String> INTERNAL_ALLOWED_PATTERNS = Arrays.asList(
            "/us/users/internal/platform/**",
            "/ts/tenants/internal/platform/**"
    );

    private final AntPathMatcher matcher = new AntPathMatcher();
    private final StringRedisTemplate redisTemplate;

    @Autowired(required = false)
    private ReactorLoadBalancerExchangeFilterFunction loadBalancerFilter;

    @Value("${saas.rbac.enabled:false}")
    private boolean rbacEnabled;

    @Value("${saas.jwt.secret}")
    private String secret;

    private WebClient webClient;

    @PostConstruct
    public void initWebClient() {
        // 通过负载均衡过滤器把 http://服务名 解析为实际地址
        WebClient.Builder builder = WebClient.builder();
        if (loadBalancerFilter != null) {
            builder.filter(loadBalancerFilter);
        }
        webClient = builder.build();
    }

    /**
     * 按路径类型分流。白名单和内部接口的判断在令牌校验之前完成，
     * 用户令牌相关的校验集中在 {@link #filterWithUserToken}。
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        if (matchesAny(WHITE, path)) {
            return chain.filter(exchange);
        }
        // 内部接口一律拒绝经网关访问，在校验令牌之前直接返回 403
        if (isInternalDenied(path)) {
            return forbidden(exchange);
        }
        return filterWithUserToken(exchange, chain, path);
    }

    /**
     * 用户令牌鉴权的统一异常边界。
     * 令牌解析、签名、有效期、Redis 校验以及下游调用过程中的任何同步异常，都视为未登录并返回 401。
     */
    private Mono<Void> filterWithUserToken(ServerWebExchange exchange, GatewayFilterChain chain, String path) {
        try {
            return authenticateAndAuthorize(exchange, chain, path);
        } catch (Exception e) {
            return unauthorized(exchange);
        }
    }

    /**
     * 完整的令牌鉴权流程：先确认身份，再按路径类型检查平台角色或企业权限。
     */
    private Mono<Void> authenticateAndAuthorize(ServerWebExchange exchange, GatewayFilterChain chain, String path) {
        ServerHttpRequest request = exchange.getRequest();

        // 第一步：确认身份（令牌存在、签名与有效期正确、jti 仍有效）
        String token = resolveBearerToken(request);
        if (token == null) {
            return unauthorized(exchange);
        }
        JWT jwt = parseVerifiedJwt(token);
        if (jwt == null) {
            return unauthorized(exchange);
        }
        Object userIdValue = jwt.getPayload("userId");
        Object jtiValue = jwt.getPayload("jti");
        if (userIdValue == null || jtiValue == null) {
            return unauthorized(exchange);
        }
        Long userId = Long.valueOf(userIdValue.toString());
        if (!isCurrentJti(userId, jtiValue.toString())) {
            return unauthorized(exchange);
        }
        Object platformRoleValue = jwt.getPayload("platformRole");
        String platformRole = platformRoleValue == null
                ? PLATFORM_ROLE_NONE
                : platformRoleValue.toString();

        // 第二步：身份通过后，把用户信息透传给下游服务
        ServerHttpRequest mutated = request.mutate()
                .headers(headers -> {
                    // 这两个头由网关签发，不能保留客户端同名头，否则下游可能读到伪造值。
                    headers.remove("user-info");
                    headers.remove("platform-role");
                    headers.set("user-info", userId.toString());
                    headers.set("platform-role", platformRole);
                })
                .build();
        ServerWebExchange authedExchange = exchange.mutate().request(mutated).build();

        // 第三步：平台路径只检查平台角色，不检查企业权限
        if (matchesAny(PLATFORM_PATHS, path)) {
            if (!isPlatformAllowed(path, platformRole)) {
                return forbidden(exchange);
            }
            return chain.filter(authedExchange);
        }

        // 第四步：业务路径按企业（tenant-id）检查 RBAC 权限
        String tenantId = request.getHeaders().getFirst("tenant-id");
        if (!shouldCheckPermission(tenantId, path)) {
            return chain.filter(authedExchange);
        }
        return checkPermission(tenantId, userId, path, request.getMethodValue())
                .flatMap(allowed -> {
                    if (allowed) {
                        return chain.filter(authedExchange);
                    }
                    return forbidden(exchange);
                });
    }

    /**
     * 从 authorization 请求头取出令牌，兼容带或不带 "Bearer " 前缀。
     *
     * @return 令牌字符串；请求头缺失或为空时返回 null
     */
    private String resolveBearerToken(ServerHttpRequest request) {
        String token = request.getHeaders().getFirst("authorization");
        if (token == null || token.isEmpty()) {
            return null;
        }
        if (token.startsWith("Bearer ")) {
            return token.substring(7);
        }
        return token;
    }

    /**
     * 解析 JWT 并校验签名与有效期。
     * 签名不通过时返回 null；有效期校验失败时 validateDate 会抛出异常，由外层 catch 统一转为 401。
     *
     * @return 校验通过的 JWT；签名不通过时返回 null
     */
    private JWT parseVerifiedJwt(String token) {
        JWT jwt = JWT.of(token).setSigner(JWTSignerUtil.hs256(secret.getBytes()));
        if (!jwt.verify()) {
            return null;
        }
        JWTValidator.of(jwt).validateDate();
        return jwt;
    }

    /**
     * 比对 Redis 中保存的当前 jti。登出或改密时该值会被删除或替换，旧令牌随之失效。
     */
    private boolean isCurrentJti(Long userId, String jti) {
        String cachedJti = redisTemplate.opsForValue().get("auth:jti:" + userId);
        return cachedJti != null && cachedJti.equals(jti);
    }

    /**
     * 平台路径的角色判断：普通用户一律拒绝；平台管理员专属路径只允许 PLATFORM_ADMIN。
     */
    private boolean isPlatformAllowed(String path, String platformRole) {
        if (PLATFORM_ROLE_NONE.equals(platformRole)) {
            return false;
        }
        if (matchesAny(PLATFORM_ADMIN_PATHS, path)) {
            return PLATFORM_ROLE_ADMIN.equals(platformRole);
        }
        return true;
    }

    /**
     * 是否需要调用认证服务检查企业权限。
     * 未开启 RBAC、没有携带 tenant-id、或路径属于自助豁免名单时，只要求登录即可。
     */
    private boolean shouldCheckPermission(String tenantId, String path) {
        if (!rbacEnabled) {
            return false;
        }
        if (tenantId == null || tenantId.isEmpty()) {
            return false;
        }
        return !matchesAny(RBAC_WHITE, path);
    }

    /**
     * 判断路径是否属于内部接口：
     * 命中 INTERNAL_DENY_PATTERNS 的精确规则，或包含 /internal/ 且不属于平台运营接口。
     */
    private boolean isInternalDenied(String path) {
        if (matchesAny(INTERNAL_DENY_PATTERNS, path)) {
            return true;
        }
        if (!path.contains("/internal/")) {
            return false;
        }
        return !matchesAny(INTERNAL_ALLOWED_PATTERNS, path);
    }

    private boolean matchesAny(List<String> patterns, String path) {
        return patterns.stream().anyMatch(pattern -> matcher.match(pattern, path));
    }

    /**
     * 调用认证服务检查权限。远程调用失败时按无权限处理（拒绝优先）。
     */
    private Mono<Boolean> checkPermission(String tenantId, Long userId, String path, String method) {
        String httpMethod = method;
        if (httpMethod == null) {
            httpMethod = "";
        }
        return webClient.get()
                .uri("http://saas-auth-service/permissions/check?tenantId={tenantId}&userId={userId}&path={path}&method={method}",
                        tenantId, userId, path, httpMethod)
                .retrieve()
                .bodyToMono(Map.class)
                .map(body -> body != null
                        && Objects.equals(body.get("code"), 200)
                        && Boolean.TRUE.equals(body.get("data")))
                .defaultIfEmpty(false)
                .onErrorReturn(false);
    }

    private Mono<Void> forbidden(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
        return exchange.getResponse().setComplete();
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
