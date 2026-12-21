package com.rc.domain.dto;

import com.rc.domain.entity.RsmUser;
import lombok.Data;

/**
 * 对外暴露的用户信息。绝不包含 password。
 */
@Data
public class UserDTO {

    private Long id;
    private String username;
    private String nickName;
    private String phone;
    /** ADMIN / SUPERVISOR / SAFETY / WORKER */
    private String roleCode;
    private String roleLabel;

    public static UserDTO from(RsmUser user, String roleLabel) {
        UserDTO dto = new UserDTO();
        dto.setId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setNickName(user.getNickName());
        dto.setPhone(user.getPhone());
        dto.setRoleCode(user.getRoleCode());
        dto.setRoleLabel(roleLabel);
        return dto;
    }
}
