package com.rc.security;

import com.rc.domain.dto.UserDTO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存令牌存储（默认实现）。
 *
 * <p>单实例、重启即失效——MVP 演示够用；生产或多实例请改用 Redis 实现。</p>
 */
@Component
@ConditionalOnProperty(name = "rsm.token-store", havingValue = "memory", matchIfMissing = true)
public class InMemoryTokenStore implements TokenStore {

    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryTokenStore(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void save(String token, UserDTO user, Duration ttl) {
        Instant now = Instant.now(clock);
        sessions.put(token, new Session(user, ttl, now.plus(ttl)));
    }

    @Override
    public Optional<UserDTO> find(String token) {
        Session session = sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        Instant now = Instant.now(clock);
        if (!now.isBefore(session.expireAt())) {
            sessions.remove(token);
            return Optional.empty();
        }
        // 滑动续期：每次命中后把有效期推到 now + 原 TTL
        sessions.put(token, new Session(session.user(), session.ttl(), now.plus(session.ttl())));
        return Optional.of(session.user());
    }

    @Override
    public void remove(String token) {
        sessions.remove(token);
    }

    private record Session(UserDTO user, Duration ttl, Instant expireAt) {
    }
}
