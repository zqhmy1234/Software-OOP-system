package com.rc.domain.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 手机号 + 验证码（发送与校验共用，字段名沿用参考系统的 phone_number）。
 */
@Data
public class PhoneCodeForm {

    @JsonProperty("phone_number")
    private String phoneNumber;
    private String code;
}
