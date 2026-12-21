package com.rc.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * 业务时间统一从注入的 {@link Clock} 取，便于测试固定"现在"。
 *
 * <p>不要一半用 {@code LocalDateTime.now()}、一半用 SQL 的 {@code NOW()}——
 * 那样"清单过期""隐患超期"在测试里不可控。</p>
 */
@Configuration
public class ClockConfig {

    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.system(ZONE);
    }
}
