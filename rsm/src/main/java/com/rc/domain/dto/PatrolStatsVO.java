package com.rc.domain.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 巡查统计（按清单日期区间）：清单完成情况 + 巡检项完成情况。
 */
@Data
public class PatrolStatsVO {

    private LocalDate startDate;
    private LocalDate endDate;
    /** 区间内清单总数 */
    private long listTotal;
    /** 已完成 */
    private long listFinished;
    /** 已过期 */
    private long listOverdue;
    /** 过期后才完成（late_flag=1） */
    private long lateFinished;
    /** 清单完成率 %；无清单时为 null */
    private Double completionRate;
    /** 巡检项总数 */
    private long itemTotal;
    /** 已检查巡检项数 */
    private long itemChecked;
    /** 发现隐患的巡检项数 */
    private long troubleFound;
    /** 巡检项检查率 %；无巡检项时为 null */
    private Double checkedRate;
}
