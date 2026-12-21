package com.rc.domain.dto;

import com.rc.domain.entity.RsmTask;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 作业列表/详情视图：作业字段 + 风险名称 + 已生成的清单 id。
 */
@Data
public class TaskVO {

    private Long id;
    private String taskName;
    private String typeName;
    private String deptName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private LocalDate taskDate;
    private Long riskId;
    private String riskName;
    private String riskLevel;
    private String mandateHolder;
    /** 0 待审批 1 通过 2 驳回 */
    private Integer approvalStatus;
    private String reviewer;
    private LocalDateTime reviewTime;
    private String reviewOpinion;
    private String taskDesc;
    private String positionInfo;
    private LocalDateTime generatedTime;
    private Long patrolListId;
    private String createBy;

    public static TaskVO from(RsmTask task) {
        TaskVO vo = new TaskVO();
        vo.setId(task.getId());
        vo.setTaskName(task.getTaskName());
        vo.setTypeName(task.getTypeName());
        vo.setDeptName(task.getDeptName());
        vo.setStartTime(task.getStartTime());
        vo.setEndTime(task.getEndTime());
        vo.setTaskDate(task.getTaskDate());
        vo.setRiskId(task.getRiskId());
        vo.setRiskLevel(task.getRiskLevel());
        vo.setMandateHolder(task.getMandateHolder());
        vo.setApprovalStatus(task.getApprovalStatus());
        vo.setReviewer(task.getReviewer());
        vo.setReviewTime(task.getReviewTime());
        vo.setReviewOpinion(task.getReviewOpinion());
        vo.setTaskDesc(task.getTaskDesc());
        vo.setPositionInfo(task.getPositionInfo());
        vo.setGeneratedTime(task.getGeneratedTime());
        vo.setCreateBy(task.getCreateBy());
        return vo;
    }
}
