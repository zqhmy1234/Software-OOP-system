package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.rc.common.BusinessException;
import com.rc.domain.dto.LoginVO;
import com.rc.domain.dto.UserDTO;
import com.rc.security.JwtTokenProvider;
import com.rc.security.LoginUser;
import com.rc.security.SecurityUtils;
import com.rc.security.TokenStore;
import com.rc.service.AuthService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

/**
 * 登录、注销与当前用户。
 */
@Service
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenStore tokenStore;

    public AuthServiceImpl(AuthenticationManager authenticationManager,
                           JwtTokenProvider jwtTokenProvider,
                           TokenStore tokenStore) {
        this.authenticationManager = authenticationManager;
        this.jwtTokenProvider = jwtTokenProvider;
        this.tokenStore = tokenStore;
    }

    @Override
    public LoginVO login(String username, String password) {
        if (StrUtil.isBlank(username) || StrUtil.isBlank(password)) {
            throw BusinessException.badRequest("请输入账号和密码");
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password));
        } catch (BadCredentialsException e) {
            throw new BusinessException(BusinessException.Code.UNAUTHORIZED, "账号或密码错误");
        } catch (AuthenticationException e) {
            throw new BusinessException(BusinessException.Code.UNAUTHORIZED, e.getMessage());
        }
        LoginUser loginUser = (LoginUser) authentication.getPrincipal();
        UserDTO user = loginUser.getUser();
        String token = jwtTokenProvider.create(user.getId());
        tokenStore.save(token, user, jwtTokenProvider.ttl());
        return new LoginVO(token, user);
    }

    @Override
    public void logout(String rawAuthorizationHeader) {
        if (StrUtil.isBlank(rawAuthorizationHeader)) {
            return;
        }
        String token = rawAuthorizationHeader.trim();
        if (StrUtil.startWithIgnoreCase(token, "Bearer ")) {
            token = token.substring(7).trim();
        }
        tokenStore.remove(token);
    }

    @Override
    public UserDTO currentUser() {
        return SecurityUtils.requireUser();
    }
}
