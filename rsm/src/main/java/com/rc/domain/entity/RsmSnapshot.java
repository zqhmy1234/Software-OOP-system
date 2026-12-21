package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 随手拍。拍照 + 定位 + 一句话即可提交（BL-05）；
 * 审核定性为隐患时生成隐患并回填 {@code troubleId}。
 */
@Data
@TableName("rsm_snapshot")
public class RsmSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String questionTitle;
    private String questionDesc;
    private String creatorName;
    private Long creatorId;
    private String phone;
    private String imgPath;
    private String location;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String photoMeta;

    /** 0 待审核 1 已定性 */
    private Integer status;
    private String handler;
    private String handlerImgPath;
    private String approvalReply;
    /** 0 隐患 1 非隐患 */
    private Integer property;
    private Long troubleId;
    private LocalDateTime handlerTime;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String remark;
}
