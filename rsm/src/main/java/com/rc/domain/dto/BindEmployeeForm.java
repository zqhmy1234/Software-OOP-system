package com.rc.domain.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 绑定员工账号：微信 code + 员工账号密码。字段名沿用参考系统（user_name）。
 */
@Data
public class BindEmployeeForm {

    @JsonProperty("user_name")
    private String userName;
    private String password;
    /** 微信小程序登录 code */
    private String code;
}
