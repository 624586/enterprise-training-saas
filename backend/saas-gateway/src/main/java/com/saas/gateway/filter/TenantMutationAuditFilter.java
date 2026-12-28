package com.saas.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.reactive.ReactorLoadBalancerExchangeFilterFunction;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import javax.annotation.PostConstruct;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 记录企业管理类 API 的变更请求，以及敏感企业数据的读取请求，不读取或保存请求正文。
 * <p>只记录带有已鉴权用户和租户上下文的请求；平台接口继续使用平台服务自身的业务审计。</p>
 */
@Slf4j
@Component
public class TenantMutationAuditFilter implements GlobalFilter, Ordered {

    private static final String AUDIT_SERVICE_URL = "http://saas-platform-service/internal/audit-logs/record";
    private static final String SIGNATURE_CONTEXT = "saas-platform-audit-ingest:";
    private static final String TIMESTAMP_HEADER = "X-Saas-Audit-Timestamp";
    private static final String SIGNATURE_HEADER = "X-Saas-Audit-Signature";
    private static final Pattern RESPONSE_CODE = Pattern.compile("\\\"code\\\"\\s*:\\s*(-?\\d+)");
    private static final int RESPONSE_PREFIX_LIMIT = 8192;

    private static final List<String> AUDIT_PATHS = Arrays.asList(
            "/us/members/**",
            "/us/departments/**",
            "/as/roles/**",
            "/as/permissions/**",
            "/ts/tenants/**",
            "/ts/subscriptions/**",
            "/ts/invite-codes/**",
            "/cs/courses/**",
            "/cs/chapters/**",
            "/cs/sections/**",
            "/es/questions/**",
            "/es/exams/**",
            "/trs/orders/**",
            "/ps/pay/refund/**",
            "/prs/coupons/**",
            "/prs/exchange-codes/redeem",
            "/push/tasks/**",
            "/ms/notices/**",
            "/mds/media/**",
            "/rs/comments/**",
            "/rs/reports/**"
    );

    private static final List<String> EXCLUDED_PATHS = Arrays.asList(
            "/ops/**",
            "/as/auth/**",
            "/es/exams/*/submit"
    );

    /** 员工名单、推送选人信息和个人学习进度属于敏感企业数据。 */
    private static final List<String> SENSITIVE_READ_PATHS = Arrays.asList(
            "/us/members/page",
            "/us/members/options",
            "/ds/reports/employees",
            "/ts/subscriptions/invoices/page",
            "/ps/pay/refund/page",
            "/rs/reports/page"
    );

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Autowired(required = false)
    private ReactorLoadBalancerExchangeFilterFunction loadBalancerFilter;

    @Value("${saas.jwt.secret}")
    private String jwtSecret;

    private WebClient webClient;

    @PostConstruct
    public void initializeWebClient() {
        WebClient.Builder builder = WebClient.builder();
        if (loadBalancerFilter != null) {
            builder.filter(loadBalancerFilter);
        }
        webClient = builder.build();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        AuditContext context = createAuditContext(exchange);
        if (context == null) {
            return chain.filter(exchange);
        }

        AtomicInteger businessCode = new AtomicInteger();
        ServerHttpResponseDecorator response = new ServerHttpResponseDecorator(exchange.getResponse()) {
            @Override
            public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {
                return super.writeWith(Flux.from(body).doOnNext(buffer -> captureBusinessCode(buffer, businessCode)));
            }

            @Override
            public Mono<Void> writeAndFlushWith(Publisher<? extends Publisher<? extends DataBuffer>> body) {
                return super.writeAndFlushWith(Flux.from(body)
                        .map(inner -> Flux.from(inner).doOnNext(buffer -> captureBusinessCode(buffer, businessCode))));
            }
        };

        ServerWebExchange auditedExchange = exchange.mutate().response(response).build();
        return chain.filter(auditedExchange)
                .then(Mono.defer(() -> record(context, exchange.getResponse().getStatusCode(), businessCode.get())))
                .onErrorResume(error -> record(context, HttpStatus.INTERNAL_SERVER_ERROR, 500)
                        .then(Mono.error(error)));
    }

    private AuditContext createAuditContext(ServerWebExchange exchange) {
        HttpMethod method = exchange.getRequest().getMethod();
        String path = exchange.getRequest().getURI().getPath();
        boolean sensitiveRead = HttpMethod.GET.equals(method) && isSensitiveReadPath(path);
        boolean auditedMutation = isMutation(method) && isAuditedPath(path);
        if (!sensitiveRead && !auditedMutation) {
            return null;
        }

        String userValue = exchange.getRequest().getHeaders().getFirst("user-info");
        String tenantValue = exchange.getRequest().getHeaders().getFirst("tenant-id");
        if (!isPositiveLong(userValue) || !isPositiveLong(tenantValue)) {
            return null;
        }

        String platformRole = exchange.getRequest().getHeaders().getFirst("platform-role");
        String role = StringUtils.hasText(platformRole) && !"NONE".equals(platformRole)
                ? platformRole
                : "TENANT_USER";
        String safePath = redactSensitivePath(path.replaceAll("[\\r\\n]", ""));
        String[] parts = safePath.split("/");
        String module = parts.length > 1 ? parts[1] : "unknown";
        String resource = parts.length > 2 ? parts[2] : "unknown";
        String resourceType = limit(module + "/" + resource, 64);
        String actionPrefix = sensitiveRead ? "data.read." : "business.";
        String action = limit(actionPrefix + module.toLowerCase(Locale.ROOT) + "."
                + method.name().toLowerCase(Locale.ROOT), 100);
        String resourceId = findNumericPathId(parts);
        return new AuditContext(Long.valueOf(userValue), Long.valueOf(tenantValue), role,
                action, resourceType, resourceId, method.name(), safePath);
    }

    private boolean isMutation(HttpMethod method) {
        return HttpMethod.POST.equals(method) || HttpMethod.PUT.equals(method)
                || HttpMethod.PATCH.equals(method) || HttpMethod.DELETE.equals(method);
    }

    private boolean isAuditedPath(String path) {
        if (!StringUtils.hasText(path) || path.contains("/internal/")) {
            return false;
        }
        if (EXCLUDED_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path))) {
            return false;
        }
        return AUDIT_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private boolean isSensitiveReadPath(String path) {
        if (!StringUtils.hasText(path) || path.contains("/internal/")) {
            return false;
        }
        return SENSITIVE_READ_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private boolean isPositiveLong(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        try {
            return Long.parseLong(value) > 0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private String findNumericPathId(String[] pathParts) {
        for (int i = pathParts.length - 1; i >= 0; i--) {
            if (pathParts[i].matches("\\d{1,20}")) {
                return pathParts[i];
            }
        }
        return null;
    }

    private String redactSensitivePath(String path) {
        String invitationPrefix = "/ts/invite-codes/";
        if (path.startsWith(invitationPrefix)) {
            String suffix = path.substring(invitationPrefix.length());
            int nextSegment = suffix.indexOf('/');
            return invitationPrefix + ":code" + (nextSegment >= 0 ? suffix.substring(nextSegment) : "");
        }
        return path;
    }

    private void captureBusinessCode(DataBuffer buffer, AtomicInteger target) {
        if (target.get() != 0 || buffer.readableByteCount() == 0) {
            return;
        }
        int length = Math.min(buffer.readableByteCount(), RESPONSE_PREFIX_LIMIT);
        ByteBuffer view = buffer.asByteBuffer(buffer.readPosition(), length);
        byte[] prefix = new byte[view.remaining()];
        view.get(prefix);
        Matcher matcher = RESPONSE_CODE.matcher(new String(prefix, StandardCharsets.UTF_8));
        if (matcher.find()) {
            try {
                target.compareAndSet(0, Integer.parseInt(matcher.group(1)));
            } catch (NumberFormatException ignored) {
                // 非标准响应继续用 HTTP 状态码判断结果。
            }
        }
    }

    private Mono<Void> record(AuditContext context, HttpStatus httpStatus, int businessCode) {
        boolean success = businessCode == 0
                ? httpStatus == null || httpStatus.is2xxSuccessful()
                : businessCode == 200;
        long timestamp = System.currentTimeMillis() / 1000;
        AuditEvent event = new AuditEvent()
                .setTenantId(context.tenantId)
                .setOperatorId(context.operatorId)
                .setOperatorRole(limit(context.operatorRole, 32))
                .setAction(context.action)
                .setResourceType(context.resourceType)
                .setResourceId(context.resourceId)
                .setStatus(success ? 1 : 2)
                .setSummary(limit(context.method + " " + context.path + " (" +
                        (businessCode == 0 ? "HTTP " + (httpStatus == null ? 200 : httpStatus.value())
                                : "业务码 " + businessCode) + ")", 500));

        return webClient.post()
                .uri(AUDIT_SERVICE_URL)
                .header(TIMESTAMP_HEADER, Long.toString(timestamp))
                .header(SIGNATURE_HEADER, signTimestamp(timestamp))
                .bodyValue(event)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(2))
                .doOnError(error -> log.warn("企业操作审计写入失败，tenantId={} action={}",
                        context.tenantId, context.action))
                .onErrorResume(error -> Mono.empty())
                .then();
    }

    private String signTimestamp(long timestamp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] signature = mac.doFinal((SIGNATURE_CONTEXT + timestamp).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(signature);
        } catch (Exception ex) {
            throw new IllegalStateException("无法生成审计服务签名", ex);
        }
    }

    private String limit(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String normalized = value.replace('\r', ' ').replace('\n', ' ').trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
    }

    @Override
    public int getOrder() {
        // 在鉴权过滤器之后读取可信身份头，并在 StripPrefix 改写路径之前识别 API。
        return -90;
    }

    private static final class AuditContext {
        private final Long operatorId;
        private final Long tenantId;
        private final String operatorRole;
        private final String action;
        private final String resourceType;
        private final String resourceId;
        private final String method;
        private final String path;

        private AuditContext(Long operatorId, Long tenantId, String operatorRole, String action,
                             String resourceType, String resourceId, String method, String path) {
            this.operatorId = operatorId;
            this.tenantId = tenantId;
            this.operatorRole = operatorRole;
            this.action = action;
            this.resourceType = resourceType;
            this.resourceId = resourceId;
            this.method = method;
            this.path = path;
        }
    }

    /** 网关仅提交不含请求正文的变更元数据。 */
    public static final class AuditEvent {
        private Long tenantId;
        private Long operatorId;
        private String operatorRole;
        private String action;
        private String resourceType;
        private String resourceId;
        private Integer status;
        private String summary;

        public Long getTenantId() { return tenantId; }
        public AuditEvent setTenantId(Long tenantId) { this.tenantId = tenantId; return this; }
        public Long getOperatorId() { return operatorId; }
        public AuditEvent setOperatorId(Long operatorId) { this.operatorId = operatorId; return this; }
        public String getOperatorRole() { return operatorRole; }
        public AuditEvent setOperatorRole(String operatorRole) { this.operatorRole = operatorRole; return this; }
        public String getAction() { return action; }
        public AuditEvent setAction(String action) { this.action = action; return this; }
        public String getResourceType() { return resourceType; }
        public AuditEvent setResourceType(String resourceType) { this.resourceType = resourceType; return this; }
        public String getResourceId() { return resourceId; }
        public AuditEvent setResourceId(String resourceId) { this.resourceId = resourceId; return this; }
        public Integer getStatus() { return status; }
        public AuditEvent setStatus(Integer status) { this.status = status; return this; }
        public String getSummary() { return summary; }
        public AuditEvent setSummary(String summary) { this.summary = summary; return this; }
    }
}
