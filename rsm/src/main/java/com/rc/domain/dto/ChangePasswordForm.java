package com.rc.domain.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 修改密码：字段名沿用参考系统（old / new）。
 */
@Data
public class ChangePasswordForm {

    @JsonProperty("old")
    private String oldPassword;

    @JsonProperty("new")
    private String newPassword;
}
