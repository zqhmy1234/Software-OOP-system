package com.rc.service;

import com.rc.common.Result;
import com.rc.domain.dto.BindEmployeeForm;
import com.rc.domain.dto.ChangePasswordForm;
import com.rc.domain.dto.LoginVO;
import com.rc.domain.dto.ProfileUpdateForm;
import com.rc.domain.dto.UserDTO;

/**
 * 账户与权限：微信登录、员工账号绑定、短信验证码、资料、密码、用户搜索、待办与权限数据。
 */
public interface AccountService {

    /** 微信登录：openId 必须已绑定员工账号，返回 token。 */
    LoginVO loginByWeChat(String code);

    /** 微信 code + 员工账号密码 → 建立绑定关系。 */
    UserDTO bindEmployeeAccount(BindEmployeeForm form);

    /** 发送验证码（生成并缓存，演示环境直接返回验证码）。 */
    Result sendSmsCode(String phoneNumber);

    Result verifySmsCode(String phoneNumber, String code);

    /** 修改当前用户资料（姓名、手机号）。 */
    UserDTO updateProfile(ProfileUpdateForm form);

    /** 修改当前用户密码。 */
    void changePassword(ChangePasswordForm form);

    /** 按账号 / 姓名 / 手机号模糊搜索用户。 */
    Result searchUsers(String keyword);

    /** 我的今日待办。 */
    Result todo();

    /** 我的角色与权限串。 */
    Result permissions();

    /** 全部角色与权限串。 */
    Result roles();
}
