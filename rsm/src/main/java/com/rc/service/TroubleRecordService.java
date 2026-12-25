package com.rc.service;

import com.rc.common.Result;

import java.time.LocalDate;

/**
 * 隐患处理记录与台账统计：记录由 MVP 的各状态迁移写入，这里负责查询与统计。
 */
public interface TroubleRecordService {

    /** 某个隐患的处理时间线（按时间正序）。 */
    Result recordsOf(Long troubleId);

    /** 处理记录分页：可按动作、隐患、操作人筛选。 */
    Result pageRecords(long pageNumber, long pageSize, String action, Long troubleId, Long operatorId);

    /** 隐患台账统计（按创建时间区间，默认最近 30 天）。 */
    Result stats(LocalDate startDate, LocalDate endDate);
}
