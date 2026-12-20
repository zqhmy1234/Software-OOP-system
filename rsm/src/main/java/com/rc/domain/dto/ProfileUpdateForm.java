package com.rc.domain.dto;

import lombok.Data;

/**
 * 修改个人资料：只允许改姓名与手机号，不能改账号、角色。
 */
@Data
public class ProfileUpdateForm {

    private String nickName;
    private String phone;
}
