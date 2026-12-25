package com.rc.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待查项视图：待查项本身 + 点位/风险名称 + 对应巡检项的实时状态。
 *
 * <p>MVP 的待查项（rsm_unverified_risk）只做生成、不随巡检项更新状态，这里按
 * {@code rsm_patrol_item.unverified_risk_id} 关联出巡检项的实际状态（未检查/未发现/发现），
 * 让"待查项状态跟踪"看到的是真实进度。</p>
 */
@Data
public class UnverifiedRiskVO {

    private Long id;
    private String unverifiedRiskName;
    private Long taskId;
    private Long riskId;
    private String riskName;
    private Long patrolPointId;
    private String pointName;
    private Long patrolListId;
    private String riskType;
    private String admin;
    private String controlStandard;
    private String position;
    private String checkItem;
    /** 0 待查 2 未发现隐患 3 发现隐患（取巡检项的实际状态，没有巡检项时取待查项自身状态） */
    private Integer status;
    /** 对应巡检项 */
    private Long itemId;
    private LocalDateTime checkTime;
    private String handlerName;
    private String handlerImg;
    private String handlerDesc;
    private Long hiddenTroubleId;
    private LocalDateTime createTime;
}
