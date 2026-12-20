package com.rc.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 账户模块的匿名入口：微信登录、员工绑定、短信验证码在没有 token 时就要能调。
 *
 * <p>MVP 的 {@code SecurityConfig} 只放行 {@code /api/mp/login}，这里用一个优先级更高的
 * 独立过滤链把这几个路径放行，其余请求仍落到 MVP 的主过滤链（必须登录）。
 * 不修改 MVP 的文件，叠加即可生效。</p>
 */
@Configuration
@EnableWebSecurity
public class AccountSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain accountPublicFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/api/mp/login/weixin", "/api/mp/bindEmployeeAccount", "/api/mp/smscode/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
