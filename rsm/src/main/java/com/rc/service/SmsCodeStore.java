package com.rc.service;

import cn.hutool.core.util.RandomUtil;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 短信验证码存储（进程内，TTL 2 分钟，与参考系统 {@code login:code:} 的 TTL 一致）。
 *
 * <p>MVP 的令牌都是内存实现，这里同样不依赖 Redis；多实例部署时随 TokenStore 一起换成 Redis。</p>
 */
@Component
public class SmsCodeStore {

    /** 与参考系统 LOGIN_CODE_TTL = 2 分钟保持一致。 */
    public static final long TTL_SECONDS = 120;

    private final Map<String, Entry> codes = new ConcurrentHashMap<>();
    private final Clock clock;

    public SmsCodeStore(Clock clock) {
        this.clock = clock;
    }

    /** 生成一个 6 位验证码并覆盖该手机号此前的验证码，返回验证码本身。 */
    public String issue(String phone) {
        purgeExpired();
        String code = RandomUtil.randomNumbers(6);
        codes.put(phone, new Entry(code, Instant.now(clock).plusSeconds(TTL_SECONDS)));
        return code;
    }

    /** 校验；过期即作废。 */
    public boolean verify(String phone, String code) {
        Entry entry = codes.get(phone);
        if (entry == null) {
            return false;
        }
        if (Instant.now(clock).isAfter(entry.expireAt())) {
            codes.remove(phone, entry);
            return false;
        }
        return entry.code().equals(code);
    }

    private void purgeExpired() {
        Instant now = Instant.now(clock);
        codes.entrySet().removeIf(e -> now.isAfter(e.getValue().expireAt()));
    }

    private record Entry(String code, Instant expireAt) {
    }
}
