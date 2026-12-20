package com.rc.domain.dto;

import com.rc.domain.enums.RoleCode;
import lombok.Data;

import java.util.List;

/**
 * 角色与权限数据：MVP 的权限串由 {@link RoleCode} 静态授予，这里把这份数据暴露出来。
 */
@Data
public class RolePermissionVO {

    private String roleCode;
    private String roleLabel;
    private List<String> permissions;

    public static RolePermissionVO from(RoleCode role) {
        RolePermissionVO vo = new RolePermissionVO();
        vo.setRoleCode(role.name());
        vo.setRoleLabel(role.label());
        vo.setPermissions(List.of(role.authorities()));
        return vo;
    }
}
