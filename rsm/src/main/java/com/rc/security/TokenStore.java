package com.rc.security;

import com.rc.domain.dto.UserDTO;

import java.time.Duration;
import java.util.Optional;

/**
 * 令牌存储抽象。
 *
 * <p>默认用 {@link InMemoryTokenStore}，保证零外部服务即可运行；
 * 接入 Redis 时换成 {@code RedisTokenStore}（profile=redis），
 * 接口与参考系统 {@code login:token:{token}} + 滑动续期的语义保持一致。</p>
 */
public interface TokenStore {

    /** 保存会话，{@code ttl} 为有效期（每次访问会按同样长度续期）。 */
    void save(String token, UserDTO user, Duration ttl);

    /**
     * 取会话。命中时滑动续期；未命中或已过期返回空。
     */
    Optional<UserDTO> find(String token);

    /** 注销。 */
    void remove(String token);
}
