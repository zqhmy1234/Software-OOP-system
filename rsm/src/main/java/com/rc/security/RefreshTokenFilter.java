package com.rc.security;

import cn.hutool.core.util.StrUtil;
import com.rc.domain.dto.UserDTO;
import com.rc.domain.enums.RoleCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;

/**
 * 认证过滤器：从 {@code authorization} 头取 token，查 {@link TokenStore}，
 * 命中则恢复 SecurityContext 与 {@link UserHolder}，并滑动续期。
 *
 * <p>与参考系统的 {@code RefreshTokenFilter} 同语义；差别是底层会话存在
 * TokenStore 里而不是 Redis 哈希，所以没有 Redis 也能跑。</p>
 *
 * <p>注意：本类刻意不加 {@code @Component}——它由 SecurityConfig 手工装配，
 * 否则 Spring Boot 会把它同时注册进 Servlet 链，导致每个请求执行两次。</p>
 */
public class RefreshTokenFilter extends OncePerRequestFilter {

    private final TokenStore tokenStore;

    public RefreshTokenFilter(TokenStore tokenStore) {
        this.tokenStore = tokenStore;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request.getHeader("authorization"));
        try {
            if (StrUtil.isNotBlank(token)) {
                tokenStore.find(token).ifPresent(this::authenticate);
            }
            filterChain.doFilter(request, response);
        } finally {
            // 线程池复用线程，必须清理
            UserHolder.removeUser();
        }
    }

    private void authenticate(UserDTO user) {
        UserHolder.saveUser(user);
        RoleCode role = RoleCode.valueOf(user.getRoleCode());
        var authorities = Arrays.stream(role.authorities())
                .map(SimpleGrantedAuthority::new)
                .toList();
        var authentication = new UsernamePasswordAuthenticationToken(user, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    /** 兼容 {@code Bearer <token>} 与裸 token 两种写法。 */
    private String resolveToken(String header) {
        if (StrUtil.isBlank(header)) {
            return null;
        }
        String value = header.trim();
        if (StrUtil.startWithIgnoreCase(value, "Bearer ")) {
            return value.substring(7).trim();
        }
        return value;
    }
}
