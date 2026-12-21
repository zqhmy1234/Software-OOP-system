package com.rc.security;

import com.rc.domain.dto.UserDTO;
import com.rc.mapper.RsmUserMapper;
import com.rc.domain.entity.RsmUser;
import com.rc.domain.enums.RoleCode;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * 按账号加载用户；权限串由 {@link RoleCode} 静态授予。
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final RsmUserMapper userMapper;

    public UserDetailsServiceImpl(RsmUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        RsmUser user = userMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<RsmUser>lambdaQuery()
                        .eq(RsmUser::getUsername, username));
        if (user == null) {
            throw new UsernameNotFoundException("账号不存在");
        }
        if (user.getStatus() != null && user.getStatus() == 1) {
            throw new UsernameNotFoundException("账号已停用");
        }
        RoleCode role = RoleCode.valueOf(user.getRoleCode());
        UserDTO dto = UserDTO.from(user, role.label());
        List<SimpleGrantedAuthority> authorities = Arrays.stream(role.authorities())
                .map(SimpleGrantedAuthority::new)
                .toList();
        return new LoginUser(dto, user.getPassword(), authorities);
    }
}
