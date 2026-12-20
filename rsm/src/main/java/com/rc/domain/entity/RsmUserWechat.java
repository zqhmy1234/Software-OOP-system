package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 微信小程序账号绑定关系：一个 openId 对应一个员工账号，一个员工账号只绑一个微信。
 */
@Data
@TableName("rsm_user_wechat")
public class RsmUserWechat {

    @TableId(type = IdType.AUTO)
    private Long id;
    /** rsm_user.id */
    private Long userId;
    /** 微信 openId（code2Session 返回） */
    private String openId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
