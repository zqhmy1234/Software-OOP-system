package com.rc.domain.dto;

import com.rc.domain.entity.RsmPatrolPoint;
import lombok.Data;

/**
 * 巡查点视图：实体字段 + 前端直接可用的二维码地址。
 */
@Data
public class PatrolPointVO {

    private Long id;
    private String patrolName;
    private String patrolDesc;
    private String position;
    private String locationDescribe;
    private String securityOfficer;
    private Long riskId;
    private String riskName;
    private String checkItem;
    private String qrCode;
    /** 二维码里编码的内容：H5 扫码页地址 */
    private String qrUrl;
    private Integer status;

    public static PatrolPointVO from(RsmPatrolPoint point, String riskName, String qrUrl) {
        PatrolPointVO vo = new PatrolPointVO();
        vo.setId(point.getId());
        vo.setPatrolName(point.getPatrolName());
        vo.setPatrolDesc(point.getPatrolDesc());
        vo.setPosition(point.getPosition());
        vo.setLocationDescribe(point.getLocationDescribe());
        vo.setSecurityOfficer(point.getSecurityOfficer());
        vo.setRiskId(point.getRiskId());
        vo.setRiskName(riskName);
        vo.setCheckItem(point.getCheckItem());
        vo.setQrCode(point.getQrCode());
        vo.setQrUrl(qrUrl);
        vo.setStatus(point.getStatus());
        return vo;
    }
}
