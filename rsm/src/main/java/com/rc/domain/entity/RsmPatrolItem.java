package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 巡检项。每项必须拍照才能提交（BL-03）；
 * {@code clientSubmitId} 是弱网重复同步的幂等键。
 */
@Data
@TableName("rsm_patrol_item")
public class RsmPatrolItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long patrolListId;
    private Long patrolPointId;
    private Long unverifiedRiskId;
    private String checkItem;
    /** 0 未检查 2 未发现隐患 3 发现隐患 */
    private Integer status;
    private String handlerImg;
    private String handlerDesc;
    private String photoMeta;
    private Long handlerId;
    private String handlerName;
    private LocalDateTime checkTime;
    private Long hiddenTroubleId;
    private String clientSubmitId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String remark;
}
