package com.rc.domain.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 隐患台账统计（按创建时间区间）：五态分布、来源分布、超期与闭环情况。
 */
@Data
public class TroubleStatsVO {

    private LocalDate startDate;
    private LocalDate endDate;
    /** 区间内新建隐患总数 */
    private long total;
    /** 五态分布 */
    private long pendingAudit;
    private long pendingAssign;
    private long rectifying;
    private long pendingReview;
    private long closed;
    /** 区间内未闭环且已过整改期限的隐患数 */
    private long overdue;
    /** 闭环率 %；无隐患时为 null */
    private Double closedRate;
    /** 平均闭环时长（小时，闭环时间 - 创建时间）；没有已闭环隐患时为 null */
    private Double avgCloseHours;
    /** 来源分布：0 巡查 1 随手拍 2 人工 */
    private long fromPatrol;
    private long fromSnapshot;
    private long fromManual;
}
