package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 风险待查项。作业审批通过后，按"风险下的启用巡查点"逐点生成。
 */
@Data
@TableName("rsm_unverified_risk")
public class RsmUnverifiedRisk {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String unverifiedRiskName;
    private Long taskId;
    private Long riskId;
    private Long patrolPointId;
    private Long patrolListId;
    private String riskType;
    private String admin;
    private String controlStandard;
    private String position;
    private String checkItem;
    /** 0 待查 2 未发现隐患 3 发现隐患 */
    private Integer status;
    private String handlerImg;
    private String handlerDesc;
    private String photoMeta;
    private LocalDateTime checkTime;
    private String remark;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
