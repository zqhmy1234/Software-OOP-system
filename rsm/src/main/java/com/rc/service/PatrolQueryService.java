package com.rc.service;

import com.rc.common.Result;

import java.time.LocalDate;

/**
 * 巡查查询：待查项、巡查统计、按日期区间查清单。
 */
public interface PatrolQueryService {

    /** 区间统计（默认最近 7 天）。 */
    Result stats(LocalDate startDate, LocalDate endDate);

    /** 按清单日期区间（含）分页查清单；status 可筛 0 未完成 / 1 已完成 / 2 已过期。 */
    Result records(long pageNumber, long pageSize, LocalDate startDate, LocalDate endDate, Integer status);

    /** 待查项分页：可按清单、作业、点位、状态（取巡检项实时状态）与关键字筛选。 */
    Result pageUnverifiedRisks(long pageNumber, long pageSize, Long checklistId, Long taskId,
                               Long pointId, Integer status, String keyword);

    /** 待查项详情。 */
    Result unverifiedRiskDetail(Long id);
}
