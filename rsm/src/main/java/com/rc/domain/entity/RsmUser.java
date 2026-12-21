package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户。MVP 只保留 4 个固定角色，不建 sys_menu / sys_role。
 */
@Data
@TableName("rsm_user")
public class RsmUser {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String nickName;
    private String phone;
    /** ADMIN / SUPERVISOR / SAFETY / WORKER */
    private String roleCode;
    /** 0 正常 1 停用 */
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
