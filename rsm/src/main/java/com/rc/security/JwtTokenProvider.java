package com.rc.security;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import cn.hutool.jwt.JWTValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Date;

/**
 * JWT 生成与校验（Hutool）。
 *
 * <p>与参考系统一致：token 只是"票据"，真正的会话在 {@link TokenStore} 里，
 * 所以注销能让 token 立即失效。</p>
 */
@Component
public class JwtTokenProvider {

    private final byte[] key;
    private final Duration ttl;
    private final Clock clock;

    public JwtTokenProvider(@Value("${rsm.jwt.key}") String key,
                            @Value("${rsm.jwt.ttl-minutes}") long ttlMinutes,
                            Clock clock) {
        this.key = key.getBytes(StandardCharsets.UTF_8);
        this.ttl = Duration.ofMinutes(ttlMinutes);
        this.clock = clock;
    }

    public Duration ttl() {
        return ttl;
    }

    /** 为某个用户签发 token，subject 存用户 id。 */
    public String create(Long userId) {
        Date expireAt = Date.from(java.time.Instant.now(clock).plus(ttl));
        return JWT.create()
                .setPayload("id", userId)
                .setExpiresAt(expireAt)
                .setKey(key)
                .sign();
    }

    /** 签名与有效期都通过才算合法。 */
    public boolean verify(String token) {
        try {
            if (!JWTUtil.verify(token, key)) {
                return false;
            }
            JWTValidator.of(token).validateDate();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
