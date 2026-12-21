package com.rc.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 照片元数据。客户端水印负责"现场可读"，这里负责"事后可查"。
 */
@Data
public class PhotoMetaDTO {

    /** 拍照时间（客户端时间） */
    private String takenAt;
    private BigDecimal lat;
    private BigDecimal lng;
    private String address;
    private String operatorName;
    private Long pointId;
    /** device / point / manual —— 定位来源 */
    private String geoSource;
}
