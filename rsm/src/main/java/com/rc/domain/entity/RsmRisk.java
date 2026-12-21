package com.rc.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 风险库。风险等级 A/B/C/D 决定作业是否需要审批。
 */
@Data
@TableName("rsm_risk")
public class RsmRisk {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String riskName;
    /** 作业风险 / 生产现场风险 / 设备风险 / 其他 */
    private String riskType;
    private String supervisor;
    private String controlStandard;
    private String position;
    /** A/B/C/D */
    private String riskLevel;
    private String riskInfo;
    private String riskDescribe;
    private String riskConseq;
    private String controlMeasure;
    private String remark;
    private Integer status;
    private Integer delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
