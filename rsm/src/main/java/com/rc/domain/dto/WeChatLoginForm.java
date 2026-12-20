package com.rc.domain.dto;

import lombok.Data;

/**
 * 微信登录表单：小程序 wx.login 拿到的 code。
 */
@Data
public class WeChatLoginForm {

    private String code;
}
