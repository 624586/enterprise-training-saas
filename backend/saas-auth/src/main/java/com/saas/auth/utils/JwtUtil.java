package com.saas.auth.utils;

import cn.hutool.core.lang.UUID;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTValidator;
import cn.hutool.jwt.signers.JWTSigner;
import cn.hutool.jwt.signers.JWTSignerUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * JWT 工具（HS256）。
 * <p>令牌中携带 jti（JWT ID）。登录时 jti 被记录到 Redis，网关校验时比对 Redis 中的值，
 * 因此删除 Redis 中的 jti 即可让令牌立即失效（登出、改密码、改角色等场景）。</p>
 */
@Component
public class JwtUtil {

    /** 默认平台角色：普通用户 */
    private static final String DEFAULT_PLATFORM_ROLE = "NONE";

    @Value("${saas.jwt.secret}")
    private String secret;

    /** 令牌有效期（秒），默认 86400，即 24 小时 */
    @Value("${saas.jwt.ttl:86400}")
    private long ttlSeconds;

    private JWTSigner signer() {
        return JWTSignerUtil.hs256(secret.getBytes());
    }

    /**
     * 生成令牌。
     *
     * @return 数组 [token, jti]：token 返回给客户端，jti 由调用方存入 Redis
     */
    public String[] createToken(Long userId, String name, String platformRole) {
        String jti = UUID.randomUUID().toString(true);
        String role = platformRole == null ? DEFAULT_PLATFORM_ROLE : platformRole;
        Date expiresAt = new Date(System.currentTimeMillis() + ttlSeconds * 1000);

        String token = JWT.create()
                .setJWTId(jti)
                .setPayload("userId", userId)
                .setPayload("name", name)
                .setPayload("platformRole", role)
                .setExpiresAt(expiresAt)
                .setSigner(signer())
                .sign();
        return new String[]{token, jti};
    }

    /**
     * 校验签名与有效期，并解析用户 ID。
     *
     * @throws IllegalArgumentException 签名不正确、已过期或缺少用户信息
     */
    public Long parseUserId(String token) {
        JWT jwt = JWT.of(token).setSigner(signer());
        if (!jwt.verify()) {
            throw new IllegalArgumentException("token 无效");
        }
        // 校验过期时间，过期时 validateDate 会抛出异常
        JWTValidator.of(jwt).validateDate();

        Object userId = jwt.getPayload("userId");
        if (userId == null) {
            throw new IllegalArgumentException("token 缺少用户信息");
        }
        return Long.valueOf(userId.toString());
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }
}
