package com.rc.controller;

import com.rc.common.Result;
import com.rc.domain.dto.BindEmployeeForm;
import com.rc.domain.dto.ChangePasswordForm;
import com.rc.domain.dto.PhoneCodeForm;
import com.rc.domain.dto.ProfileUpdateForm;
import com.rc.domain.dto.WeChatLoginForm;
import com.rc.service.AccountService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 账户与权限接口：微信登录、员工账号绑定、短信验证码、个人资料、修改密码、用户搜索、今日待办与权限数据。
 *
 * <p>路径沿用参考系统 UserController 的写法（/api/mp/login/weixin、/api/mp/bindEmployeeAccount、
 * /api/mp/smscode/**、/api/mp/me/** 等）；公开与需登录的边界见 {@code AccountSecurityConfig}。</p>
 */
@RestController
@RequestMapping("/api/mp")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    /** 微信一键登录（匿名）。 */
    @PostMapping("/login/weixin")
    public Result loginByWeChat(@RequestBody WeChatLoginForm form) {
        return Result.ok(accountService.loginByWeChat(form == null ? null : form.getCode()));
    }

    /** 绑定员工账号并返回绑定结果（匿名）。 */
    @PostMapping("/bindEmployeeAccount")
    public Result bindEmployeeAccount(@RequestBody BindEmployeeForm form) {
        return Result.ok("绑定成功", accountService.bindEmployeeAccount(form));
    }

    /** 发送短信验证码（匿名）。 */
    @PostMapping("/smscode/send")
    public Result sendSmsCode(@RequestBody PhoneCodeForm form) {
        return accountService.sendSmsCode(form == null ? null : form.getPhoneNumber());
    }

    /** 校验短信验证码（匿名）。 */
    @PostMapping("/smscode/verify")
    public Result verifySmsCode(@RequestBody PhoneCodeForm form) {
        return accountService.verifySmsCode(form == null ? null : form.getPhoneNumber(),
                form == null ? null : form.getCode());
    }

    /** 修改我的资料。 */
    @PutMapping("/me")
    public Result updateProfile(@RequestBody ProfileUpdateForm form) {
        return Result.ok("修改成功", accountService.updateProfile(form));
    }

    /** 修改我的密码。 */
    @PostMapping("/me/password/change")
    public Result changePassword(@RequestBody ChangePasswordForm form) {
        accountService.changePassword(form);
        return Result.ok("密码修改成功", (Object) "修改成功");
    }

    /** 按账号 / 姓名 / 手机号模糊搜索用户。 */
    @GetMapping("/users/search")
    public Result searchUsers(@RequestParam(value = "keyword", required = false) String keyword) {
        return accountService.searchUsers(keyword);
    }

    /** 我的今日待办。 */
    @GetMapping("/me/todo")
    public Result todo() {
        return accountService.todo();
    }

    /** 我的角色与权限串。 */
    @GetMapping("/me/permissions")
    public Result permissions() {
        return accountService.permissions();
    }

    /** 全部角色与权限串。 */
    @GetMapping("/roles")
    public Result roles() {
        return accountService.roles();
    }
}
