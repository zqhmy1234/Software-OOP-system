package com.rc.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rc.common.Result;
import com.rc.domain.dto.UserDTO;
import com.rc.domain.entity.RsmUser;
import com.rc.domain.enums.RoleCode;
import com.rc.mapper.RsmUserMapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户列表：MVP 只用于"指派整改人"下拉框，不做用户管理（那是完整版的事）。
 */
@RestController
@RequestMapping("/api/mp")
public class UserController {

    private final RsmUserMapper userMapper;

    public UserController(RsmUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @GetMapping("/users")
    @PreAuthorize("hasAuthority('trouble:look') or hasAuthority('task:audit')")
    public Result list(@RequestParam(value = "role", required = false) String role) {
        var users = userMapper.selectList(new LambdaQueryWrapper<RsmUser>()
                        .eq(RsmUser::getStatus, 0)
                        .eq(role != null, RsmUser::getRoleCode, role)
                        .orderByAsc(RsmUser::getId))
                .stream()
                .map(u -> UserDTO.from(u, roleLabel(u.getRoleCode())))
                .toList();
        return Result.ok(users);
    }

    private String roleLabel(String roleCode) {
        try {
            return RoleCode.valueOf(roleCode).label();
        } catch (IllegalArgumentException e) {
            return roleCode;
        }
    }
}
