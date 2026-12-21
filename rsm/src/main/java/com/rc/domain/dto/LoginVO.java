package com.rc.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录结果：token + 当前用户。
 */
@Data
@AllArgsConstructor
public class LoginVO {

    private String token;
    private UserDTO user;
}
