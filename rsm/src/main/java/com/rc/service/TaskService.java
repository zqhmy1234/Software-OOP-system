package com.rc.service;

import com.rc.common.Result;
import com.rc.domain.entity.RsmTask;

import java.time.LocalDate;

public interface TaskService {

    Result page(long pageNumber, long pageSize, LocalDate taskDate, Integer approvalStatus);

    Result detail(Long id);

    /** 新建作业：risk_id 必填；A 级待审批，B/C/D 自动通过并生成清单。 */
    Result create(RsmTask task);

    /** 修改作业：仅待审批/驳回状态可改。 */
    Result update(Long id, RsmTask task);

    /** A 级审批通过（记录人/时间/意见），并生成清单。 */
    Result approve(Long id, String opinion);

    /** 驳回。 */
    Result reject(Long id, String opinion);

    /** 幂等补生成。 */
    Result regenerate(Long id);

    /** 今日 A 级作业数（看板用）。 */
    long countTodayALevel(LocalDate date);

    RsmTask getRequired(Long id);
}
