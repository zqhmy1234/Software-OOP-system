package com.rc.config;

import com.rc.security.RefreshTokenFilter;
import com.rc.security.RestAccessDeniedHandler;
import com.rc.security.RestAuthenticationEntryPoint;
import com.rc.security.TokenStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security 配置。
 *
 * <p>与参考系统同一思路：无状态、只放行登录与静态资源、业务接口全部认证，
 * 控制器再用 {@code @PreAuthorize("hasAuthority('...')")} 做按钮级校验。</p>
 *
 * <p>差别：用 {@code @EnableMethodSecurity}（{@code @EnableGlobalMethodSecurity}
 * 在 Spring Security 6 已弃用），且会话存在 {@link TokenStore} 里而非 Redis。</p>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    /** 无需登录即可访问的路径：登录页、静态资源、上传图片。 */
    private static final String[] PUBLIC_PATHS = {
            "/", "/index.html", "/favicon.ico", "/error",
            "/web/**", "/h5/**", "/assets/**", "/files/**",
            "/api/mp/login"
    };

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   TokenStore tokenStore,
                                                   RestAuthenticationEntryPoint entryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {
                })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(new RefreshTokenFilter(tokenStore), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
