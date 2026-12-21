package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 巡查点。挂在风险下，{@code qrCode} 是扫码入口。
 */
@Data
@TableName("rsm_patrol_point")
public class RsmPatrolPoint {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String patrolName;
    private String patrolDesc;
    private String position;
    private String locationDescribe;
    private String securityOfficer;
    /** 所属风险id，生成清单时按此筛选 */
    private Long riskId;
    private String checkItem;
    private String qrCode;
    private LocalDateTime lastPatrolTime;
    private Integer patrolFrequency;
    private Integer status;
    private Integer delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String remark;
}
