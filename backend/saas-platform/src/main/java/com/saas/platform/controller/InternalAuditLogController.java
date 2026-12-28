package com.saas.platform.controller;

import com.saas.common.domain.R;
import com.saas.common.exception.BizException;
import com.saas.platform.domain.dto.PlatformAuditIngestDTO;
import com.saas.platform.service.PlatformAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 仅供网关写入企业业务审计事件的内部接口，不经过公开网关路由。 */
@RestController
@RequestMapping("/internal/audit-logs")
@RequiredArgsConstructor
public class InternalAuditLogController {

    private static final String SIGNATURE_CONTEXT = "saas-platform-audit-ingest:";
    private static final long MAX_CLOCK_SKEW_SECONDS = 60;
    private static final String TIMESTAMP_HEADER = "X-Saas-Audit-Timestamp";
    private static final String SIGNATURE_HEADER = "X-Saas-Audit-Signature";

    private final PlatformAuditLogService auditLogService;

    @Value("${saas.jwt.secret}")
    private String jwtSecret;

    @PostMapping("/record")
    public R<Boolean> record(@RequestHeader(TIMESTAMP_HEADER) String timestamp,
                             @RequestHeader(SIGNATURE_HEADER) String signature,
                             @RequestBody PlatformAuditIngestDTO event) {
        if (!isValidSignature(timestamp, signature)) {
            throw new BizException(403, "审计写入签名无效或已过期");
        }
        return R.ok(auditLogService.recordBusinessMutation(event));
    }

    private boolean isValidSignature(String timestampText, String providedSignature) {
        try {
            long timestamp = Long.parseLong(timestampText);
            long now = System.currentTimeMillis() / 1000;
            if (timestamp < now - MAX_CLOCK_SKEW_SECONDS || timestamp > now + MAX_CLOCK_SKEW_SECONDS) {
                return false;
            }
            byte[] expected = signTimestamp(timestamp).getBytes(StandardCharsets.US_ASCII);
            byte[] provided = providedSignature == null
                    ? new byte[0]
                    : providedSignature.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.US_ASCII);
            return MessageDigest.isEqual(expected, provided);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private String signTimestamp(long timestamp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] signature = mac.doFinal((SIGNATURE_CONTEXT + timestamp).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(signature);
        } catch (Exception ex) {
            throw new IllegalStateException("无法验证审计服务签名", ex);
        }
    }
}
