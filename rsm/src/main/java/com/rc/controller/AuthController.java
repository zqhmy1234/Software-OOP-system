package com.rc.controller;

import com.rc.common.Result;
import com.rc.domain.dto.LoginFormDTO;
import com.rc.service.AuthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口。与参考系统同样挂在 {@code /api/mp} 下。
 */
@RestController
@RequestMapping("/api/mp")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public Result login(@RequestBody LoginFormDTO form) {
        return Result.ok(authService.login(form.getUsername(), form.getPassword()));
    }

    @PostMapping("/logout")
    public Result logout(@RequestHeader(value = "authorization", required = false) String authorization) {
        authService.logout(authorization);
        return Result.ok();
    }

    @GetMapping("/me")
    public Result me() {
        return Result.ok(authService.currentUser());
    }
}
