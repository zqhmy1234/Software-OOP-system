package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 隐患处理记录。每次状态迁移留一条，构成台账时间线。
 */
@Data
@TableName("rsm_hidden_trouble_record")
public class RsmHiddenTroubleRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long troubleId;
    /** REPORT / AUDIT / ASSIGN / RECTIFY / REVIEW / CLOSE */
    private String action;
    private Integer fromStatus;
    private Integer toStatus;
    private Long operatorId;
    private String operatorName;
    private String opinion;
    private String imgPath;
    private LocalDateTime createTime;
}
