package com.rc.security;

import com.rc.domain.dto.UserDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 内存令牌：保存、滑动续期、过期、注销。
 */
class InMemoryTokenStoreTest {

    @Test
    @DisplayName("命中后滑动续期，过期后失效")
    void slidingExpiry() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-30T00:00:00Z"));
        InMemoryTokenStore store = new InMemoryTokenStore(clock);
        UserDTO user = new UserDTO();
        user.setId(1L);
        user.setUsername("admin");

        store.save("t1", user, Duration.ofMinutes(10));
        assertThat(store.find("t1")).contains(user);

        // 9 分钟后仍有效，并续期到 19 分钟
        clock.plus(Duration.ofMinutes(9));
        assertThat(store.find("t1")).isPresent();

        // 再走 9 分钟（原本早已过期，但已续期）仍有效
        clock.plus(Duration.ofMinutes(9));
        assertThat(store.find("t1")).isPresent();

        // 超过续期后的 TTL 才失效
        clock.plus(Duration.ofMinutes(11));
        assertThat(store.find("t1")).isEmpty();
    }

    @Test
    @DisplayName("注销后立即失效；未知 token 返回空")
    void removeAndUnknown() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-30T00:00:00Z"));
        InMemoryTokenStore store = new InMemoryTokenStore(clock);
        UserDTO user = new UserDTO();
        user.setId(2L);

        store.save("t2", user, Duration.ofMinutes(60));
        assertThat(store.find("t2")).isPresent();
        store.remove("t2");
        assertThat(store.find("t2")).isEmpty();
        assertThat(store.find("nope")).isEmpty();
    }

    /** 可推进的时钟，用来验证过期与续期。 */
    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void plus(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Asia/Shanghai");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
