package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 作业计划。{@code riskId} 必填，{@code riskLevel} 从风险库复制；
 * A 级走审批，B/C/D 创建即自动通过。
 */
@Data
@TableName("rsm_task")
public class RsmTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskName;
    private String typeName;
    private String deptName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** 作业日，生成清单的日期维度 */
    private LocalDate taskDate;
    private Long riskId;
    /** A/B/C/D，从风险库复制 */
    private String riskLevel;
    private String mandateHolder;
    /** 0 待审批 1 通过 2 驳回 */
    private Integer approvalStatus;
    private Long reviewerId;
    private String reviewer;
    private LocalDateTime reviewTime;
    private String reviewOpinion;
    private String taskDesc;
    private String positionInfo;
    private LocalDateTime generatedTime;
    private String createBy;
    private String remark;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
