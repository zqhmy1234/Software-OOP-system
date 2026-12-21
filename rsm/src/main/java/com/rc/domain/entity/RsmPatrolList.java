package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 巡查清单。每个作业每个作业日一条，{@code uk_task_date} 保证重复生成不重复建单。
 */
@Data
@TableName("rsm_patrol_list")
public class RsmPatrolList {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String patrolListName;
    private String patrolListDesc;
    private Long taskId;
    /** 0 安全巡查 1 岗位巡查 2 位置 */
    private Integer classify;
    private Long principalId;
    private String principalName;
    private LocalDate listDate;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** 截止时间，超过即"已过期" */
    private LocalDateTime deadline;
    private Integer checkedCount;
    private Integer hiddenTroubleCount;
    private LocalDateTime finishTime;
    /** 0 未完成 1 已完成 2 已过期 */
    private Integer status;
    /** 1 表示过期后才完成 */
    private Integer lateFlag;
    private Integer delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String remark;
}
