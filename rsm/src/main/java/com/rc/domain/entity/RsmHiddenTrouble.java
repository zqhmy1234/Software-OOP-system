package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 隐患。五态闭环：0待审核 → 1待指派 → 2整改中 → 3待复查 → 4已闭环。
 */
@Data
@TableName("rsm_hidden_trouble")
public class RsmHiddenTrouble {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String troubleTitle;
    private Long creatorId;
    private String creatorName;
    private String phone;
    private String troubleImgPath;
    private String troubleDesc;
    /** 0 待审核 1 待指派 2 整改中 3 待复查 4 已闭环 */
    private Integer status;
    private Integer troubleClassify;
    private String riskLevel;
    /** 0 巡查 1 随手拍 2 人工 */
    private Integer source;
    /** 关联id：巡检项id 或 随手拍id */
    private Long relationId;
    private String location;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String photoMeta;

    private String auditor;
    private LocalDateTime auditTime;
    private String auditOpinion;

    private Long handlerId;
    private String handlerName;
    private String handleImgPath;
    private String rectifyDesc;
    private LocalDateTime rectifyTime;
    private LocalDateTime deadline;

    private String reviewer;
    private LocalDateTime reviewTime;
    private String reviewOpinion;
    /** 1 整改闭环 2 误报关闭 */
    private Integer closeType;
    private LocalDateTime closeTime;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String remark;
}
