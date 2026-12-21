package com.rc.service;

import com.rc.common.Result;

import java.time.LocalDate;

/**
 * 隐患闭环（BL-04）。
 */
public interface HiddenTroubleService {

    Result page(long pageNumber, long pageSize, Integer status, Integer source,
                Boolean overdueOnly, String keyword, LocalDate today);

    /** 详情 + 处理记录时间线。 */
    Result detail(Long id);

    /** 巡查发现隐患时建单（状态 0 待审核，来源 0 巡查）。 */
    Long createFromPatrol(Long itemId, String title, String desc, String imgPath, String meta,
                          String location, String riskLevel);

    /** 随手拍定性为隐患后建单（来源 1 随手拍）。 */
    Long createFromSnapshot(Long snapshotId, String title, String desc, String imgPath, String meta,
                            String location, Long creatorId, String creatorName);

    /** 0 → 1（通过）或 0 → 4（误报关闭）。 */
    Result audit(Long id, boolean asTrouble, String opinion);

    /** 1 → 2，带整改人与期限。 */
    Result assign(Long id, Long handlerId, Integer deadlineDays, String opinion);

    /** 2 → 3，整改反馈。 */
    Result rectify(Long id, String desc, String imgPath);

    /** 3 → 4（通过闭环）或 3 → 2（打回整改）。 */
    Result review(Long id, boolean pass, String opinion);

    /** 我负责整改的隐患（整改中 / 待复查）。 */
    Result mine();

    /** 超期未整改数量（看板用）。 */
    long countOverdue(LocalDate today);
}
