package com.rc.domain.dto;

import lombok.Data;

/**
 * 今日看板（BL-06）：只做三个数字，不做复杂报表。
 */
@Data
public class DashboardVO {

    /** 今日应巡查清单数 */
    private long todayListTotal;
    /** 今日已完成清单数 */
    private long todayListFinished;
    /** 今日巡查完成率（%），无清单时为 null */
    private Double patrolCompletionRate;
    /** 超期未整改隐患数 */
    private long overdueTroubleCount;
    /** 今日 A 级作业数 */
    private long todayALevelTaskCount;
    /** 待审核随手拍（辅助信息，不占"三个数字"） */
    private long pendingSnapshotCount;
}
